package de.adebt

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Binds the app lock to the Android Keystore. Unlocking needs a cipher operation with a key that
 * the Keystore releases only after the user authenticated, so a hooked or skipped callback alone
 * does not open the app.
 *
 * - API 30+: the key needs authentication for every use. BiometricPrompt gets the initialised
 *   cipher as CryptoObject (strong biometrics or the device PIN/pattern/password).
 * - API 26-29: crypto cannot be combined with the device credential there, so the key is
 *   time-bound: any screen-lock or strong biometric authentication authorises it for a few
 *   seconds, and the app checks the key afterwards.
 *
 * The key protects nothing on disk; it only proves the authentication. If it is invalidated
 * (new fingerprint, screen lock changed) it is simply created again, so the user is never locked
 * out of the app.
 */
object LockKey {
    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "adebt_lock"
    /** Validity of the time-bound key on API 26-29. */
    private const val VALIDITY_S = 30

    /** Whether the prompt carries a CryptoObject (key needs authentication per use). */
    fun perUse(sdk: Int = Build.VERSION.SDK_INT) = sdk >= Build.VERSION_CODES.R

    /**
     * An encrypt cipher initialised with the per-use key (API 30+), for BiometricPrompt's
     * CryptoObject. An invalidated key is replaced once. Throws if the Keystore fails.
     */
    fun cipherForPrompt(): Cipher = retryOnce({ it is KeyPermanentlyInvalidatedException }, ::reset) { Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) } }

    /**
     * API 26-29: true if the time-bound key can be used right now, i.e. the user authenticated
     * within the last [VALIDITY_S] seconds. An invalidated key is replaced and counts as "not yet".
     */
    fun timeBoundAuthorised(): Boolean = try {
        useCipher(Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) })
    } catch (e: KeyPermanentlyInvalidatedException) {
        reset(); false
    } catch (e: Exception) {
        false // UserNotAuthenticatedException and Keystore errors
    }

    /** Removes the key, e.g. when the app lock is turned off. */
    fun reset() {
        try { KeyStore.getInstance(STORE).apply { load(null) }.deleteEntry(ALIAS) } catch (_: Exception) {}
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(STORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
        if (perUse()) {
            spec.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
            spec.setInvalidatedByBiometricEnrollment(true)
        } else {
            @Suppress("DEPRECATION") spec.setUserAuthenticationValidityDurationSeconds(VALIDITY_S)
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply { init(spec.build()) }.generateKey()
    }

    const val TRANSFORMATION = "AES/GCM/NoPadding"
}

/**
 * Runs the cipher operation that proves the authentication: encrypts a fixed challenge. Returns
 * false if the cipher is missing, not initialised or not authorised by the Keystore.
 */
fun useCipher(cipher: Cipher?): Boolean = try {
    cipher != null && cipher.doFinal(LOCK_CHALLENGE).size > LOCK_CHALLENGE.size
} catch (e: Exception) {
    false
}

private val LOCK_CHALLENGE = "adebt-unlock".toByteArray()

/** Calls [block]; if it fails with an exception matching [retry], calls [reset] and tries once more. */
inline fun <T> retryOnce(retry: (Exception) -> Boolean, reset: () -> Unit, block: () -> T): T = try {
    block()
} catch (e: Exception) {
    if (!retry(e)) throw e
    reset()
    block()
}
