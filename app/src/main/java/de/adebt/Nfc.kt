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

    data class Data(val person: String, val amount: Long, val reason: String?)

    fun message(pkg: String, d: Data): NdefMessage {
        val json = JSONObject().put("p", d.person).put("a", d.amount)
        d.reason?.let { json.put("r", it) }
        return NdefMessage(
            arrayOf(
                NdefRecord.createMime(MIME, json.toString().toByteArray()),
                NdefRecord.createApplicationRecord(pkg), // öffnet Adebt auch, wenn die App geschlossen ist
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
        return runCatching {
            val o = JSONObject(String(rec.payload))
            Data(o.getString("p"), o.getLong("a"), o.optString("r").ifBlank { null })
        }.getOrNull()?.takeIf { it.amount > 0 && it.person.isNotBlank() }
    }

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
 * Solange Adebt im Vordergrund ist, läuft der NFC-Lesemodus selbst: ein angelegter Tag
 * wird so nur einmal gemeldet (kein Dauerfeuer). Zusätzlich gilt pro Tag eine Sperrzeit,
 * und nach dem Beschreiben bucht der noch anliegende Tag nicht.
 */
class NfcController(private val activity: Activity, private val onRead: (NfcTag.Data) -> Unit) {
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(activity)
    @Volatile private var pending: Pair<NdefMessage, (String?) -> Unit>? = null
    private var resumed = false
    private val lastSeen = HashMap<String, Long>()

    val available get() = adapter != null
    val enabled get() = adapter?.isEnabled == true

    /** true, wenn der Tag innerhalb der Sperrzeit schon gesehen wurde. Merkt sich den Tag. */
    @Synchronized
    fun recentlySeen(id: ByteArray?): Boolean {
        if (id == null) return false
        val key = id.joinToString("") { "%02x".format(it) }
        val now = SystemClock.elapsedRealtime()
        val prev = lastSeen.put(key, now)
        return prev != null && now - prev < COOLDOWN_MS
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

    /** Lesemodus (neu) aktivieren, z. B. nachdem NFC eingeschaltet wurde. */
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
            recentlySeen(tag.id) // frisch beschriebener Tag bucht nicht sofort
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

    companion object { const val COOLDOWN_MS = 10_000L }
}
