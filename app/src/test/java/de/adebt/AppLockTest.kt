package de.adebt

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AppLockTest {
    @Before fun reset() { AppLock.unlocked = false; AppLock.stoppedAt = 0 }

    @Test fun freshStartIsLocked() {
        AppLock.unlocked = true
        assertTrue(AppLock.lockOnCreate(freshStart = true, now = 1_000))
    }

    @Test fun restoredAfterProcessDeathIsLocked() {
        // A new process starts with unlocked = false even though the activity state is restored.
        assertTrue(AppLock.lockOnCreate(freshStart = false, now = 1_000))
    }

    @Test fun rotationKeepsTheAppUnlocked() {
        AppLock.unlocked = true
        AppLock.stoppedAt = 1_000
        assertFalse(AppLock.lockOnCreate(freshStart = false, now = 1_050))
    }

    @Test fun locksAfterTheGracePeriodInTheBackground() {
        AppLock.unlocked = true
        AppLock.stoppedAt = 1_000
        assertFalse(AppLock.expired(1_000 + AppLock.GRACE_MS))
        assertTrue(AppLock.expired(1_001 + AppLock.GRACE_MS))
        assertTrue(AppLock.lockOnCreate(freshStart = false, now = 1_001 + AppLock.GRACE_MS))
    }

    @Test fun windowIsSecureWithScreenshotBlockOrAppLock() {
        assertTrue(secureWindow(lockEnabled = false, screenshotBlock = true))
        assertTrue(secureWindow(lockEnabled = true, screenshotBlock = false))
        assertFalse(secureWindow(lockEnabled = false, screenshotBlock = false))
    }
}
