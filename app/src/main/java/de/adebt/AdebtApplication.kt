package de.adebt

import android.app.Application
import kotlin.concurrent.thread

/** Loads the chosen currency and language before any screen, widget or reminder formats an amount. */
class AdebtApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Money.load(this)
        AppSettings.load(this)
        // A system call that nothing waits for: keep it off the main thread during start.
        thread(name = "adebt-shortcuts") { Shortcuts.update(this) }
    }
}
