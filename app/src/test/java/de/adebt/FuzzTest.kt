package de.adebt

import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import de.adebt.data.computeStates
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

/**
 * Randomised tests for everything that reads untrusted or free-form input: typed amounts,
 * NFC tag payloads and backup files. A fixed seed keeps failures reproducible.
 */
class FuzzTest {
    private val r = Random(20261201)

    private val amountChars = "0123456789,.-+ e€\$' ٠١٩٫٬۱০१１x".toList()
    private fun randomAmountText() = (0 until r.nextInt(0, 25)).map { amountChars[r.nextInt(amountChars.size)] }.joinToString("")

    @Test fun parseCentsNeverThrowsAndStaysInRange() {
        repeat(200_000) {
            val s = randomAmountText()
            val c = try { parseCents(s) } catch (e: Throwable) { fail("'$s' threw $e"); null }
            if (c != null) assertTrue("'$s' -> $c", c in 1..MAX_CENTS)
        }
    }

    @Test fun everyAmountSurvivesTheEditField() {
        repeat(100_000) {
            val c = r.nextLong(1, MAX_CENTS + 1)
            assertEquals(c, parseCents(amountInput(centsToInput(c))))
        }
    }

    @Test fun bothSeparatorsMeanTheLastIsTheDecimalPoint() {
        assertEquals(100_050L, parseCents("1,000.50"))
        assertEquals(100_050L, parseCents("1.000,50"))
        assertEquals(123_456_789L, parseCents("1,234,567.89"))
        assertEquals(400_000L, parseCents("4.000")) // "4.000" = four thousand
        assertEquals(1L, parseCents("0.005")) // not "five" as thousands grouping (rounds to one cent)
        assertNull(parseCents("0.004"))
    }

    @Test fun amountFieldKeepsArabicDecimalSeparator() {
        assertEquals("١٢٫٥٠", amountInput("١٢٫٥٠"))
        assertEquals(1250L, parseCents(amountInput("١٢٫٥٠")))
        assertEquals("12,50", amountInput("12,50 €abc"))
        assertTrue(amountInput("9".repeat(1000)).length <= 20)
    }

    @Test fun cleanTextRemovesControlsAndKeepsEmojisWhole() {
        assertEquals("A B", cleanText(" A\nB ", 80))
        assertEquals("evil", cleanText("‮evil‬", 80))
        assertEquals("x", cleanText("⁦x⁩\u0000", 80))
        assertEquals("👨‍👩‍👧", cleanText("👨‍👩‍👧", 80)) // zero width joiner is kept
        repeat(20_000) {
            val s = (0 until r.nextInt(0, 120)).map { r.nextInt(0, 0x2FFFF).let { cp -> String(Character.toChars(cp)) } }.joinToString("")
            val max = r.nextInt(1, 100)
            val t = cleanText(s, max)
            assertTrue(t.length <= max)
            assertFalse(t.any { Character.isISOControl(it) || it in '‪'..'‮' || it in '⁦'..'⁩' })
            if (t.isNotEmpty()) assertFalse("split surrogate", Character.isHighSurrogate(t.last()))
        }
    }

    @Test fun percentIsNeverMisleading() {
        assertEquals(0, percentOf(0, 100))
        assertEquals(100, percentOf(100, 100))
        assertEquals(99, percentOf(9_999, 10_000)) // not "100 % paid back" while something is open
        assertEquals(1, percentOf(1, 10_000))
        assertEquals(0, percentOf(5, 0))
        repeat(10_000) {
            val total = r.nextLong(1, MAX_CENTS)
            assertTrue(percentOf(r.nextLong(0, total + 1), total) in 0..100)
        }
    }

    @Test fun nfcPayloadsNeverCrashOrBookInvalidData() {
        val base = """{"p":"Anna","a":250,"r":"Coffee"}"""
        val noise = "{}[]\":,0123456789eE.-\\u‮\n\u0000"
        repeat(100_000) {
            val b = StringBuilder(base)
            repeat(r.nextInt(1, 6)) {
                when (r.nextInt(3)) {
                    0 -> if (b.isNotEmpty()) b.deleteCharAt(r.nextInt(b.length))
                    1 -> b.insert(r.nextInt(b.length + 1), noise[r.nextInt(noise.length)])
                    else -> if (b.isNotEmpty()) b.setCharAt(r.nextInt(b.length), r.nextInt(0, 0xD000).toChar())
                }
            }
            val d = try { NfcTag.parsePayload(b.toString()) } catch (e: Throwable) { fail("$b threw $e"); null }
            if (d != null) {
                assertTrue(d.amount in 1..MAX_CENTS)
                assertTrue(d.person.isNotBlank() && d.person.length <= 80)
                assertTrue((d.reason?.length ?: 0) <= 200)
                assertFalse(d.person.any { Character.isISOControl(it) })
            }
        }
        // Deeply nested JSON must not take the app down (stack overflow).
        assertNull(NfcTag.parsePayload("[".repeat(8000)))
        assertNull(NfcTag.parsePayload("{\"p\":" + "[".repeat(8000)))
    }

    @Test fun nfcAmountMustBeWholeCents() {
        assertNull(NfcTag.parsePayload("""{"p":"A","a":2.99}"""))
        assertNull(NfcTag.parsePayload("""{"p":"A","a":"250"}"""))
        assertNull(NfcTag.parsePayload("""{"p":"A","a":true}"""))
        assertEquals("A B", NfcTag.parsePayload("""{"p":"A\nB","a":5}""")!!.person)
        assertEquals("evil", NfcTag.parsePayload("""{"p":"‮evil","a":5}""")!!.person)
    }

    private fun randomData(): Backup.Data {
        val persons = (1..r.nextInt(1, 5)).map { Person(it.toLong(), "P$it ${"🙂".repeat(r.nextInt(3))}", r.nextLong(0, 4_000_000_000_000)) }
        var id = 1L
        val debts = (0 until r.nextInt(0, 10)).map {
            Debt(
                id++, persons.random(r).id, r.nextLong(1, MAX_CENTS + 1), if (r.nextBoolean()) "r\"\\$it" else null,
                r.nextLong(0, 4_000_000_000_000), if (r.nextBoolean()) r.nextLong(0, 4_000_000_000_000) else null,
                if (r.nextInt(4) == 0) r.nextLong(0, 4_000_000_000_000) else null, r.nextInt(0, 2),
            )
        }
        val pays = (0 until r.nextInt(0, 6)).map { Payment(id++, persons.random(r).id, r.nextLong(1, MAX_CENTS + 1), r.nextLong(0, 4_000_000_000_000)) }
        return Backup.Data(persons, debts, pays)
    }

    @Test fun backupJsonRoundTripsRandomData() {
        repeat(2_000) {
            val d = randomData()
            val back = Backup.parse(Backup.toJson(d))
            assertEquals(d.persons, back.persons)
            assertEquals(d.debts, back.debts)
            assertEquals(d.payments, back.payments)
        }
    }

    /** Any change to a backup's content either parses into valid data or is rejected as a bad file. */
    @Test fun mutatedBackupJsonIsRejectedCleanly() {
        val noise = "{}[]\":,0123456789-.nulltrue"
        repeat(30_000) {
            val b = StringBuilder(Backup.toJson(randomData()))
            repeat(r.nextInt(1, 4)) {
                when (r.nextInt(3)) {
                    0 -> b.deleteCharAt(r.nextInt(b.length))
                    1 -> b.insert(r.nextInt(b.length + 1), noise[r.nextInt(noise.length)])
                    else -> b.setCharAt(r.nextInt(b.length), noise[r.nextInt(noise.length)])
                }
            }
            try {
                val d = Backup.parse(b.toString())
                val persons = d.persons.map { it.id }.toSet()
                assertTrue(d.debts.all { it.personId in persons && it.amount in 1..MAX_CENTS })
                assertTrue(d.payments.all { it.personId in persons && it.amount in 1..MAX_CENTS })
            } catch (e: Backup.BadFile) {
                // expected for most mutations
            } catch (e: Throwable) {
                fail("$b threw $e")
            }
        }
    }

    @Test fun structurallyHostileBackupsAreRejected() {
        fun bad(json: String) = try { Backup.parse(json); fail("accepted $json") } catch (e: Backup.BadFile) {}
        val ok = JSONObject(Backup.toJson(randomData()))
        bad("[".repeat(8000))
        bad(ok.put("persons", JSONArray().put(JSONObject().put("id", 1).put("name", "A").put("c", Long.MAX_VALUE))).toString())
        bad("""{"persons":[{"id":1,"name":"A","c":0}],"debts":[{"id":1,"p":2,"a":5,"r":null,"c":0,"due":null,"s":null}],"payments":[]}""")
        bad("""{"persons":[{"id":1,"name":"A","c":0}],"debts":[{"id":1,"p":1,"a":5,"r":null,"c":0,"due":null,"s":null,"src":7}],"payments":[]}""")
        bad("""{"persons":[{"id":1,"name":"A","c":0},{"id":1,"name":"B","c":0}],"debts":[],"payments":[]}""")
        bad("""{"v":2,"persons":[],"debts":[],"payments":[]}""")
    }

    @Test fun randomBackupFilesNeverCrash() {
        val pw = "pw".toCharArray()
        val good = Backup.encrypt("{}".toByteArray(), pw)
        repeat(5_000) {
            // Random bytes almost never start with the magic, so this stays fast.
            try { Backup.decrypt(r.nextBytes(r.nextInt(0, 80)), pw) } catch (e: Backup.BadFile) {} catch (e: Backup.WrongPassword) {}
        }
        // Truncated real files: each costs a full key derivation, so only a few.
        for (n in listOf(0, 5, 6, 22, 34, 49, 50, good.size - 1)) {
            try { Backup.decrypt(good.copyOf(n), pw); fail("accepted $n bytes") } catch (e: Backup.BadFile) {} catch (e: Backup.WrongPassword) {}
        }
    }

    @Test fun ledgerDoesNotDependOnStorageOrder() {
        repeat(5_000) {
            val d = randomData()
            val small = d.debts.map { it.copy(amount = r.nextLong(1, 500), createdAt = r.nextLong(0, 50), manualSettledAt = if (r.nextInt(4) == 0) r.nextLong(0, 60) else null) }
            val pays = d.payments.map { it.copy(amount = r.nextLong(1, 800), createdAt = r.nextLong(0, 60)) }
            fun key(l: List<de.adebt.data.PersonState>) = l.sortedBy { it.person.id }.map { s -> s.debts.map { it.paid to it.settledAt } to s.credit }
            val a = computeStates(d.persons, small, pays)
            val b = computeStates(d.persons.shuffled(r), small.shuffled(r), pays.shuffled(r))
            assertEquals(key(a), key(b))
            for (s in a) {
                assertEquals(s.payments.sumOf { it.amount }, s.debts.sumOf { it.paid } + s.credit)
                assertTrue(s.debts.all { it.paid in 0..it.debt.amount && it.open >= 0 })
                assertTrue(s.progress in 0f..1f)
            }
        }
    }
}
