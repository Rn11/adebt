package de.adebt

import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import de.adebt.ui.AdebtApp
import de.adebt.ui.AdebtTheme
import de.adebt.ui.LocalNfc

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private lateinit var nfc: NfcController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        nfc = NfcController(this) { vm.bookTag(it) }
        Reminders.createChannel(this)
        if (savedInstanceState == null) handle(intent)
        setContent {
            AdebtTheme {
                CompositionLocalProvider(LocalNfc provides nfc) { AdebtApp(vm) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() { super.onResume(); nfc.onResume() }
    override fun onPause() { super.onPause(); nfc.onPause() }

    private fun handle(i: Intent?) {
        if (i?.action == NfcAdapter.ACTION_NDEF_DISCOVERED) {
            // The activity is exported (launcher), so other apps could send this action.
            // Only the system NFC dispatch attaches a Tag; ignore intents without one.
            val tag: Tag? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
            else @Suppress("DEPRECATION") i.getParcelableExtra(NfcAdapter.EXTRA_TAG)
            if (tag == null) { i.action = null; return }
            val id = i.getByteArrayExtra(NfcAdapter.EXTRA_ID)
            if (!nfc.recentlySeen(id)) NfcTag.parse(i)?.let { vm.bookTag(it) }
            i.action = null
        }
    }
}
