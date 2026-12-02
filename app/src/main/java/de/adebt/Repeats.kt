package de.adebt

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.adebt.data.AdebtDao
import de.adebt.data.AppDb
import de.adebt.data.Debt
import de.adebt.data.nextMonthly
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId

/**
 * Monthly repeating debts ("Repeat every month" in the add sheet, off by default).
 * The newest entry of a series carries its day of the month; when that day comes, a copy is
 * booked and carries the series on. Missed months are booked when the app or the alarm runs next.
 */
object Repeats {
    private val lock = Mutex()

    /** Books every due copy, plans reminders for them and the alarm for the next one. Returns the new entries. */
    suspend fun run(ctx: Context, dao: AdebtDao = AppDb.get(ctx).dao()): List<Debt> = lock.withLock {
        val added = dao.applyRepeats(System.currentTimeMillis(), ZoneId.systemDefault())
        added.forEach { Reminders.schedule(ctx, it) }
        schedule(ctx, dao.allDebts())
        added
    }

    /** Wakes the app (without waking the phone) when the next copy is due. */
    fun schedule(ctx: Context, debts: List<Debt>) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val zone = ZoneId.systemDefault()
        val next = debts.filter { it.repeatDay > 0 }.minOfOrNull { nextMonthly(it.createdAt, it.repeatDay, zone) }
        if (next == null) am.cancel(alarm(ctx)) else am.setAndAllowWhileIdle(AlarmManager.RTC, next, alarm(ctx))
    }

    private fun alarm(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, RepeatReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class RepeatReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (runCatching { Repeats.run(ctx) }.getOrNull().orEmpty().isNotEmpty()) runCatching { Widgets.refresh(ctx) }
            } finally { pending.finish() }
        }
    }
}
