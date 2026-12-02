package de.adebt

import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AutoBackupTest {
    private val day = 24 * 60 * 60 * 1000L

    @Test fun derivedKeyFileOpensWithPasswordAlone() {
        val pw = "my backup pw".toCharArray()
        val salt = Backup.newSalt()
        val key = Backup.deriveKey(pw, salt)
        val data = Backup.Data(listOf(Person(1, "Anna", 1000)), listOf(Debt(1, 1, 500, "Kino", 2000)), listOf(Payment(1, 1, 100, 3000)))
        val a = Backup.encryptWithKey(Backup.toJson(data).toByteArray(), salt, key)
        val b = Backup.encryptWithKey(Backup.toJson(data).toByteArray(), salt, key)
        assertFalse("fresh IV per file", a.contentEquals(b))
        val back = Backup.parse(String(Backup.decrypt(a, pw)))
        assertEquals(data.debts, back.debts)
        assertEquals(data.payments, back.payments)
    }

    @Test fun keepsOnlyNewestAutomaticFiles() {
        val names = listOf(
            "adebt-auto-2026-11-01.adebt", "adebt-auto-2026-11-08.adebt", "adebt-auto-2026-11-15.adebt",
            "adebt-auto-2026-11-22.adebt", "adebt-auto-2026-11-29.adebt",
            "adebt-backup-2026-01-01.adebt", "holiday.jpg", "adebt-auto-2026-11-01.adebt.bak",
        )
        assertEquals(listOf("adebt-auto-2026-11-01.adebt"), AutoBackup.toDelete(names, 4))
        assertEquals(emptyList<String>(), AutoBackup.toDelete(names.take(3), 4))
    }

    @Test fun fileNameMatchesPruningPattern() {
        val n = AutoBackup.fileName(LocalDate.of(2026, 12, 2))
        assertEquals("adebt-auto-2026-12-02.adebt", n)
        assertEquals(listOf(n), AutoBackup.toDelete(listOf(n, AutoBackup.fileName(LocalDate.of(2026, 12, 9))), 1))
    }

    @Test fun dueWeekly() {
        val now = 1_000 * day
        assertTrue(AutoBackup.isDue(0, now))
        assertFalse(AutoBackup.isDue(now - 3 * day, now))
        assertTrue(AutoBackup.isDue(now - 7 * day, now))
        assertTrue("inexact alarm a bit early", AutoBackup.isDue(now - 7 * day + 30 * 60 * 1000, now))
    }

    @Test fun nextRun() {
        val now = 1_000 * day
        assertEquals(now, AutoBackup.nextAt(0, 0, false, now))
        assertEquals(now + 4 * day, AutoBackup.nextAt(now - 3 * day, now - 3 * day, false, now))
        assertEquals(now, AutoBackup.nextAt(now - 9 * day, now - 9 * day, false, now))
        assertEquals("retry a day after a failure", now + day, AutoBackup.nextAt(now - 8 * day, now, true, now))
    }
}
