# AGENTS.md

Guide for AI coding agents and new contributors. Read this before changing code.

## What Adebt is

A single-user Android app for tracking money that other people owe you. No accounts, no server, no sync. The debtors never use the app.

## Hard rules

- **No network.** The app has no `INTERNET` permission. Do not add it, and do not add libraries that need it.
- **No Google libraries or services** (Play Services, Firebase, ML Kit, Google Analytics …). AndroidX and Jetpack Compose are fine. The app must stay buildable for F-Droid.
- **No tracking, no ads, no cloud backup.** `allowBackup` stays `false`.
- **Data stays encrypted.** The Room database is opened through SQLCipher with a key held in the Android Keystore (`data/Db.kt`).
- **All app languages.** Every user-visible text goes into the `Strings` interface (`Strings.kt`) and must be translated in every language object (`De`, `En` in `Strings.kt`, the others in `Strings<Lang>.kt`). The compiler enforces completeness. The list of languages (sorted by speakers worldwide) is `Languages` in `Strings.kt`; a new language also needs an entry in `stringsFor()`, in `localeFilters` (`app/build.gradle.kts`) and a `values-<lang>/strings.xml`. No hard-coded UI strings.
- **English in the repo.** Code, comments, commit messages, PRs, README and changelogs are written in English.
- **Amounts are `Long` cents.** Never use floating point for money.

## Layout

```
app/src/main/java/de/adebt/
  MainActivity.kt     entry point, NFC intents, lock handling
  MainViewModel.kt    UI state and all write operations
  data/Db.kt          Room entities (Person, Debt, Payment), DAO, SQLCipher setup
  data/Logic.kt       pure functions: FIFO payment allocation, totals, timeline, quick-add templates
  Nfc.kt              read/write NFC tags, scan cooldown and undo
  Reminders.kt        due-date notifications (AlarmManager; follow-ups after 3/7 days, "remind me tomorrow"), boot receiver
  Backup.kt           password-encrypted backup file (export/import with validation)
  AutoBackup.kt       optional weekly backup into a SAF folder (derived key wrapped by the Keystore)
  Repeats.kt          monthly repeating debts: catch-up booking (DAO transaction) and the alarm for the next one
  ShareImage.kt       renders a person's overview as PNG (platform Canvas) and shares it via FileProvider
  AppLock.kt          app lock state (process memory only, so a killed app comes back locked)
  Widget.kt           home screen widget (TotalWidget)
  Prefs.kt            small settings ("adebt_settings" SharedPreferences)
  Strings.kt          Strings interface, language list, German and English texts
  Strings<Lang>.kt    UI texts for the other languages (zh, hi, es, ar, fr, bn, pt, ru, id, ur, ja)
  Format.kt           money and date formatting/parsing
  ui/                 Jetpack Compose screens (Home, PersonScreen, Timeline, More, Sheets, Lock) and theme
fastlane/metadata/    F-Droid store texts, icon and per-version changelogs
```

Data model: a `Person` has many `Debt`s and `Payment`s. Payments are not linked to single debts; `computeStates()` in `data/Logic.kt` applies them to the oldest open debts first (FIFO). A debt can also be settled manually (`manualSettledAt`). Keep business logic in `Logic.kt` as pure functions.

## Build

- Stack: Kotlin, Jetpack Compose (Material 3), Room + KSP, SQLCipher, minSdk 26, targetSdk 35, JDK 17.
- Local build: `./gradlew assembleRelease` (debug-signed if no signing secrets are set).
- CI: `.github/workflows/build.yml` builds an APK on every push and PR (changes to `*.md` only are skipped). The APK is uploaded as the `Adebt-APK` artifact.
- Sandboxed agents often cannot reach `dl.google.com`. In that case push a branch and use the CI result instead of building locally.
- Unit tests live under `app/src/test` (payment allocation, amount parsing, NFC payload validation, backup crypto and validation, app lock state). CI runs them before building the APK (`./gradlew testReleaseUnitTest`). Add tests when you change that logic.
- Screenshots of the main screens in every language: run the "Screenshots" workflow (Actions tab, or `./gradlew testDebugUnitTest --tests de.adebt.ScreenshotTest -Padebt.screenshots=true`). It renders with Robolectric and sample data (`app/src/screenshotTest/.../ScreenshotTest.kt`) and uploads the PNGs as the `Adebt-screenshots` artifact. Check new texts there for truncation and right-to-left order.

## Releasing

Pushing to `main` publishes a GitHub release automatically when `versionName` is new. For a user-visible change:

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add a `## <versionName>` section at the top of `CHANGELOG.md` (it becomes the release notes).
3. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and the `de-DE` counterpart.

Documentation-only changes need no release.

## Careful areas

- **Database schema:** `@Database(version = 3)` with migrations 1→2 and 2→3 in `data/Db.kt`. Any schema change needs a version bump and a real `Migration`. Never use destructive migration; user data cannot be recovered.
- **Signing:** release signing uses the `ADEBT_KEYSTORE` and `ADEBT_KEYSTORE_PASSWORD` secrets. Never commit keys. Changing the key forces every user to reinstall.
- **NFC entry point:** only accept bookings from real NFC intents and validate tag data (length and range checks in `Nfc.kt`).
- **Backups:** validate the whole file before overwriting anything. Keep old file formats readable (`ADEBT1`).
- **App lock:** never store the unlocked state in `savedInstanceState` or preferences. With the lock on, nothing outside the app (widget, notifications, recent apps) may show names or amounts.

## Claude Code tooling

`.claude/` holds a small setup adapted from Everything Claude Code: Kotlin rules, a `kotlin-reviewer` and a `kotlin-build-resolver` agent, and the commands `/kotlin-review`, `/kotlin-test` and `/kotlin-build`. See `.claude/README.md`. This file stays the source of truth.
