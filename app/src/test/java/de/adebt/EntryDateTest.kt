package de.adebt

import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import de.adebt.data.computeStates
import de.adebt.data.editedDebt
import de.adebt.data.onDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Entries dated in the past (the day the money was lent). */
class EntryDateTest {
    private val berlin: ZoneId = ZoneId.of("Europe/Berlin")
    private fun at(y: Int, m: Int, d: Int, h: Int, z: ZoneId = berlin) = LocalDateTime.of(y, m, d, h, 30).atZone(z).toInstant().toEpochMilli()

    @Test fun todayKeepsTheExactTime() {
        val now = at(2026, 12, 8, 21)
        assertEquals(now, onDay(now, LocalDate.of(2026, 12, 8), berlin, now))
    }

    @Test fun earlierDayKeepsTimeOfDay() {
        val now = at(2026, 12, 8, 21)
        assertEquals(at(2026, 12, 5, 21), onDay(now, LocalDate.of(2026, 12, 5), berlin, now))
    }

    @Test fun neverInTheFuture() {
        val now = at(2026, 12, 8, 9)
        val old = at(2026, 12, 1, 18)
        // Moving an evening entry to today (morning now) must not put it after now.
        assertEquals(now, onDay(old, LocalDate.of(2026, 12, 8), berlin, now))
        assertEquals(now, onDay(now, LocalDate.of(2027, 1, 1), berlin, now))
    }

    @Test fun acrossDaylightSavingChange() {
        val now = at(2026, 12, 8, 21)
        assertEquals(at(2026, 7, 1, 21), onDay(now, LocalDate.of(2026, 7, 1), berlin, now))
    }

    @Test fun editKeepsOrChangesTheDate() {
        val d = Debt(1, 1, 1000, null, at(2026, 12, 8, 12))
        assertEquals(d.createdAt, editedDebt(d, 1, 1000, null, null).createdAt)
        assertEquals(42L, editedDebt(d, 1, 1000, null, null, createdAt = 42L).createdAt)
    }

    @Test fun backdatedDebtIsPaidFirst() {
        val p = Person(1, "Anna", 0)
        val newer = Debt(1, 1, 1000, "new", at(2026, 12, 7, 12, ZoneOffset.UTC))
        val older = Debt(2, 1, 500, "old", onDay(at(2026, 12, 8, 12, ZoneOffset.UTC), LocalDate.of(2026, 12, 5), ZoneOffset.UTC, Long.MAX_VALUE))
        val s = computeStates(listOf(p), listOf(newer, older), listOf(Payment(1, 1, 500, at(2026, 12, 8, 13, ZoneOffset.UTC)))).single()
        assertEquals(0L, s.debts.single { it.debt.id == 2L }.open)
        assertEquals(1000L, s.debts.single { it.debt.id == 1L }.open)
    }
}
