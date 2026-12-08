# Changelog

## 1.11.0
- Backdate entries: the new-debt sheet has a date chip ("Date: Today"). Tap it to pick an earlier day, for example when someone borrowed money three days ago. Future days cannot be chosen. The edit sheet has the same chip, so the date of an existing entry can be corrected.
- Backdated entries are sorted by that day everywhere (person page, timeline, archive, review chart), and partial payments go to the oldest open entry first as before. A monthly entry repeats on the chosen day of the month.

## 1.10.1
- Stronger app lock: unlocking is now bound to a key in the Android Keystore. The fingerprint or screen-lock check has to release that key before the app opens, so a manipulated unlock callback alone no longer opens the app (fixes the CodeQL finding "Insecure local authentication").
- On Android 11 and newer, fingerprint unlock accepts strong (Class 3) biometrics; the device PIN, pattern or password always works. If a new fingerprint is added, the key is created again automatically, so you are never locked out.

## 1.10.0
- Search: from six persons on, the home screen shows a search field for names.
- Share as image: on a person's page, "Share as image" creates a clear picture of all open items, the payments since then and the open total, and opens the Android share sheet (messenger, mail …). Next to the existing text reminder; nothing goes online.
- Monthly debts: the new-debt sheet has a switch "Repeat every month" (off by default). The entry is then booked again on the same day every month (on the last day in shorter months). The person's page lists running series with a "Stop" button; the switch is also in the edit sheet.
- Profile pictures: tap a person's picture (or "Profile picture" in the ⋮ menu) to choose one of 24 pictograms instead of the initial.
- Database version 3 with a migration (existing data is kept); backups include the new fields and older backups still load.

## 1.9.1
- Much smaller app: the encryption library (SQLCipher 4.17) now uses libtomcrypt instead of OpenSSL. The APK for arm64 phones shrinks from 7.2 MB to 3.5 MB, for older 32-bit phones from 5.4 MB to 2.4 MB, and the universal Adebt.apk from 23.1 MB to 9.1 MB. Installed size shrinks the same way.
- Faster start, especially on old phones: the database key is a random 256-bit key, so the slow password stretching (PBKDF2, 256,000 rounds) on every database connection is skipped. Existing data is re-encrypted once with the same key on the first start; encryption strength is unchanged.
- The database, the Keystore and the encryption library are no longer loaded on the main thread while the app starts.
- No emoji font is loaded at start (and the Google Play Services font provider is no longer asked for one); emoji come from the system.

## 1.9.0
- Automatic backup: under More → Backup, turn on "Automatic backup", choose a password and a folder once (for example on the SD card or a USB folder). Adebt then saves an encrypted backup there every week and keeps the last four. The files open with "Restore" like any other backup. Only a key derived from the password is stored, protected by the Android Keystore; if the folder can't be reached you get a notification.
- App shortcut: long-press the Adebt icon and tap "New debt" to go straight to a new entry.
- Overdue reminders: if a debt is still open after its due date, you are reminded again after 3 and after 7 days. Every reminder has a "Remind me tomorrow" button.

## 1.8.3
- Entries can be edited again: tap an entry (on a person, in the archive or in the timeline) and choose "Edit" to change the person, amount, reason or due date. The change can be undone right away.
- Moving the only entry of a person to someone else removes the now empty person.
- Fixed: in Arabic and Urdu the amount field dropped the Arabic decimal separator, so 12٫50 became 1250.
- Fixed: "1,000.50" was read as 1.00; both separators are now understood (the last one is the decimal point).
- Percentages ("76 %") use the digits and percent sign of the app language and never show 100 % while something is still open.
- Hardening: NFC tags with fractional or text amounts are ignored; names and reasons from tags lose control and text-direction characters; crafted backup files cannot crash the restore.
- New randomised tests (fuzzing) for amounts, NFC tags, backup files and the payment ledger.

## 1.8.2
- Fixed: unlocking the app with a fingerprint often failed ("touch the fingerprint sensor" / "not recognized"), especially with sensors under the display. The unlock prompt now opens only once the app window is fully shown.
- Leaving the app while the unlock prompt is open closes it; it opens again when you come back.

## 1.8.1
- Fixed: amounts typed with Arabic digits and the Arabic decimal separator (for example ١٢٫٥٠) were read as 100 times too much. Bengali, Hindi and Urdu digits are understood too.
- Arabic and Urdu: names, reasons and +/− amounts no longer appear in a jumbled order.
- Month headings follow each language's usual form (for example 2026年11月 in Chinese and Japanese).
- In China, Japan, Canada, Australia and similar countries the home currency is shown with its plain symbol (¥, $) instead of CN¥, CA$ …
- Small layout fixes: long names no longer touch the amount, the payment button no longer breaks into two lines (Indonesian), and the theme choice is no longer cut off ("System" instead of "Automatic").
- Smaller wording fixes in Chinese, Hindi and Urdu.

## 1.8.0
- 11 more languages, chosen by number of speakers worldwide: Chinese, Hindi, Spanish, Arabic, French, Bengali, Portuguese, Russian, Indonesian, Urdu and Japanese (plus English and German). The app follows the phone's language; under More → Settings → Language you can pick one from a list.
- Arabic and Urdu are shown right-to-left.

## 1.7.1
- Fixed: with the app lock enabled, the app crashed on start and could not be opened anymore. Your data was not affected.

## 1.7.0
- Runs on all devices again, including x86 (emulators, Chromebooks). Each release now has one small APK per processor type plus `Adebt.apk`, which works everywhere. Obtainium picks the matching one automatically. Most phones need `Adebt-arm64-v8a.apk` (about 7 MB).
- Many more currencies (about 50), most widely used first (US dollar, euro, yen, pound, yuan …). Every currency is shown with its symbol, for example ₽, ₹, ₩, zł or Kč, also in amounts.

## 1.6.0
- Smaller app: the APK is about half its previous size (download and storage on the phone). It now only contains code for ARM phones (64-bit and 32-bit), which covers practically all Android phones. x86 devices (emulators, some Chromebooks) are no longer supported.
- No functional changes; your data stays as it is.

## 1.5.1
- Entries can now be deleted everywhere, including checked-off ones: swipe an entry to the left, or tap it and choose "Delete entry". Works in the person view, the archive and the timeline. Deleted entries no longer count anywhere, and undo is offered.
- Messages at the bottom of the screen appear right away, disappear sooner (about 2.5 s, or 4 s when they offer undo) and can be swiped away.

## 1.5.0
- New: entries booked with an NFC tag are marked with a small NFC icon (person list, timeline and archive). Existing entries count as entered by hand. Backups keep the mark; older backups can still be restored.
- New: screenshot block, on by default. It prevents screenshots and hides the app preview in recent apps. It can be turned off under More → Security (while the app lock is on it always stays active).

## 1.4.1
Security review release. No new features; your data and existing backups stay compatible.
- App lock: fixed a way around the lock. If Android closed Adebt in the background and it was reopened from the recent-apps list, it came back unlocked. It now always comes back locked.
- App lock: reminders no longer show names or amounts while the lock or "hide amounts" is on, and an NFC tag scanned while the app is locked is only booked after unlocking.
- NFC: reopening Adebt from the recent-apps list after a scan could book the same tag a second time. Fixed. Bookings that arrive from outside the app are also rate-limited.
- Backups: stronger password protection for new backup files (600,000 PBKDF2 rounds, header is authenticated). Older backup files can still be restored.
- Backups: stricter checks when restoring (duplicate or invalid entries, absurd dates, oversized files), and reminders are only changed once the restore really succeeded.
- Added automated tests for payment allocation, amount parsing, NFC data, backups and the app lock.

## 1.4.0
- New setting: language. German or English regardless of the phone language (default: follow the phone).
- New setting: time of day for due-date reminders (default 9:00). Existing reminders are rescheduled.
- New setting (optional, off by default): hide amounts. The home screen and widget show totals only after a tap; they are hidden again when you leave the app.

## 1.3.0
- New: settings under More. Choose the theme (automatic, light or dark); the choice is kept.
- New: choose the currency for the whole app. By default it follows the phone's region. Amounts are not converted, only shown with the new currency.

## 1.2.0
- New: quick add. Each person's usual amounts (with reason) appear as one-tap buttons on their page and in the "New debt" sheet.
- New: friendly reminders. "Remind" on a person's page opens the share sheet with a ready-made text listing what is still open (German or English). Adebt still has no internet permission.
- New (optional, off by default): app lock with fingerprint or device PIN under More → Security. While it is on, the app is hidden in recent apps and the widget hides amounts.
- New (optional): home screen widget with the total open amount and a plus button for a new debt.
- Polish: haptic feedback when checking off items and on quick add, press animation on person cards, a small celebration when everything is paid back, rounded snackbars and a proper empty state in a person's history.

## 1.1.1
- Adebt is now free software under the GNU GPL v3.0.
- Added store texts and icon for F-Droid (fastlane metadata) and Obtainium instructions in the README.
- No changes to the app itself.

## 1.1.0
- Security: the app is now signed with a new, private key. The previous signing key was public in this repository and has been retired.
- **Important:** Android cannot update across a key change. Create a backup in the old app (More → Save backup), uninstall it, install this version, then restore the backup.

## 1.0.3
- Security: NFC bookings are only accepted from real NFC scans; other apps can no longer inject debts through the app's NFC entry point.
- Security: data read from NFC tags is length- and range-checked.
- Fixed: amounts like "1.000" are now read as one thousand euros instead of 1 euro; unrealistically large amounts are rejected.
- Fixed: due-date reminders are restored after an app update and whenever the app starts (e.g. after a force stop).
- Fixed: renaming a person to a name that already exists is refused instead of creating two people with the same name.
- Fixed: damaged or inconsistent backup files are rejected before anything is overwritten.

## 1.0.2
- Fixed: holding an NFC tag against the phone booked the debt several times per second. A tag now books once per tap, with a 10-second cooldown per tag.
- Fixed: a freshly written NFC tag no longer books a debt immediately.
- Fixed: the "Write NFC tag" dialog now notices when NFC is switched on.

## 1.0.1
- New: "Write NFC tag" entry at the top of the More screen, including person selection.
- New: visible "Write NFC tag" button on every person's page.

## 1.0.0
- First release: quick debt entry (person + amount, optional reason and due date with reminder)
- Overview ring and per-person progress bars with animations, light and dark mode
- Partial payments applied FIFO, manual check-off, archive, review (30 days to all time) and timeline
- NFC tags that book a debt on scan, even when the app is closed, with undo
- German and English, following the phone's language
- Encrypted database, no internet permission, password-encrypted backup file
