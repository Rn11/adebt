package de.adebt

import android.app.Application

/** Loads the chosen currency before any screen, widget or reminder formats an amount. */
class AdebtApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Money.load(this)
    }
}
