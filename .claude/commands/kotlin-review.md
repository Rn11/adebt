---
description: Review the current Kotlin changes with the kotlin-reviewer agent (Adebt hard rules, correctness, coroutines, Compose, security).
---

Use the `kotlin-reviewer` agent to review the current changes ($ARGUMENTS if given, otherwise the working tree diff, or the branch diff against `origin/main`).

Report the findings grouped by severity with file and line, and end with the verdict. Do not edit code unless asked.
