package de.adebt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class RemindersTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private val due = LocalDate.of(2026, 12, 1)
    private val nine = 9 * 60
    private fun at(d: LocalDate, h: Int = 9) = d.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun onDueDateThenAfterThreeAndSevenDays() {
        assertEquals(at(due), Reminders.nextAt(due, nine, zone, at(due.minusDays(2))))
        assertEquals(at(due.plusDays(3)), Reminders.nextAt(due, nine, zone, at(due)))
        assertEquals(at(due.plusDays(3)), Reminders.nextAt(due, nine, zone, at(due.plusDays(2), 20)))
        assertEquals(at(due.plusDays(7)), Reminders.nextAt(due, nine, zone, at(due.plusDays(3))))
        assertNull(Reminders.nextAt(due, nine, zone, at(due.plusDays(7))))
    }

    @Test fun tomorrowComesBeforeTheNextFollowUp() {
        val now = at(due, 10)
        val tomorrow = Reminders.tomorrowAt(due, nine, zone)
        assertEquals(at(due.plusDays(1)), tomorrow)
        assertEquals(tomorrow, Reminders.nextAt(due, nine, zone, now, tomorrow))
        // Once it has fired, the follow-ups continue.
        assertEquals(at(due.plusDays(3)), Reminders.nextAt(due, nine, zone, tomorrow, tomorrow))
    }

    @Test fun tomorrowStillWorksAfterTheLastFollowUp() {
        val now = at(due.plusDays(7), 10)
        val tomorrow = Reminders.tomorrowAt(due.plusDays(7), nine, zone)
        assertEquals(tomorrow, Reminders.nextAt(due, nine, zone, now, tomorrow))
    }
}
