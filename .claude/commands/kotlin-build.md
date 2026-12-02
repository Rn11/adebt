---
description: Build Adebt and run the unit tests; on failure, fix with the kotlin-build-resolver agent.
---

1. Run `./gradlew testReleaseUnitTest assembleRelease`.
2. If Gradle cannot download dependencies in this environment, push the branch and read the result of the `Build` workflow instead.
3. On errors, use the `kotlin-build-resolver` agent to fix them with minimal changes, then re-run only what failed.
4. Report: build status, tests run and failed, files changed.
