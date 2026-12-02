package de.adebt

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.widget.RemoteViews
import de.adebt.data.AppDb
import de.adebt.data.PersonState
import de.adebt.data.computeStates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Optional home screen widget: total open amount plus a quick "new debt" button. */
class TotalWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, mgr: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { Widgets.refresh(c) } catch (_: Exception) { } finally { pending.finish() }
        }
    }
}

object Widgets {
    const val ACTION_ADD = "de.adebt.action.ADD_DEBT"

    suspend fun refresh(c: Context) {
        if (ids(c).isEmpty()) return
        val dao = AppDb.get(c).dao()
        push(c, computeStates(dao.allPersons(), dao.allDebts(), dao.allPayments()))
    }

    private fun ids(c: Context) =
        AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, TotalWidget::class.java))

    fun push(c: Context, states: List<PersonState>) {
        val ids = ids(c)
        if (ids.isEmpty()) return
        val open = states.filter { it.open > 0 }
        // With the app lock or "hide amounts" on, the home screen must not reveal amounts.
        val hidden = Prefs.lockEnabled(c) || Prefs.hideAmounts(c)
        val v = RemoteViews(c.packageName, R.layout.widget_total)
        v.setTextViewText(R.id.w_label, L.openTotal)
        v.setTextViewText(R.id.w_amount, if (hidden) "••••" else open.sumOf { it.open }.money())
        v.setTextViewText(R.id.w_sub, if (hidden) "" else L.atPersons(open.size))
        v.setContentDescription(R.id.w_add, L.newDebt)
        val openApp = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val add = Intent(c, MainActivity::class.java).setAction(ACTION_ADD).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 1, openApp, flags))
        v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(c, 2, add, flags))
        AppWidgetManager.getInstance(c).updateAppWidget(ids, v)
    }
}

/** "New debt" in the menu that opens when the app icon is long-pressed. */
object Shortcuts {
    fun update(c: Context) {
        runCatching {
            val add = Intent(c, MainActivity::class.java).setAction(Widgets.ACTION_ADD)
            val s = ShortcutInfo.Builder(c, "add")
                .setShortLabel(L.newDebt)
                .setLongLabel(L.newDebt)
                .setIcon(Icon.createWithResource(c, R.drawable.ic_shortcut_add))
                .setIntent(add)
                .build()
            // Dynamic (not static XML) so the label follows the language chosen in the app.
            c.getSystemService(ShortcutManager::class.java)?.dynamicShortcuts = listOf(s)
        }
    }
}
