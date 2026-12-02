# Adebt – a tiny debt tracker for Android

[![Latest release](https://img.shields.io/github/v/release/Rn11/adebt)](../../releases/latest) [![Build](https://github.com/Rn11/adebt/actions/workflows/build.yml/badge.svg)](https://github.com/Rn11/adebt/actions/workflows/build.yml) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)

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
- **Language:** 13 languages (English, Chinese, Hindi, Spanish, Arabic, French, Bengali, Portuguese, Russian, Indonesian, Urdu, German, Japanese). Follows your phone's language, or pick one in the settings
- **Private by design:** no internet permission, no Google libraries, encrypted database (SQLCipher), no cloud backup; optional password-encrypted backup file, also as an automatic weekly backup into a folder you choose

## Installation

Open the [latest release](../../releases/latest) on your phone, download an APK and open it. `Adebt-arm64-v8a.apk` is the small one for almost all current phones; `Adebt.apk` works on every device (ARM and x86, larger download). There are also `Adebt-armeabi-v7a.apk` (older 32-bit phones), `Adebt-x86_64.apk` and `Adebt-x86.apk` (emulators, Chromebooks). On first install, Android asks you to allow installs from this source – allow it once.

Updates: simply install the new APK over the old one; your data is kept.

### Automatic updates with Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) installs and updates apps straight from their GitHub releases, without an app store.

1. Install Obtainium (for example from F-Droid or its GitHub releases).
2. In Obtainium, tap **Add app** and paste `https://github.com/Rn11/adebt`.
3. Tap **Add**, then **Install**. Obtainium checks for new Adebt releases and offers each update.

### F-Droid

Adebt is being submitted to [F-Droid](https://f-droid.org). Store texts and the icon live in `fastlane/metadata/android/`. Note that F-Droid signs apps with its own key, so you cannot switch between the F-Droid build and the GitHub/Obtainium build without reinstalling (use a backup to move your data).

## Tech

Kotlin, Jetpack Compose, Room + SQLCipher, minSdk 26. APKs are built by GitHub Actions (`.github/workflows/build.yml`).

Signing: release builds are signed in CI with a private key stored in the `ADEBT_KEYSTORE` (base64 PKCS12, alias `adebt`) and `ADEBT_KEYSTORE_PASSWORD` repository secrets. Without them the APK is debug-signed and no release is published.

## Contributing

Bug reports, ideas and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md); for the architecture and rules (also for AI coding agents) see [AGENTS.md](AGENTS.md). Security issues: [SECURITY.md](SECURITY.md).

## License

Adebt is free software, released under the [GNU General Public License v3.0](LICENSE).
