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
import androidx.lifecycle.Lifecycle
import de.adebt.ui.AdebtApp
import de.adebt.ui.AdebtTheme
import de.adebt.ui.LocalNfc
import de.adebt.ui.LockScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private lateinit var nfc: NfcController

    // Optional app lock (off by default). Uses the platform's BiometricPrompt / device
    // credential screen and a Keystore key (LockKey), so no extra libraries and no Google
    // services are needed.
    // The unlocked state lives in AppLock (process memory), never in the saved instance state:
    // after the process was killed in the background the app must come back locked.
    private val locked = mutableStateOf(false)
    /** Tags scanned while locked; booked after a successful unlock. */
    private val pendingTags = ArrayList<NfcTag.Data>()
    val themeMode = mutableIntStateOf(Prefs.THEME_AUTO)
    private var authenticating = false
    /** Show the unlock prompt as soon as the window has focus (see onWindowFocusChanged). */
    private var promptWhenFocused = false
    /** Cancels a running BiometricPrompt, null when none is shown. */
    private var promptCancel: CancellationSignal? = null
    private val credential = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        authenticating = false
        if (it.resultCode == RESULT_OK) unlock() // the system's own credential screen
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        themeMode.intValue = Prefs.theme(this)
        applySystemBars()
        nfc = NfcController(this) { book(it) }
        Reminders.createChannel(this)
        applySecureFlag()
        if (!lockActive()) AppLock.unlocked = true
        else if (AppLock.lockOnCreate(savedInstanceState == null, SystemClock.elapsedRealtime())) lock()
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        // Lock again after 30 seconds in the background.
        if (!locked.value && lockActive() && AppLock.expired(SystemClock.elapsedRealtime())) lock()
        else if (locked.value && !authenticating) promptWhenFocused = true
    }

    override fun onResume() {
        super.onResume()
        nfc.onResume()
    }

    // The prompt is shown only once the window has focus, plus a short delay. Shown earlier (in
    // onResume, while the window is still being drawn or animated in) some devices, especially
    // with a fingerprint sensor under the display, show the dialog but never read the finger
    // properly ("touch the sensor" / "not recognized").
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && promptWhenFocused) {
            promptWhenFocused = false
            window.decorView.postDelayed({
                if (locked.value && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) authenticate()
            }, PROMPT_DELAY_MS)
        }
    }

    override fun onPause() { super.onPause(); nfc.onPause() }

    override fun onStop() {
        super.onStop()
        if (!authenticating) AppLock.stoppedAt = SystemClock.elapsedRealtime()
        // Leaving the app closes a running prompt, so it is shown fresh when the user comes back.
        promptCancel?.let { it.cancel(); promptCancel = null; authenticating = false }
        AppSettings.revealed = false
    }

    private fun lock() {
        AppLock.unlocked = false
        locked.value = true
        promptWhenFocused = true
    }

    private fun unlock() {
        authenticating = false
        promptCancel = null
        AppLock.unlocked = true
        AppLock.stoppedAt = 0
        locked.value = false
        pendingTags.forEach { vm.bookTag(it) }
        pendingTags.clear()
    }

    /** Books a scanned tag. While the app lock is engaged the booking waits for the unlock. */
    private fun book(d: NfcTag.Data) {
        if (!locked.value) vm.bookTag(d)
        else if (pendingTags.size < MAX_PENDING_TAGS) pendingTags += d
    }

    private fun lockActive() = Prefs.lockEnabled(this) && lockAvailable()

    fun lockAvailable() = getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    fun setLockEnabled(on: Boolean) {
        Prefs.setLockEnabled(this, on)
        if (!on) LockKey.reset()
        AppLock.unlocked = true // the user is inside the app right now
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

    fun setScreenshotBlock(on: Boolean) {
        Prefs.setScreenshotBlock(this, on)
        applySecureFlag()
    }

    /** Block screenshots and hide the app content from the recent-apps screen. */
    private fun applySecureFlag() {
        if (secureWindow(Prefs.lockEnabled(this), Prefs.screenshotBlock(this))) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    // The unlock is bound to a Keystore key (LockKey): the app opens only after a cipher
    // operation that the Keystore allows once the user authenticated. If the key cannot be used
    // (broken Keystore, weak face unlock on old devices) the system's device credential screen is
    // the fallback, so the user is never locked out.
    private fun authenticate() {
        if (authenticating) return
        if (!lockAvailable()) { unlock(); return } // screen lock was removed
        authenticating = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val b = BiometricPrompt.Builder(this).setTitle(L.unlockTitle)
            val crypto = if (LockKey.perUse()) {
                b.setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
                try { BiometricPrompt.CryptoObject(LockKey.cipherForPrompt()) } catch (e: Exception) { null }
            } else {
                @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
                null
            }
            if (LockKey.perUse() && crypto == null) { confirmCredential(); return }
            val cancel = CancellationSignal()
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (promptCancel !== cancel) return
                    promptCancel = null
                    val ok = if (LockKey.perUse()) useCipher(result.cryptoObject?.cipher) else LockKey.timeBoundAuthorised()
                    // Not proven by the Keystore (e.g. weak biometrics on API 29): ask for the
                    // device credential instead of opening the app.
                    if (ok) unlock() else confirmCredential()
                }
                override fun onAuthenticationError(code: Int, msg: CharSequence) {
                    if (promptCancel === cancel) { promptCancel = null; authenticating = false }
                }
            }
            try {
                val prompt = b.build()
                if (crypto != null) prompt.authenticate(crypto, cancel, mainExecutor, callback)
                else prompt.authenticate(cancel, mainExecutor, callback)
                promptCancel = cancel
            } catch (e: RuntimeException) {
                promptCancel = null
                // Never crash on resume (that made the app impossible to open). Fall back to
                // the device credential screen, which needs no extra permission.
                confirmCredential()
            }
        } else {
            confirmCredential()
        }
    }

    private fun confirmCredential() {
        authenticating = true
        @Suppress("DEPRECATION")
        val i = getSystemService(KeyguardManager::class.java)?.createConfirmDeviceCredentialIntent(L.unlockTitle, null)
        if (i == null) unlock() else credential.launch(i)
    }

    private fun handle(i: Intent?) {
        // Re-opened from the recent-apps list: the system re-delivers the original intent.
        // It was handled when it first arrived and must not book a second time.
        if (i == null || (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        if (i.action == Widgets.ACTION_ADD) {
            vm.openAdd.value = true
            i.action = null
            return
        }
        if (i.action == NfcAdapter.ACTION_NDEF_DISCOVERED) {
            // The activity is exported (launcher), so other apps could send this action.
            // The system NFC dispatch always attaches a Tag and its id; ignore intents without
            // them. A determined local app could still forge both, so this path is also
            // rate-limited (NfcController.acceptIntent) and waits for the app lock (book()).
            val tag: Tag? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
            else @Suppress("DEPRECATION") i.getParcelableExtra(NfcAdapter.EXTRA_TAG)
            val id = i.getByteArrayExtra(NfcAdapter.EXTRA_ID)
            if (tag != null && id != null && nfc.acceptIntent(id)) NfcTag.parse(i)?.let { book(it) }
            i.action = null
        }
    }

    private companion object {
        const val MAX_PENDING_TAGS = 3
        const val PROMPT_DELAY_MS = 300L
    }
}
