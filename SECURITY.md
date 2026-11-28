# Security policy

Adebt stores personal financial notes, so security reports are welcome.

## Supported versions

Only the latest release receives fixes.

## Reporting a vulnerability

Please report privately via GitHub: **Security** tab → **Report a vulnerability**. Do not open a public issue with details. If private reporting is not available, open an issue that only asks for a contact.

Expect a first answer within about a week.

## Scope

In scope: the database encryption, the backup file format, the NFC entry point, the app lock, and anything that could leak data off the device. The app has no internet permission by design, so there is no server to attack.

## Threat model

What Adebt protects against:

- **Other apps and backups reading the data.** The database is encrypted with SQLCipher; the key is wrapped by a non-exportable Android Keystore key. Cloud backup and device transfer are disabled.
- **Data leaving the device.** No `INTERNET` permission. The only exports are the password-encrypted backup file (AES-256-GCM, PBKDF2-HMAC-SHA256 with 600,000 rounds) and the reminder text you share yourself.
- **Someone holding your unlocked phone** (optional app lock). The lock state is kept in memory only, the app is hidden in recent apps, and the widget and reminders hide names and amounts. NFC scans are booked only after unlocking.
- **Hostile input.** NFC tags and backup files are treated as untrusted and fully validated before anything is written.

Known limits:

- The backup file is only as strong as its password.
- The app lock is a privacy screen, not extra encryption: it does not protect against a rooted or forensically unlocked device.
- Android cannot prove that an NFC launch intent comes from the system. Adebt requires the tag object and id that the system attaches, rate-limits such bookings and shows every booking with an undo action, but another app installed on the same phone, running in the foreground, could still forge a booking. It cannot read any data this way.
