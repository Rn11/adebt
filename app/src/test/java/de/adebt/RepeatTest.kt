package de.adebt

import de.adebt.data.AppDb
import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import de.adebt.data.computeStates
import de.adebt.data.dueRepeats
import de.adebt.data.nextMonthly
import de.adebt.data.overview
import de.adebt.data.repeatDayOf
import de.adebt.data.series
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Monthly repeating debts, the share-image overview and the 2 -> 3 database migration. */
class RepeatTest {
    private val utc: ZoneId = ZoneOffset.UTC
    private fun at(y: Int, m: Int, d: Int, h: Int = 12) = LocalDateTime.of(y, m, d, h, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay() * 86_400_000L
    private fun series(created: Long, day: Int, due: Long? = null) =
        Debt(1, 1, 2000, "Netflix", created, dueAt = due, repeatDay = day)

    @Test fun nextMonthKeepsDayAndTime() {
        assertEquals(at(2026, 2, 5), nextMonthly(at(2026, 1, 5), 5, utc))
        assertEquals(at(2027, 1, 5), nextMonthly(at(2026, 12, 5), 5, utc))
    }

    @Test fun shortMonthsUseTheirLastDayWithoutDrifting() {
        var t = at(2026, 1, 31)
        val days = (1..4).map { t = nextMonthly(t, 31, utc); LocalDateTime.ofEpochSecond(t / 1000, 0, ZoneOffset.UTC).toLocalDate() }
        assertEquals(listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30), LocalDate.of(2026, 5, 31)), days)
        assertEquals(29, LocalDateTime.ofEpochSecond(nextMonthly(at(2028, 1, 31), 31, utc) / 1000, 0, ZoneOffset.UTC).dayOfMonth)
    }

    @Test fun repeatDayIsTheLocalDay() {
        assertEquals(5, repeatDayOf(at(2026, 3, 5), utc))
        assertEquals(4, repeatDayOf(at(2026, 3, 5, 1), ZoneId.of("America/New_York")))
    }

    @Test fun nothingIsDueBeforeTheDay() {
        assertTrue(dueRepeats(listOf(series(at(2026, 1, 5), 5)), at(2026, 2, 5, 11), utc).isEmpty())
        assertTrue(dueRepeats(listOf(series(at(2026, 1, 5), 5).copy(repeatDay = 0)), at(2027, 1, 1), utc).isEmpty())
    }

    @Test fun dueMonthsAreBookedAndOnlyTheNewestCarriesTheSeriesOn() {
        val old = series(at(2026, 1, 5), 5, due = day(2026, 1, 20)).copy(manualSettledAt = at(2026, 1, 6))
        val (stop, copies) = dueRepeats(listOf(old), at(2026, 4, 10), utc).single()
        assertEquals(old, stop)
        assertEquals(listOf(at(2026, 2, 5), at(2026, 3, 5), at(2026, 4, 5)), copies.map { it.createdAt })
        assertEquals(listOf(0, 0, 5), copies.map { it.repeatDay })
        assertEquals(listOf(day(2026, 2, 20), day(2026, 3, 20), day(2026, 4, 20)), copies.map { it.dueAt })
        assertTrue(copies.all { it.id == 0L && it.manualSettledAt == null && it.amount == 2000L && it.reason == "Netflix" && it.personId == 1L })
        // The next run starts from the newest copy: nothing is booked twice.
        assertTrue(dueRepeats(listOf(stop.copy(repeatDay = 0)) + copies, at(2026, 4, 10), utc).isEmpty())
    }

    @Test fun longPausesAreCapped() {
        val copies = dueRepeats(listOf(series(at(2000, 1, 5), 5)), at(2026, 1, 1), utc).single().second
        assertEquals(de.adebt.data.MAX_REPEAT_CATCH_UP, copies.size)
        assertEquals(5, copies.last().repeatDay)
    }

    @Test fun seriesListsOnlyRepeatingEntries() {
        val s = computeStates(listOf(Person(1, "Anna", 0)), listOf(series(1, 5), series(2, 0).copy(id = 2)), emptyList()).single()
        assertEquals(listOf(1L), s.series.map { it.id })
    }

    @Test fun overviewShowsOpenItemsAndPaymentsSinceTheOldestOne() {
        val anna = Person(1, "Anna", 0)
        val debts = listOf(Debt(1, 1, 1000, "A", 10), Debt(2, 1, 500, "B", 30), Debt(3, 1, 700, "C", 50))
        val pays = listOf(Payment(1, 1, 1000, 20), Payment(2, 1, 200, 40), Payment(3, 1, 100, 60))
        val o = computeStates(listOf(anna), debts, pays).single().overview()
        assertEquals(listOf(2L, 3L), o.items.map { it.debt.id })
        assertEquals(listOf(3L, 2L), o.payments.map { it.id }) // payment 1 only settled item A
        assertEquals(900, o.open)
        val cut = computeStates(listOf(anna), debts, pays).single().overview(maxItems = 1, maxPayments = 1)
        assertEquals(1, cut.moreItems)
        assertEquals(1, cut.morePayments)
    }

    @Test fun overviewOfASettledPersonIsEmpty() {
        val s = computeStates(listOf(Person(1, "A", 0)), listOf(Debt(1, 1, 100, null, 1)), listOf(Payment(1, 1, 100, 2))).single()
        val o = s.overview()
        assertTrue(o.items.isEmpty() && o.payments.isEmpty())
        assertEquals(0, o.open)
    }

    @Test fun migrationAddsColumnsWithDefaultsThatMatchTheEntities() {
        // Room checks the schema after migrating: the columns must be NOT NULL with default 0,
        // like @ColumnInfo(defaultValue = "0") on Debt.repeatDay and Person.icon.
        assertEquals(
            listOf(
                "ALTER TABLE debt ADD COLUMN repeatDay INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE person ADD COLUMN icon INTEGER NOT NULL DEFAULT 0",
            ),
            AppDb.SQL_2_3,
        )
        assertEquals(2, AppDb.MIGRATION_2_3.startVersion)
        assertEquals(3, AppDb.MIGRATION_2_3.endVersion)
        assertEquals(0, Debt(0, 1, 1, null, 0).repeatDay)
        assertEquals(0, Person(0, "A", 0).icon)
        assertNull(Debt(0, 1, 1, null, 0).dueAt)
    }
}
