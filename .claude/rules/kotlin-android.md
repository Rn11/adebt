---
paths:
  - "**/*.kt"
  - "**/*.kts"
  - "**/AndroidManifest.xml"
  - "gradle/**"
---
# Kotlin and Android conventions

Adapted from ECC `rules/kotlin`. The hard rules in `AGENTS.md` always win.

## Style
- Official Kotlin style. Prefer `val`, `data class` and read-only `List`/`Map` in public APIs.
- Avoid `!!`; use `?.`, `?:`, `requireNotNull` or an early return.
- Exhaustive `when` over sealed types and enums, no `else` branch that hides new cases.
- Top-level functions instead of utility objects. String templates instead of concatenation.
- Keep the existing file layout (see `AGENTS.md`). Do not introduce modules, DI frameworks or UseCase layers.

## Money and logic
- Amounts are `Long` cents. No `Double`/`Float`/`BigDecimal` for money.
- Business rules go into pure functions in `data/Logic.kt` (or `Format.kt` for parsing/formatting) so they can be unit tested without Android.

## Coroutines and state
- Use `viewModelScope` or lifecycle-aware scopes, never `GlobalScope`.
- Database work runs off the main thread (`Dispatchers.IO` or Room suspend/Flow APIs).
- Do not swallow `CancellationException`; rethrow it when catching `Exception`.
- Update `StateFlow` with copies (`_state.update { it.copy(...) }`), never mutate collections inside it.

## Compose
- Give `LazyColumn` items a stable `key`.
- Side effects only in `LaunchedEffect`/`DisposableEffect` or the ViewModel.
- Every visible text comes from `Strings` (`Strings.kt`) in all languages, never a literal. Check right-to-left (ar, ur).

## Security
- Never log names, amounts or reasons.
- Validate everything that comes from outside the app: NFC tag payloads, backup files, intents. Keep length and range checks.
- No exported components without a reason; keep the NFC entry point restricted to real NFC intents.
- No `INTERNET` permission, no WebView, no network code, no Google libraries.

## Database and backups
- Any change to a Room entity needs a `@Database` version bump and a real `Migration` in `data/Db.kt`. Never use destructive migration.
- New fields also go into the backup format (`Backup.kt`) with a default, so older backup files stay importable.

## Gradle, dependencies and manifest
- Pin exact dependency versions; no `+` or dynamic versions, no new Maven repositories.
- New libraries must be open source, GPL-3.0 compatible, free of Google services and buildable by F-Droid. Prefer no new library at all.
- New permissions in `AndroidManifest.xml` need a reason; `INTERNET` and `allowBackup="true"` are never allowed.

## Tests
- JUnit 4 under `app/src/test/java/de/adebt/`, named `<Subject>Test.kt`. No Kotest, MockK or other new test libraries without asking.
- Robolectric is for screenshot tests only (`-Padebt.screenshots=true`).
- Run `./gradlew testReleaseUnitTest`. If the sandbox cannot download Gradle dependencies, push the branch and read the CI result.
- Add or extend tests when changing payment allocation, amount parsing, NFC validation, backup crypto/validation or app lock state.
