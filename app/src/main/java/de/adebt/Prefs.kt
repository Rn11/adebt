package de.adebt

import android.content.Context

/** Small app settings (not part of the encrypted database or backups). */
object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("adebt_settings", Context.MODE_PRIVATE)
    fun lockEnabled(c: Context) = p(c).getBoolean("lock", false)
    fun setLockEnabled(c: Context, on: Boolean) = p(c).edit().putBoolean("lock", on).apply()
}
