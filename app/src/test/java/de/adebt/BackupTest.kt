package de.adebt

import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class BackupTest {
    private val pw get() = "correct horse".toCharArray()
    private val data = Backup.Data(
        listOf(Person(1, "Anna", 1000), Person(2, "Ben \"B\" Müller", 2000, icon = 5)),
        listOf(
            Debt(1, 1, 1250, "Pizza 🍕", 3000, 86_400_000, null),
            Debt(2, 2, 99, null, 4000, null, 5000, Debt.SOURCE_NFC),
            Debt(3, 1, 2000, "Netflix", 7000, repeatDay = 31),
        ),
        listOf(Payment(1, 1, 250, 6000)),
    )

    private inline fun <reified T : Throwable> assertThrows(block: () -> Unit) {
        try { block() } catch (e: Throwable) { if (e is T) return else throw e }
        fail("expected ${T::class.java.simpleName}")
    }

    @Test fun roundTrip() {
        val file = Backup.encrypt(Backup.toJson(data).toByteArray(), pw)
        val back = Backup.parse(String(Backup.decrypt(file, pw)))
        assertEquals(data.persons, back.persons)
        assertEquals(data.debts, back.debts)
        assertEquals(data.payments, back.payments)
    }

    @Test fun fileDoesNotContainPlaintextAndIsRandomised() {
        val a = Backup.encrypt(Backup.toJson(data).toByteArray(), pw)
        val b = Backup.encrypt(Backup.toJson(data).toByteArray(), pw)
        assertFalse(String(a, Charsets.ISO_8859_1).contains("Anna"))
        assertFalse(a.contentEquals(b))
        assertFalse(a.copyOfRange(6, 34).contentEquals(b.copyOfRange(6, 34))) // salt and IV differ
    }

    @Test fun wrongPasswordIsRejected() {
        val file = Backup.encrypt("{}".toByteArray(), pw)
        assertThrows<Backup.WrongPassword> { Backup.decrypt(file, "wrong horse".toCharArray()) }
    }

    @Test fun everyManipulatedByteIsDetected() {
        val file = Backup.encrypt(Backup.toJson(data).toByteArray(), pw)
        // Header (salt, IV), ciphertext and tag: flip one bit at a few positions each.
        for (i in listOf(6, 21, 22, 33, 34, file.size / 2, file.size - 1)) {
            val bad = file.clone().also { it[i] = (it[i].toInt() xor 1).toByte() }
            assertThrows<Backup.WrongPassword> { Backup.decrypt(bad, pw) }
        }
        assertThrows<Backup.WrongPassword> { Backup.decrypt(file.copyOf(file.size - 1), pw) }
    }

    @Test fun newFileCannotBeDowngradedToTheOldFormat() {
        val file = Backup.encrypt("{}".toByteArray(), pw)
        file[5] = '1'.code.toByte() // "ADEBT2" -> "ADEBT1"
        assertThrows<Backup.WrongPassword> { Backup.decrypt(file, pw) }
    }

    @Test fun otherFilesAreRejected() {
        assertThrows<Backup.BadFile> { Backup.decrypt(ByteArray(0), pw) }
        assertThrows<Backup.BadFile> { Backup.decrypt("ADEBT2".toByteArray(), pw) }
        assertThrows<Backup.BadFile> { Backup.decrypt(ByteArray(500) { 7 }, pw) }
    }

    @Test fun oldFormatIsStillReadable() {
        // Written the way versions up to 1.3.0 did: "ADEBT1", 210,000 rounds, no associated data.
        val salt = ByteArray(16) { it.toByte() }
        val iv = ByteArray(12) { (it + 50).toByte() }
        val key = SecretKeySpec(
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pw, salt, 210_000, 256)).encoded, "AES",
        )
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plain = Backup.toJson(data).toByteArray()
        val file = "ADEBT1".toByteArray() + salt + iv + c.doFinal(plain)
        assertArrayEquals(plain, Backup.decrypt(file, pw))
    }

    private fun json(persons: String = """[{"id":1,"name":"Anna","c":1}]""", debts: String = "[]", payments: String = "[]") =
        """{"v":1,"persons":$persons,"debts":$debts,"payments":$payments}"""

    @Test fun acceptsMinimalFile() {
        assertTrue(Backup.parse(json()).debts.isEmpty())
        assertEquals(1, Backup.parse(json(debts = """[{"id":1,"p":1,"a":5,"r":null,"c":1,"due":null,"s":null}]""")).debts.size)
    }

    @Test fun rejectsInconsistentContent() {
        val d = """{"id":1,"p":1,"a":5,"r":null,"c":1,"due":null,"s":null}"""
        listOf(
            "", "null", "[]", "{}", """{"v":1}""", """{"v":2,"persons":[],"debts":[],"payments":[]}""",
            json(persons = """[{"id":1,"name":"Anna"}]"""), // missing field
            json(persons = """[{"id":1,"name":"A","c":1},{"id":1,"name":"B","c":1}]"""), // duplicate id
            json(persons = """[{"id":0,"name":"A","c":1}]"""),
            json(persons = """[{"id":1,"name":"  ","c":1}]"""),
            json(persons = """[{"id":1,"name":"${"x".repeat(Backup.MAX_NAME + 1)}","c":1}]"""),
            json(persons = """[{"id":1,"name":"A","c":${Long.MAX_VALUE}}]"""),
            json(debts = "[$d,$d]"), // duplicate id
            json(debts = d.replace(""""p":1""", """"p":9""").let { "[$it]" }), // unknown person
            json(debts = d.replace(""""a":5""", """"a":0""").let { "[$it]" }),
            json(debts = d.replace(""""a":5""", """"a":-5""").let { "[$it]" }),
            json(debts = d.replace(""""a":5""", """"a":${MAX_CENTS + 1}""").let { "[$it]" }),
            json(debts = d.replace(""""due":null""", """"due":${Long.MAX_VALUE}""").let { "[$it]" }),
            json(debts = d.replace(""""s":null""", """"s":${Long.MIN_VALUE}""").let { "[$it]" }),
            json(debts = d.replace(""""r":null""", """"r":"${"x".repeat(Backup.MAX_REASON + 1)}"""").let { "[$it]" }),
            json(payments = """[{"id":1,"p":9,"a":5,"c":1}]"""),
            json(payments = """[{"id":1,"p":1,"a":0,"c":1}]"""),
            json(payments = """[{"id":1,"p":1,"a":5,"c":-9999999999999999}]"""),
            json(payments = """[{"id":1,"p":1,"a":5,"c":1},{"id":1,"p":1,"a":5,"c":1}]"""),
            json(payments = """{"id":1}"""),
        ).forEach { content ->
            assertThrows<Backup.BadFile> { Backup.parse(content) }
        }
    }

    @Test fun oversizedFilesAreRejectedWhileReading() {
        assertEquals(100, Backup.readCapped(ByteArrayInputStream(ByteArray(100)), 100).size)
        assertThrows<Backup.BadFile> { Backup.readCapped(ByteArrayInputStream(ByteArray(101)), 100) }
    }

    @Test fun nfcSourceSurvivesAndOldBackupsCountAsManual() {
        val back = Backup.parse(Backup.toJson(data))
        assertEquals(Debt.SOURCE_NFC, back.debts.first { it.id == 2L }.source)
        // Backups from before 1.5.0 have no "src" field.
        val old = Backup.parse(json(debts = """[{"id":1,"p":1,"a":100,"r":null,"c":1,"due":null,"s":null}]"""))
        assertEquals(Debt.SOURCE_MANUAL, old.debts.single().source)
    }

    @Test fun rejectsUnknownSource() {
        assertThrows<Backup.BadFile> {
            Backup.parse(json(debts = """[{"id":1,"p":1,"a":100,"r":null,"c":1,"due":null,"s":null,"src":7}]"""))
        }
    }

    @Test fun olderBackupsWithoutRepeatAndIconStillLoad() {
        val json = """{"v":1,"persons":[{"id":1,"name":"Anna","c":1}],
            "debts":[{"id":1,"p":1,"a":100,"r":null,"c":2,"due":null,"s":null}],"payments":[]}"""
        val d = Backup.parse(json)
        assertEquals(0, d.persons.single().icon)
        assertEquals(0, d.debts.single().repeatDay)
    }

    @Test fun invalidRepeatDayOrIconIsRejected() {
        fun json(rep: Int, icon: Int) = """{"v":1,"persons":[{"id":1,"name":"Anna","c":1,"icon":$icon}],
            "debts":[{"id":1,"p":1,"a":100,"r":null,"c":2,"due":null,"s":null,"rep":$rep}],"payments":[]}"""
        Backup.parse(json(31, de.adebt.data.PERSON_ICONS))
        for ((rep, icon) in listOf(32 to 0, -1 to 0, 0 to -1, 0 to de.adebt.data.PERSON_ICONS + 1)) {
            assertThrows<Backup.BadFile> { Backup.parse(json(rep, icon)) }
        }
    }
}
