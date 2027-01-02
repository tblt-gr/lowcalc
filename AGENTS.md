# LowCalc

Personal Android calorie and nutrition tracker: Kotlin, Jetpack Compose, Room. Data stays on the device. Interface in French, repository in English.

## Commands

| Command | What it does |
|---|---|
| `./gradlew check` | Compile, Lint and unit tests of every module |
| `./gradlew :app:assembleDebug` | Debug APK, in `app/build/outputs/apk/debug/` |
| `sh scripts/check.sh` | Every check, same as CI. Run it before a pull request |
| `sh scripts/check.sh tests` | The tests alone, as the CI job `tests`. `static` runs the rest, as `check` |
| `sh scripts/tests/checks-test.sh` | Test the repository checks and git hooks |
| `sh scripts/tests/release-test.sh` | Test the release script and workflow, without touching GitHub |
| `./gradlew spotlessApply` | Format the Kotlin code |
| `git config core.hooksPath .githooks` | Enable the git hooks, once per clone |

## Where the knowledge lives

One fact has one owner. Link to it, do not copy it.

| Owner | Content |
|---|---|
| [docs/architecture.md](docs/architecture.md) | Platform, modules, dependencies, screen flow, data |
| [docs/calculations.md](docs/calculations.md) | Formulas, rounding, nutrient rules, reference data set |
| [docs/backup-format.md](docs/backup-format.md) | Backup file, field by field |
| [docs/food-import.md](docs/food-import.md) | CSV file of foods: columns, what is accepted, what happens to each line |
| [docs/days.md](docs/days.md) | Days and meal schema: new day, slots, placing and composing, undo, breakdown and detail of a nutrient |
| [docs/design.md](docs/design.md) | Visual rules, gestures, accessibility |
| [docs/workflow.md](docs/workflow.md) | Life of a ticket, parallel work, merge rule |
| [docs/orchestration.md](docs/orchestration.md) | Running a sprint with several agents: roles, waves, sprint review |
| [docs/review.md](docs/review.md) | Review grid and severity levels |
| [docs/adr/](docs/adr/README.md) | Decisions and their reasons |
| [docs/tickets.md](docs/tickets.md) | Tickets: where they are written, codes, versions, scope |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Setup, checks, code conventions, commits, releases |
| [.github/DEFINITION_OF_DONE.md](.github/DEFINITION_OF_DONE.md) | Requirements common to all tickets |

## Never violate

- Everything versioned is in English. The interface is in French, in `strings.xml`.
- Fictional data only, in code, tests, tickets and screenshots. Never force-add an ignored file.
- An unknown value is never zero.
- No nutrition calculation outside `core/domain`.
- Colours, dimensions and fonts only in `core/designsystem/theme`.
- A `feature` module never depends on another `feature` or on `core/data`. `core/domain` has no Android dependency.
- No destructive database migration.
- The only network call is the product lookup on Open Food Facts. No personal data is sent.
- Touch targets: 48 dp aimed, 44 dp minimum. Text contrast at least 4.5:1. Text scales to 200 % without losing information.
- A file with `@Composable` has at most 250 lines, any other Kotlin file 300.
- Scripts and git hooks are POSIX `sh`. No Node in the repository.
- No custom skill or agent definition files in the repository.
- Never push to `main`. Squash merge only, under the [merge rule](docs/workflow.md#merge-rule).
- Never push a `v*` tag without the maintainer's approval: it publishes a [release](CONTRIBUTING.md#making-a-release).
- Never create, read or ask for the release key or its password, and never approve a run of the `release` environment or loosen its protections: [the maintainer alone](CONTRIBUTING.md#the-signing-key) does.
- Replies to the maintainer are in French.
- Commit, pull request and issue text describe the change only: no attribution trailers, no mention of the tools used to write it.

## Agent workflow

- Given a ticket: follow [the life of a ticket](docs/workflow.md#life-of-a-ticket), and touch only what it covers.
- Given a review: commit and push nothing, and use [the review grid](docs/review.md).
- Asked to orchestrate, to run a wave, or to continue with no ticket of your own: follow [docs/orchestration.md](docs/orchestration.md).

## Traps

- Android Gradle Plugin 9 includes Kotlin support. Do not apply `org.jetbrains.kotlin.android`.
- SDK levels, JDK and strictness settings come from the `lowcalc.*` convention plugins in `build-logic/`. Module build files do not repeat them.
- Versions live in `gradle/libs.versions.toml`, the Gradle version in the wrapper. A plugin new to the build is also declared, with `apply false`, in the root `build.gradle.kts`.
- Kotlin and Lint warnings fail the build. Fix them rather than silence them.
- Room 3 lives in `androidx.room3`, and its test helper differs from Room 2. Read the Room 3 documentation, not remembered Room 2 code.
- After editing `.editorconfig`, run `./gradlew --stop`: the daemon keeps the old one.
- A check that refuses correct code is fixed, with a test, not bypassed. What each one accepts: [checks](CONTRIBUTING.md#checks).
- `CLAUDE.md` is a symlink to this file. Edit `AGENTS.md`.
