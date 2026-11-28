# Changelog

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
