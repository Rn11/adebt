package de.adebt

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import org.json.JSONObject

object NfcTag {
    const val MIME = "application/vnd.de.adebt.tag"
    private const val MAX_NAME = 80
    private const val MAX_REASON = 200
    private const val MAX_PAYLOAD = 8 * 1024

    data class Data(val person: String, val amount: Long, val reason: String?)

    fun message(pkg: String, d: Data): NdefMessage {
        val json = JSONObject().put("p", d.person).put("a", d.amount)
        d.reason?.let { json.put("r", it) }
        return NdefMessage(
            arrayOf(
                NdefRecord.createMime(MIME, json.toString().toByteArray()),
                NdefRecord.createApplicationRecord(pkg), // opens Adebt even when the app is closed
            )
        )
    }

    fun parse(intent: Intent): Data? {
        val msgs: List<NdefMessage> = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)?.toList()
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)?.filterIsInstance<NdefMessage>()
        } ?: return null
        return msgs.firstNotNullOfOrNull { parse(it) }
    }

    fun parse(msg: NdefMessage): Data? {
        val rec = msg.records.firstOrNull {
            it.tnf == NdefRecord.TNF_MIME_MEDIA && String(it.type) == MIME
        } ?: return null
        if (rec.payload.size > MAX_PAYLOAD) return null
        return parsePayload(String(rec.payload, Charsets.UTF_8))
    }

    /** Validates the tag content: tags are untrusted input (anyone can write one). */
    fun parsePayload(json: String): Data? = runCatching {
        val o = JSONObject(json)
        val reason = if (o.isNull("r")) null else cleanText(o.getString("r"), MAX_REASON).ifBlank { null }
        // Only a whole number of cents, as the app writes it; "2.99" or "250" (text) are not truncated or guessed.
        val amount = when (val a = o.get("a")) { is Int -> a.toLong(); is Long -> a; else -> 0L } // 0 = rejected below
        Data(cleanText(o.getString("p"), MAX_NAME), amount, reason)
    }.getOrNull()?.takeIf { it.amount in 1..MAX_CENTS && it.person.isNotBlank() }

    fun write(tag: Tag, msg: NdefMessage) {
        val ndef = Ndef.get(tag)
        if (ndef != null) {
            ndef.connect()
            try {
                if (!ndef.isWritable) error(L.tagReadOnly)
                if (ndef.maxSize < msg.byteArrayLength) error(L.tagTooSmall)
                ndef.writeNdefMessage(msg)
            } finally { runCatching { ndef.close() } }
            return
        }
        val f = NdefFormatable.get(tag) ?: error(L.tagUnsupported)
        f.connect()
        try { f.format(msg) } finally { runCatching { f.close() } }
    }
}

/**
 * While Adebt is in the foreground it runs NFC reader mode itself, so a tag held against
 * the phone is reported only once (no repeated bookings). Each tag also has a cooldown,
 * and a tag that was just written does not book right away.
 */
class NfcController(private val activity: Activity, private val onRead: (NfcTag.Data) -> Unit) {
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(activity)
    @Volatile private var pending: Pair<NdefMessage, (String?) -> Unit>? = null
    private var resumed = false
    private val lastSeen = HashMap<String, Long>()

    val available get() = adapter != null
    val enabled get() = adapter?.isEnabled == true

    /** True if the tag was already seen within the cooldown. Remembers the tag. */
    @Synchronized
    fun recentlySeen(id: ByteArray?): Boolean {
        if (id == null) return false
        val key = id.joinToString("") { "%02x".format(it) }
        val now = SystemClock.elapsedRealtime()
        if (lastSeen.size > 64) lastSeen.values.removeAll { now - it > COOLDOWN_MS }
        val prev = lastSeen.put(key, now)
        return prev != null && now - prev < COOLDOWN_MS
    }

    private var lastIntentAt = 0L

    /**
     * Gate for tags that arrive as an intent (app was closed or in the background). Besides the
     * per-tag cooldown there is a global minimum gap, because the tag id in an intent could be
     * forged by another app to get around the cooldown and flood the list.
     */
    @Synchronized
    fun acceptIntent(id: ByteArray): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (lastIntentAt != 0L && now - lastIntentAt < INTENT_GAP_MS) return false
        lastIntentAt = now
        return !recentlySeen(id)
    }

    fun startWrite(msg: NdefMessage, onDone: (error: String?) -> Unit) { pending = msg to onDone; refresh() }
    fun stop() { pending = null }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { enable() }
    }

    fun onResume() {
        resumed = true
        if (adapter != null) ContextCompat.registerReceiver(
            activity, stateReceiver, IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        enable()
    }

    fun onPause() {
        resumed = false
        if (adapter != null) runCatching { activity.unregisterReceiver(stateReceiver) }
        runCatching { adapter?.disableReaderMode(activity) }
    }

    /** (Re-)enable reader mode, e.g. after NFC was switched on. */
    fun refresh() = enable()

    private fun enable() {
        val a = adapter ?: return
        if (!resumed) return
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V
        val extras = Bundle().apply { putInt(NfcAdapter.EXTRA_READER_PRESENCE_CHECK_DELAY, 500) }
        runCatching { a.enableReaderMode(activity, { onTag(it) }, flags, extras) }
    }

    private fun onTag(tag: Tag) {
        val p = pending
        if (p != null) {
            val err = runCatching { NfcTag.write(tag, p.first) }.exceptionOrNull()?.let {
                if (it is IllegalStateException) it.message else L.tagWriteFailed
            }
            recentlySeen(tag.id) // a freshly written tag must not book immediately
            activity.runOnUiThread {
                if (err == null) pending = null
                p.second(err)
            }
            return
        }
        if (recentlySeen(tag.id)) return
        val data = runCatching { Ndef.get(tag)?.cachedNdefMessage }.getOrNull()?.let { NfcTag.parse(it) } ?: return
        activity.runOnUiThread { onRead(data) }
    }

    companion object {
        const val COOLDOWN_MS = 10_000L
        const val INTENT_GAP_MS = 2_000L
    }
}
