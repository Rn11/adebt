package de.adebt

/**
 * State of the optional app lock. It is kept in process memory on purpose: when Android kills
 * the process in the background and later restores the activity, nothing here survives and the
 * app comes back locked.
 */
object AppLock {
    /** Time the app may stay in the background before it locks again. */
    const val GRACE_MS = 30_000L

    /** True once the user authenticated in this process. */
    @Volatile var unlocked = false

    /** elapsedRealtime of the last time the app left the foreground, 0 = not yet. */
    @Volatile var stoppedAt = 0L

    fun expired(now: Long) = stoppedAt > 0 && now - stoppedAt > GRACE_MS

    /** Whether a newly created activity has to show the lock screen (lock is enabled). */
    fun lockOnCreate(freshStart: Boolean, now: Long) = freshStart || !unlocked || expired(now)
}

/** The window is secured when the screenshot block is on, and always while the app lock is on. */
fun secureWindow(lockEnabled: Boolean, screenshotBlock: Boolean) = lockEnabled || screenshotBlock
