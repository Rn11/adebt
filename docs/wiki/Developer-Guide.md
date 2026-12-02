# Developer guide

Read [AGENTS.md](https://github.com/Rn11/adebt/blob/main/AGENTS.md) first; it is the source of truth. This page is a summary.

## Hard rules

No `INTERNET` permission, no Google libraries, no tracking, `allowBackup=false`, encrypted database, every UI text in all languages, English in code and docs, amounts as `Long` cents.

## Stack

Kotlin, Jetpack Compose (Material 3), Room + KSP, SQLCipher, minSdk 26, targetSdk 35, JDK 17.

## Architecture

| Path (`app/src/main/java/de/adebt/`) | Purpose |
|---|---|
| `MainActivity.kt`, `MainViewModel.kt` | Entry point, NFC intents, lock handling; UI state and all writes |
| `data/Db.kt` | Room entities `Person`, `Debt`, `Payment`, DAO, SQLCipher setup |
| `data/Logic.kt` | Pure functions: FIFO allocation, totals, timeline, quick-add |
| `Nfc.kt` | Read/write tags, cooldown, undo |
| `Reminders.kt`, `Repeats.kt` | Due-date and follow-up alarms; monthly repeating debts |
| `Backup.kt`, `AutoBackup.kt` | Encrypted backup file; weekly backup into a SAF folder |
| `ShareImage.kt`, `Widget.kt`, `AppLock.kt`, `Prefs.kt`, `Format.kt` | Share PNG, widget, lock state, settings, money/date formatting |
| `Strings.kt`, `Strings<Lang>.kt` | Texts for every language |
| `ui/` | Compose screens and theme |

Payments are not linked to single debts; `computeStates()` applies them to the oldest open debts. Keep business logic in `Logic.kt` as pure functions.

## Build and test

```
./gradlew testReleaseUnitTest
./gradlew assembleRelease     # debug-signed without signing secrets
```

CI (`.github/workflows/build.yml`) runs tests and builds the per-ABI APKs on every push and PR. In sandboxes that cannot reach `dl.google.com`, push a branch and use the CI result. Tests are in `app/src/test`: allocation, amount parsing, NFC validation, backup crypto, app lock, fuzzing. Add tests when changing that logic.

## Screenshots

Run the **Screenshots** workflow (Actions tab) or `./gradlew testDebugUnitTest --tests de.adebt.ScreenshotTest -Padebt.screenshots=true`. It renders every language with Robolectric; check new texts for truncation and right-to-left order.

## Adding a language

Add the texts to a new `Strings<Lang>.kt`, an entry in `Languages` and `stringsFor()` (`Strings.kt`), `localeFilters` in `app/build.gradle.kts`, and `values-<lang>/strings.xml`.

## Careful areas

- **Database:** any schema change needs a version bump and a real `Migration`. Never destructive. Current version: 3.
- **Backups:** validate the whole file before overwriting; keep old formats (`ADEBT1`) readable.
- **NFC:** accept only real NFC intents and validate tag data.
- **App lock:** never persist the unlocked state.
- **Signing:** secrets `ADEBT_KEYSTORE` and `ADEBT_KEYSTORE_PASSWORD`; never commit keys.

## Releasing

Pushing to `main` publishes a release when `versionName` is new:

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add a `## <versionName>` section at the top of `CHANGELOG.md` (becomes the release notes).
3. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` and the `de-DE` counterpart.

Docs-only changes need no release. Prefer bundling several changes into one release.

## Contributing

See [CONTRIBUTING.md](https://github.com/Rn11/adebt/blob/main/CONTRIBUTING.md). Keep Adebt light and simple.
