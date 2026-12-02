package de.adebt

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.adebt.data.AppDb
import de.adebt.data.Debt
import de.adebt.data.computeStates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

object Reminders {
    private const val CHANNEL = "faellig"

    fun createChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL, L.channelName, NotificationManager.IMPORTANCE_DEFAULT)
        ch.description = L.channelDesc
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    const val ACTION_SNOOZE = "de.adebt.action.REMIND_TOMORROW"
    /** Reminder days relative to the due date: on the day, then again 3 and 7 days later while still open. */
    val FOLLOW_UP_DAYS = listOf(0L, 3L, 7L)

    /**
     * Next reminder moment after [now] for a debt due on [dueDay], or null when none is left.
     * [snoozeUntil] is an extra moment chosen with "Remind me tomorrow".
     */
    fun nextAt(dueDay: LocalDate, minutes: Int, zone: ZoneId, now: Long, snoozeUntil: Long? = null): Long? =
        (FOLLOW_UP_DAYS.map { dueDay.plusDays(it).atTime(minutes / 60, minutes % 60).atZone(zone).toInstant().toEpochMilli() } +
            listOfNotNull(snoozeUntil))
            .filter { it > now }.minOrNull()

    /** "Remind me tomorrow": tomorrow at the usual reminder time. */
    fun tomorrowAt(today: LocalDate, minutes: Int, zone: ZoneId): Long =
        today.plusDays(1).atTime(minutes / 60, minutes % 60).atZone(zone).toInstant().toEpochMilli()

    private fun pi(ctx: Context, id: Long) = PendingIntent.getBroadcast(
        ctx, id.toInt(), Intent(ctx, ReminderReceiver::class.java).putExtra("id", id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun snoozePrefs(ctx: Context) = ctx.getSharedPreferences("adebt_snooze", Context.MODE_PRIVATE)
    private fun snoozeUntil(ctx: Context, id: Long) = snoozePrefs(ctx).getLong("$id", 0).takeIf { it > 0 }
    fun snooze(ctx: Context, id: Long) {
        val at = tomorrowAt(LocalDate.now(), Prefs.reminderMinutes(ctx), ZoneId.systemDefault())
        snoozePrefs(ctx).edit().putLong("$id", at).apply()
        NotificationManagerCompat.from(ctx).cancel(id.toInt())
    }

    fun schedule(ctx: Context, d: Debt) {
        val due = d.dueAt ?: return
        if (d.manualSettledAt != null) return
        val now = System.currentTimeMillis()
        // A "tomorrow" reminder that has passed is used up.
        val snooze = snoozeUntil(ctx, d.id)?.takeIf { it > now }
        if (snooze == null) snoozePrefs(ctx).edit().remove("${d.id}").apply()
        val at = nextAt(dueDate(due), Prefs.reminderMinutes(ctx), ZoneId.systemDefault(), now, snooze) ?: return
        ctx.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(ctx, d.id))
    }

    fun cancel(ctx: Context, id: Long) {
        ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, id))
        snoozePrefs(ctx).edit().remove("$id").apply()
    }

    suspend fun rescheduleAll(ctx: Context) {
        AppDb.get(ctx).dao().allDebts().forEach { schedule(ctx, it) }
    }

    fun show(ctx: Context, id: Long, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        createChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val snooze = PendingIntent.getBroadcast(
            ctx, id.toInt(), Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_SNOOZE).putExtra("id", id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .addAction(0, L.remindTomorrow, snooze)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(id.toInt(), n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getLongExtra("id", -1)
        if (id <= 0) return
        val snooze = intent.action == Reminders.ACTION_SNOOZE
        if (snooze) Reminders.snooze(ctx, id)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDb.get(ctx).dao()
                val states = computeStates(dao.allPersons(), dao.allDebts(), dao.allPayments())
                for (s in states) {
                    val d = s.active.firstOrNull { it.debt.id == id } ?: continue
                    if (!snooze) {
                        val overdue = d.debt.dueAt?.let { isOverdue(it) } == true
                        // With the app lock or "hide amounts" on, a notification must not reveal names or amounts.
                        if (Prefs.lockEnabled(ctx) || Prefs.hideAmounts(ctx)) Reminders.show(
                            ctx, id, if (overdue) L.overdueNotifText else L.dueNotifText, L.dueNotifOpen,
                        )
                        else Reminders.show(
                            ctx, id,
                            if (overdue) L.overdueNotif(s.person.name, d.open.money()) else L.dueNotif(s.person.name, d.open.money()),
                            d.debt.reason ?: if (overdue) L.overdueNotifText else L.dueNotifText,
                        )
                    }
                    // Plan the next follow-up (3 and 7 days after the due date) or the "tomorrow" reminder.
                    Reminders.schedule(ctx, d.debt)
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { Reminders.rescheduleAll(ctx) }
                runCatching { AutoBackup.schedule(ctx) }
                runCatching { Repeats.run(ctx) }
            } finally { pending.finish() }
        }
    }
}
