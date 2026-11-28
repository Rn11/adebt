package de.adebt

import android.app.Activity
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build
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
        val rec = msgs.flatMap { it.records.toList() }.firstOrNull {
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
                if (!ndef.isWritable) error("Dieser Tag ist schreibgeschützt.")
                if (ndef.maxSize < msg.byteArrayLength) error("Der Tag hat zu wenig Speicher.")
                ndef.writeNdefMessage(msg)
            } finally { runCatching { ndef.close() } }
            return
        }
        val f = NdefFormatable.get(tag) ?: error("Dieser Tag-Typ wird nicht unterstützt.")
        f.connect()
        try { f.format(msg) } finally { runCatching { f.close() } }
    }
}

/** Kapselt den NFC-Lesemodus zum Beschreiben eines Tags. */
class NfcController(private val activity: Activity) {
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(activity)
    private var pending: Pair<NdefMessage, (String?) -> Unit>? = null

    val available get() = adapter != null
    val enabled get() = adapter?.isEnabled == true

    fun startWrite(msg: NdefMessage, onDone: (error: String?) -> Unit) {
        pending = msg to onDone
        enable()
    }

    fun stop() { pending = null; runCatching { adapter?.disableReaderMode(activity) } }

    fun onResume() { if (pending != null) enable() }
    fun onPause() { runCatching { adapter?.disableReaderMode(activity) } }

    private fun enable() {
        val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V
        adapter?.enableReaderMode(activity, { tag ->
            val (msg, cb) = pending ?: return@enableReaderMode
            val err = runCatching { NfcTag.write(tag, msg) }.exceptionOrNull()?.let {
                if (it is IllegalStateException) it.message else "Schreiben fehlgeschlagen. Tag ruhig halten und erneut versuchen."
            }
            activity.runOnUiThread {
                if (err == null) stop()
                cb(err)
            }
        }, flags, null)
    }
}
