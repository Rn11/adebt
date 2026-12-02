# Claude Code setup

Project configuration for [Claude Code](https://claude.com/claude-code), adapted from
[Everything Claude Code (ECC)](https://github.com/affaan-m/everything-claude-code) v2.2.3 (MIT).

Only the Kotlin/Android parts of ECC were taken, and they were rewritten for Adebt:
no clean-architecture layers, no network, no Google libraries, JUnit 4 instead of Kotest/MockK,
and builds verified in CI because sandboxed agents often cannot reach `dl.google.com`.
ECC's hooks, MCP configs, install scripts and web/backend content were left out on purpose.

`AGENTS.md` stays the single source of truth for project rules. Everything here points back to it.

| Path | What it does |
|------|--------------|
| `rules/kotlin-android.md` | Kotlin, Compose and test conventions, loaded only when Kotlin files are touched |
| `agents/kotlin-reviewer.md` | Read-only reviewer for Kotlin/Compose changes, including the Adebt hard rules |
| `agents/kotlin-build-resolver.md` | Fixes compile and Gradle errors with minimal changes |
| `commands/kotlin-review.md` | `/kotlin-review`: review the current diff with the reviewer agent |
| `commands/kotlin-test.md` | `/kotlin-test`: test-first workflow for logic in `data/Logic.kt`, `Format.kt`, `Nfc.kt`, `Backup.kt` |
| `commands/kotlin-build.md` | `/kotlin-build`: build, run unit tests, fix errors (locally or via CI) |
| `settings.json` | Allows the usual Gradle and git read commands, blocks reading signing keys, turns off the `ecc` plugins for this repo |

## ECC plugins

This repo does not use the ECC plugin. Everything it needs from ECC lives in this folder, so it works the same
on every machine and in the cloud. `settings.json` sets `ecc@ecc` and `ecc@ecc-kore` to `false` in `enabledPlugins`,
so a plugin that is enabled globally (user scope) on a developer machine does not load its skills, agents or hooks here.
Project settings override user settings, and nothing in this folder affects other repositories.
Personal overrides go into `.claude/settings.local.json`, which is git-ignored.
