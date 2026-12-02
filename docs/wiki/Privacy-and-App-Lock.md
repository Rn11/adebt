# Privacy and app lock

- **No internet.** The app has no `INTERNET` permission.
- **No Google.** No Play Services, Firebase, analytics, ads or tracking.
- **Encrypted data.** The database uses SQLCipher (AES-256). The key is protected by the Android Keystore.
- **No cloud backup.** Android backup and device transfer are disabled.

Permissions: NFC, notifications, boot completed (to restore reminders after a restart), biometrics (app lock).

## App lock (optional)

More → **App lock** unlocks with fingerprint or device PIN. While locked, the widget and notifications hide names and amounts, the app is hidden in recent apps, and screenshots are blocked. The lock state lives only in memory, so a killed app starts locked again. A screen lock must be set up on the phone first.

The lock is a privacy screen, not extra encryption. It does not protect against a rooted or forensically unlocked device.

## Other privacy settings

**Block screenshots** (on by default) and **Hide amounts** (totals appear after a tap).

Security reports: see [SECURITY.md](https://github.com/Rn11/adebt/blob/main/SECURITY.md).
