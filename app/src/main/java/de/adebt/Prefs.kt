package de.adebt

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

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

    /** A code from [Languages], or null = follow the phone. */
    fun language(c: Context): String? = p(c).getString("language", null)?.takeIf { code -> Languages.any { it.first == code } }
    fun setLanguage(c: Context, code: String?) = p(c).edit().putString("language", code).apply()

    /** Time of day for due-date reminders, in minutes after midnight (default 9:00). */
    fun reminderMinutes(c: Context) = p(c).getInt("reminder_minutes", 9 * 60).coerceIn(0, 24 * 60 - 1)
    fun setReminderMinutes(c: Context, m: Int) = p(c).edit().putInt("reminder_minutes", m).apply()

    /** Block screenshots and the recent-apps preview (FLAG_SECURE). On by default. */
    fun screenshotBlock(c: Context) = p(c).getBoolean("screenshot_block", true)
    fun setScreenshotBlock(c: Context, on: Boolean) = p(c).edit().putBoolean("screenshot_block", on).apply()

    fun hideAmounts(c: Context) = p(c).getBoolean("hide_amounts", false)
    fun setHideAmounts(c: Context, on: Boolean) = p(c).edit().putBoolean("hide_amounts", on).apply()
}

/** Settings the UI reacts to immediately. Compose state; loaded once in [AdebtApplication]. */
object AppSettings {
    var language by mutableStateOf<String?>(null)
        private set
    var hideAmounts by mutableStateOf(false)
        private set
    /** Amounts shown after a tap while [hideAmounts] is on; reset when the app goes to the background. */
    var revealed by mutableStateOf(false)

    val amountsHidden get() = hideAmounts && !revealed

    fun load(c: Context) { language = Prefs.language(c); hideAmounts = Prefs.hideAmounts(c) }
    fun setLanguage(c: Context, code: String?) { Prefs.setLanguage(c, code); language = code }
    fun setHideAmounts(c: Context, on: Boolean) { Prefs.setHideAmounts(c, on); hideAmounts = on; revealed = false }
}

/** Language for texts and dates: the chosen one, else the phone's. */
fun appLocale(): Locale {
    val sys = Locale.getDefault()
    val lang = AppSettings.language ?: return sys
    return if (sys.language == lang) sys else Locale(lang, sys.country)
}
