# Adebt – a tiny debt tracker for Android

You know the situation: a friend borrows a few euros for lunch, you cover the concert tickets, someone still owes you for last week's groceries. A few weeks later, nobody quite remembers how much it was.

**Adebt** keeps track of it for you. It's a small, minimal, lightweight helper app that shows at a glance who owes you what – organized by person, with optional NFC tags for one-tap booking.

## Features

- **Quick entry:** person + amount, optionally a reason and a due date (with reminder)
- **Per-person overview:** a total ring on the home screen and a progress bar for every person
- **Quick add:** each person's usual amounts (with reason) appear as one-tap buttons
- **Friendly reminders:** share a ready-made reminder text ("Hey Kai, you still owe me …") via WhatsApp, SMS or any other app – Adebt itself stays offline
- **Partial payments:** automatically applied to the oldest open items first (FIFO); single items can be checked off manually
- **Archive, review and timeline:** settled debts, cumulative totals (30 days up to all time) and a chronological history
- **NFC:** write a tag in the app (person + amount + reason). Scanning it books the debt instantly – even when the app is closed – with an "Undo" option
- **Optional extras (off by default):** app lock with fingerprint or device PIN, and a home screen widget with the total and a plus button
- **Language:** follows your phone's language (German, otherwise English)
- **Private by design:** no internet permission, no Google libraries, encrypted database (SQLCipher), no cloud backup; optional password-encrypted backup file

## Installation

Open the [latest release](../../releases/latest) on your phone, download `Adebt.apk` and open it. On first install, Android asks you to allow installs from this source – allow it once.

Updates: simply install the new APK over the old one; your data is kept. With [Obtainium](https://github.com/ImranR98/Obtainium) you can get updates automatically from this repository.

## Tech

Kotlin, Jetpack Compose, Room + SQLCipher, minSdk 26. APKs are built by GitHub Actions (`.github/workflows/build.yml`).

Signing: release builds are signed in CI with a private key stored in the `ADEBT_KEYSTORE` (base64 PKCS12, alias `adebt`) and `ADEBT_KEYSTORE_PASSWORD` repository secrets. Without them the APK is debug-signed and no release is published.
