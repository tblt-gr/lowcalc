---
id: QLT-001
title: Quality checks and git hooks
sprint: 1
release: v0.1.0
order: 3
area: quality
status: todo
depends_on: [ARC-001]
---

## Problem and scope

Written rules are not enforced. This ticket adds POSIX `sh` checks, their tests, Spotless and git hooks.

Files: `scripts/check.sh`, `scripts/checks/{commit-message,design-values,file-sizes,module-boundaries}.sh`, `scripts/file-size-allowlist.txt`, `scripts/tests/checks-test.sh`, `.githooks/{commit-msg,pre-commit,pre-push}`, the root `build.gradle.kts`, `AGENTS.md`, `CONTRIBUTING.md`.

detekt is left out: its stable version predates Kotlin 2.5. ktlint with the Compose rules, Kotlin warnings as errors and Android Lint cover static analysis.

## Dependencies

ARC-001.

## Acceptance criteria

- [ ] `checks-test.sh` was written first and failed; it now prints `all checks tests passed`.
- [ ] `sh scripts/check.sh` runs every `scripts/checks/*.sh` and every `scripts/tests/*.sh`, including `issues-test.sh`, then `./gradlew spotlessCheck check`, and exits 0 on the repository. `commit-message.sh` is the one check it does not run directly, as it needs a message: the `commit-msg` hook runs it and `checks-test.sh` tests it.
- [ ] Each check takes a root directory as argument, exits 0 or 1 and prints `file:line: reason`. `commit-message.sh` reads the message on standard input.
- [ ] `commit-message` accepts `feat(day): add recap card` and `fix!: drop column`; it refuses `Add stuff`, a capitalised subject or a final period (`feat: Add.`), a first line over 72 characters and any `Co-Authored-By:` line.
- [ ] `design-values` accepts `LowCalcTheme.spacing.md`, values in the `theme/` folder of `core/designsystem`, `*Previews.kt` files and `src/test/`; it refuses `Color(0xFF93C4A5)`, `Color.Red`, `12.dp`, `14.sp`, `Text("Journée")` and `contentDescription = "Retour"`.
- [ ] `file-sizes` accepts 250 lines with `@Composable` and 300 without; it refuses 251 and 301, and a stale or exceeded exception. The exception list starts empty and may only shrink.
- [ ] `module-boundaries` accepts a feature depending on `core:domain` and `core:designsystem`; it refuses a feature depending on `core:data` or another feature, `core:domain` depending on any module, and `import android` in `core/domain`.
- [ ] Spotless applies ktlint 1.8.0 with `io.nlopez.compose.rules:ktlint:0.7.0` to Kotlin and `*.gradle.kts` files.
- [ ] `git config core.hooksPath .githooks` enables the hooks and is documented. `commit-msg` runs `commit-message.sh`; `pre-commit` runs the other three checks without Gradle; `pre-push` refuses `refs/heads/main`.
- [ ] `printf 'refs/heads/x a refs/heads/main b\n' | sh .githooks/pre-push origin url` prints a refusal and exits 1.
- [ ] `AGENTS.md` and `CONTRIBUTING.md` no longer mark the delivered commands as future.

## Business invariants

- The same commands give the same verdict locally and in CI.
- No Node in the repository.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
