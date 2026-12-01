package de.adebt

import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import de.adebt.data.computeStates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LogicTest {
    private val anna = Person(1, "Anna", 0)
    private fun debt(id: Long, amount: Long, at: Long, settled: Long? = null) =
        Debt(id, 1, amount, null, at, null, settled)
    private fun pay(id: Long, amount: Long, at: Long) = Payment(id, 1, amount, at)

    @Test fun paymentsFillOldestDebtFirst() {
        val s = computeStates(listOf(anna), listOf(debt(2, 500, 20), debt(1, 1000, 10)), listOf(pay(1, 1200, 30))).single()
        assertEquals(listOf(1L, 2L), s.debts.map { it.debt.id })
        assertTrue(s.debts[0].settled)
        assertEquals(200, s.debts[1].paid)
        assertEquals(300, s.open)
        assertEquals(0, s.credit)
    }

    @Test fun overpaymentBecomesCredit() {
        val s = computeStates(listOf(anna), listOf(debt(1, 1000, 10)), listOf(pay(1, 1500, 20))).single()
        assertEquals(0, s.open)
        assertEquals(500, s.credit)
    }

    @Test fun manuallySettledDebtIsSkippedByLaterPayments() {
        val s = computeStates(listOf(anna), listOf(debt(1, 1000, 10, settled = 15), debt(2, 400, 12)), listOf(pay(1, 400, 20))).single()
        assertEquals(0, s.debts[0].paid)
        assertTrue(s.debts[0].manual)
        assertTrue(s.debts[1].settled)
        assertEquals(0, s.open)
    }

    @Test fun otherPersonsAreNotAffected() {
        val ben = Person(2, "Ben", 0)
        val states = computeStates(listOf(anna, ben), listOf(debt(1, 1000, 10), Debt(2, 2, 700, null, 10)), listOf(pay(1, 1000, 20)))
        assertEquals(0, states[0].open)
        assertEquals(700, states[1].open)
    }

    @Test fun randomHistoriesKeepTheBooksBalanced() {
        val rnd = Random(42)
        repeat(500) {
            val debts = List(rnd.nextInt(0, 8)) { i ->
                debt(i + 1L, rnd.nextLong(1, 5000), rnd.nextLong(0, 100), if (rnd.nextInt(5) == 0) rnd.nextLong(0, 100) else null)
            }
            val pays = List(rnd.nextInt(0, 8)) { i -> pay(i + 1L, rnd.nextLong(1, 5000), rnd.nextLong(0, 100)) }
            val s = computeStates(listOf(anna), debts, pays).single()
            // Every paid cent is either on a debt or kept as credit; nothing is lost or invented.
            assertEquals(pays.sumOf { it.amount }, s.debts.sumOf { it.paid } + s.credit)
            s.debts.forEach {
                assertTrue(it.paid in 0..it.debt.amount)
                assertTrue(it.open >= 0)
                if (it.paid == it.debt.amount) assertTrue(it.settled)
            }
            // Credit only remains when nothing is open any more.
            if (s.credit > 0) assertEquals(0, s.open)
            assertFalse(s.open < 0)
        }
    }

    @Test fun editKeepsIdentityAndCleansReason() {
        val old = Debt(7, 1, 1000, "Pizza", 123, null, 456, Debt.SOURCE_NFC)
        val e = de.adebt.data.editedDebt(old, 2, 1500, "   ", 999)
        assertEquals(7, e.id); assertEquals(123, e.createdAt); assertEquals(Debt.SOURCE_NFC, e.source)
        assertEquals(456L, e.manualSettledAt)
        assertEquals(2, e.personId); assertEquals(1500, e.amount); assertEquals(null, e.reason); assertEquals(999L, e.dueAt)
        assertEquals("Kino", de.adebt.data.editedDebt(old, 1, 1000, " Kino ", null).reason)
    }

    @Test fun raisingAPaidAmountReopensTheDebt() {
        val paid = debt(1, 1000, 10)
        val before = computeStates(listOf(anna), listOf(paid), listOf(pay(1, 1000, 20))).single()
        assertTrue(before.debts.single().settled)
        val edited = de.adebt.data.editedDebt(paid, 1, 1500, null, null)
        val after = computeStates(listOf(anna), listOf(edited), listOf(pay(1, 1000, 20))).single()
        assertFalse(after.debts.single().settled)
        assertEquals(500, after.open)
    }

    @Test fun loweringAnAmountTurnsOverpaymentIntoCredit() {
        val d = debt(1, 1000, 10)
        val s = computeStates(listOf(anna), listOf(de.adebt.data.editedDebt(d, 1, 600, null, null)), listOf(pay(1, 1000, 20))).single()
        assertTrue(s.debts.single().settled)
        assertEquals(400, s.credit)
    }
}
