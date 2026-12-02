package de.adebt

import android.app.Application

/** Loads the chosen currency and language before any screen, widget or reminder formats an amount. */
class AdebtApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Money.load(this)
        AppSettings.load(this)
        Shortcuts.update(this)
    }
}
