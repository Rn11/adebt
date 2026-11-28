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
import java.time.ZoneId

object Reminders {
    private const val CHANNEL = "faellig"

    fun createChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL, L.channelName, NotificationManager.IMPORTANCE_DEFAULT)
        ch.description = L.channelDesc
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun pi(ctx: Context, id: Long) = PendingIntent.getBroadcast(
        ctx, id.toInt(), Intent(ctx, ReminderReceiver::class.java).putExtra("id", id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun schedule(ctx: Context, d: Debt) {
        val due = d.dueAt ?: return
        if (d.manualSettledAt != null) return
        val at = Prefs.reminderMinutes(ctx).let { m -> dueDate(due).atTime(m / 60, m % 60) }.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (at < System.currentTimeMillis()) return
        ctx.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(ctx, d.id))
    }

    fun cancel(ctx: Context, id: Long) = ctx.getSystemService(AlarmManager::class.java).cancel(pi(ctx, id))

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
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(id.toInt(), n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getLongExtra("id", -1)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDb.get(ctx).dao()
                val states = computeStates(dao.allPersons(), dao.allDebts(), dao.allPayments())
                for (s in states) {
                    val d = s.active.firstOrNull { it.debt.id == id } ?: continue
                    // With the app lock or "hide amounts" on, a notification must not reveal names or amounts.
                    if (Prefs.lockEnabled(ctx) || Prefs.hideAmounts(ctx)) Reminders.show(ctx, id, L.dueNotifText, L.dueNotifOpen)
                    else Reminders.show(
                        ctx, id, L.dueNotif(s.person.name, d.open.money()),
                        d.debt.reason ?: L.dueNotifText,
                    )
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
            try { Reminders.rescheduleAll(ctx) } finally { pending.finish() }
        }
    }
}
