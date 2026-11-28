package de.adebt

import android.content.Context

/** Small app settings (not part of the encrypted database or backups). */
object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("adebt_settings", Context.MODE_PRIVATE)
    fun lockEnabled(c: Context) = p(c).getBoolean("lock", false)
    fun setLockEnabled(c: Context, on: Boolean) = p(c).edit().putBoolean("lock", on).apply()

    /** ISO currency code, or null = follow the phone's region. */
    fun currency(c: Context): String? = p(c).getString("currency", null)
    fun setCurrency(c: Context, code: String?) = p(c).edit().putString("currency", code).apply()

    /** 0 = follow the system, 1 = light, 2 = dark. */
    fun theme(c: Context) = p(c).getInt("theme", THEME_AUTO).coerceIn(0, 2)
    fun setTheme(c: Context, t: Int) = p(c).edit().putInt("theme", t).apply()
    const val THEME_AUTO = 0; const val THEME_LIGHT = 1; const val THEME_DARK = 2
}
