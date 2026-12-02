---
description: Test-first workflow for Adebt logic (payment allocation, parsing, NFC, backup, app lock) with JUnit 4.
---

Implement $ARGUMENTS test-first:

1. Find where the logic belongs. Prefer a pure function in `data/Logic.kt`, `Format.kt`, `Nfc.kt`, `Backup.kt` or `AppLock.kt`.
2. Write or extend a JUnit 4 test in `app/src/test/java/de/adebt/<Subject>Test.kt`. Cover edge cases: zero, negative and very large cents, empty input, partial payments, manually settled debts, malformed NFC or backup data.
3. Run the test and confirm it fails for the right reason: `./gradlew testReleaseUnitTest --tests de.adebt.<Subject>Test`.
4. Write the smallest implementation that passes, then tidy it with the tests green.
5. Run all unit tests once: `./gradlew testReleaseUnitTest`.

Money stays `Long` cents. Do not add new test libraries. If Gradle cannot download dependencies here, push the branch and use the CI result.
