package de.adebt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.crypto.Cipher
import javax.crypto.KeyGenerator

class LockKeyTest {
    private fun cipher() = Cipher.getInstance(LockKey.TRANSFORMATION)
    private fun key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun initialisedCipherProvesTheUnlock() {
        assertTrue(useCipher(cipher().apply { init(Cipher.ENCRYPT_MODE, key()) }))
    }

    @Test fun missingOrUnusableCipherDoesNotUnlock() {
        // A skipped or hooked callback has no cipher the Keystore released.
        assertFalse(useCipher(null))
        assertFalse(useCipher(cipher()))
    }

    @Test fun cryptoObjectOnlyFromApi30() {
        // API 29 and older reject a CryptoObject together with the device PIN.
        assertFalse(LockKey.perUse(29))
        assertTrue(LockKey.perUse(30))
        assertTrue(LockKey.perUse(35))
    }

    @Test fun invalidatedKeyIsReplacedOnce() {
        var resets = 0
        var calls = 0
        val r = retryOnce({ it is IllegalStateException }, { resets++ }) {
            if (++calls == 1) throw IllegalStateException("invalidated") else "ok"
        }
        assertEquals("ok", r)
        assertEquals(1, resets)
    }

    @Test fun otherErrorsAreNotRetried() {
        var resets = 0
        assertThrows(IllegalArgumentException::class.java) {
            retryOnce({ it is IllegalStateException }, { resets++ }) { throw IllegalArgumentException() }
        }
        assertEquals(0, resets)
    }

    @Test fun unlockUsesTheCryptoObject() {
        // Guards CodeQL "insecure local authentication": success must go through the cipher.
        val src = listOf("src/main/java/de/adebt/MainActivity.kt", "app/src/main/java/de/adebt/MainActivity.kt")
            .map(::File).first { it.exists() }.readText()
        val success = src.substringAfter("onAuthenticationSucceeded").substringBefore("onAuthenticationError")
        assertTrue(success.contains("useCipher(result.cryptoObject?.cipher)"))
        assertTrue(src.contains("prompt.authenticate(crypto, cancel"))
    }
}
