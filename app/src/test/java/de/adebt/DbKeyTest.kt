package de.adebt

import de.adebt.data.rawCipherKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The raw SQLCipher key must be exactly `x'` + 64 lower-case hex digits + `'`, or SQLCipher treats it as a passphrase. */
class DbKeyTest {
    private val hex = "0123456789abcdef".repeat(4)

    @Test fun wrapsHexSecretAsRawKey() {
        val raw = String(rawCipherKey(hex.toByteArray())!!)
        assertEquals("x'$hex'", raw)
        assertEquals(67, raw.length)
    }

    @Test fun rejectsAnythingElse() {
        assertNull(rawCipherKey(hex.dropLast(1).toByteArray()))
        assertNull(rawCipherKey((hex + "0").toByteArray()))
        assertNull(rawCipherKey(hex.uppercase().toByteArray()))
        assertNull(rawCipherKey(hex.replaceFirst('a', 'g').toByteArray()))
        assertNull(rawCipherKey(ByteArray(0)))
    }
}
