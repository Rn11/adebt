package de.adebt

import android.app.KeyguardManager
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.WindowManager
import android.content.res.Configuration
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import de.adebt.ui.AdebtApp
import de.adebt.ui.AdebtTheme
import de.adebt.ui.LocalNfc
import de.adebt.ui.LockScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private lateinit var nfc: NfcController

    // Optional app lock (off by default). Uses the platform's BiometricPrompt / device
    // credential screen, so no extra libraries and no Google services are needed.
    private val locked = mutableStateOf(false)
    val themeMode = mutableIntStateOf(Prefs.THEME_AUTO)
    private var authenticating = false
    private var promptOnResume = false
    private var stoppedAt = 0L
    private val credential = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        authenticating = false
        if (it.resultCode == RESULT_OK) locked.value = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeMode.intValue = Prefs.theme(this)
        applySystemBars()
        nfc = NfcController(this) { vm.bookTag(it) }
        Reminders.createChannel(this)
        applySecureFlag()
        val wasLocked = savedInstanceState?.getBoolean("locked") ?: true // fresh start: lock
        if (wasLocked && lockActive()) { locked.value = true; promptOnResume = true }
        if (savedInstanceState == null) handle(intent)
        setContent {
            val dark = when (themeMode.intValue) {
                Prefs.THEME_LIGHT -> false
                Prefs.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }
            AdebtTheme(dark) {
                AnimatedContent(locked.value, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "lock") { isLocked ->
                    if (isLocked) LockScreen { authenticate() }
                    else CompositionLocalProvider(LocalNfc provides nfc) { AdebtApp(vm) }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("locked", locked.value)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        // Lock again after 30 seconds in the background.
        if (!locked.value && stoppedAt > 0 && lockActive() && SystemClock.elapsedRealtime() - stoppedAt > 30_000) {
            locked.value = true; promptOnResume = true
        }
    }

    override fun onResume() {
        super.onResume()
        nfc.onResume()
        if (promptOnResume) { promptOnResume = false; authenticate() }
    }

    override fun onPause() { super.onPause(); nfc.onPause() }

    override fun onStop() {
        super.onStop()
        if (!authenticating) stoppedAt = SystemClock.elapsedRealtime()
        AppSettings.revealed = false
    }

    private fun lockActive() = Prefs.lockEnabled(this) && lockAvailable()

    fun lockAvailable() = getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    fun setLockEnabled(on: Boolean) {
        Prefs.setLockEnabled(this, on)
        applySecureFlag()
        vm.refreshWidget()
    }

    fun setThemeMode(t: Int) {
        Prefs.setTheme(this, t)
        themeMode.intValue = t
        applySystemBars()
    }

    /** Status and navigation bar icons follow the chosen theme, not only the system setting. */
    private fun applySystemBars() {
        val isDark = { r: android.content.res.Resources ->
            when (themeMode.intValue) {
                Prefs.THEME_LIGHT -> false
                Prefs.THEME_DARK -> true
                else -> (r.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT, isDark),
            navigationBarStyle = SystemBarStyle.auto(Color.argb(0xe6, 0xFF, 0xFF, 0xFF), Color.argb(0x80, 0x1b, 0x1b, 0x1b), isDark),
        )
    }

    /** Hide the app content from the recent-apps screen while the lock is on. */
    private fun applySecureFlag() {
        if (Prefs.lockEnabled(this)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun authenticate() {
        if (authenticating) return
        if (!lockAvailable()) { locked.value = false; return } // screen lock was removed
        authenticating = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val b = BiometricPrompt.Builder(this).setTitle(L.unlockTitle)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                b.setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
            } else {
                @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
            }
            b.build().authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    authenticating = false; locked.value = false
                }
                override fun onAuthenticationError(code: Int, msg: CharSequence) { authenticating = false }
            })
        } else {
            @Suppress("DEPRECATION")
            val i = getSystemService(KeyguardManager::class.java)?.createConfirmDeviceCredentialIntent(L.unlockTitle, null)
            if (i == null) { authenticating = false; locked.value = false } else credential.launch(i)
        }
    }

    private fun handle(i: Intent?) {
        if (i?.action == Widgets.ACTION_ADD) {
            vm.openAdd.value = true
            i.action = null
            return
        }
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
