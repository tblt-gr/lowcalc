# Contributing

## Setup

You need git, a POSIX shell, [jq](https://jqlang.org) for the script tests and, to publish issues, the [GitHub CLI](https://cli.github.com).

The app needs JDK 21 and the Android SDK. Gradle comes with the wrapper (`./gradlew`).

### Git hooks

Enable them once per clone; every worktree of the clone then uses them:

```sh
git config core.hooksPath .githooks
```

| Hook | What it does |
|---|---|
| `commit-msg` | Checks the commit message |
| `pre-commit` | Runs the three source checks on the staged files, without Gradle |
| `pre-push` | Refuses a push to `main` |

### Android SDK

1. Download the "command line tools only" package from [Android Studio downloads](https://developer.android.com/studio#command-line-tools-only) and unpack it so that the tools are in `<sdk>/cmdline-tools/latest/`, for example `~/Android/Sdk/cmdline-tools/latest/`.
2. Install the packages. Installing them means accepting the [SDK terms](https://developer.android.com/studio/terms), so read those first:

   ```sh
   export ANDROID_HOME="$HOME/Android/Sdk"
   "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "platform-tools" "platforms/android-37.1" "build-tools/36.0.0"
   ```

   Package names use slashes. `sdkmanager` is deprecated in favour of the [Android CLI](https://developer.android.com/tools/agents/android-cli) and still forwards to it. `sdkmanager --licenses` is no longer needed.
3. Keep `ANDROID_HOME` exported, or write `sdk.dir=<sdk>` in `local.properties`, which Git ignores.

An Android Studio install with those three packages works too.

## Repository layout

```text
.github/        ownership, templates, Definition of Done, Dependabot
docs/           architecture, design, calculations, workflow, review, decisions
docs/specs/     tickets
scripts/        checks, issue script and their tests
.githooks/      git hooks
app/            application module
core/           domain, data and design system modules
feature/        one module per tab
build-logic/    Gradle convention plugins
config/         shared debug key
gradle/         version catalog and wrapper
```

What each module holds and may depend on is in [architecture](docs/architecture.md#modules).

## Checks

| Check | Command | Available |
|---|---|---|
| All checks, as CI runs them | `sh scripts/check.sh` | now |
| Tests of the checks and hooks | `sh scripts/tests/checks-test.sh` | now |
| Issue script | `sh scripts/tests/issues-test.sh` | now |
| Format, build, lint and tests | `./gradlew spotlessCheck check` | now |
| CI gate on pull requests | `CI gate` status | added by QLT-002 |

`check.sh` runs every script of `scripts/checks/` except `commit-message.sh`, which needs a message, and every script of `scripts/tests/`, then Gradle. It needs the Android SDK.

| Script in `scripts/checks/` | Refuses |
|---|---|
| `design-values.sh` | A colour, a `dp` or `sp` value, or text in `Text(...)` or `contentDescription` written in Kotlin |
| `file-sizes.sh` | A Kotlin file over 250 lines with `@Composable`, 300 otherwise |
| `module-boundaries.sh` | A module dependency outside [the architecture](docs/architecture.md#modules), an Android import in `core/domain` |
| `commit-message.sh` | A message outside the [commit rules](#commits) |

- `design-values.sh` leaves out the `theme/` folder of `core/designsystem`, `*Previews.kt` files and test sources. Put preview sample text in a `*Previews.kt` file. `0.dp`, `Color.Transparent` and `Color.Unspecified` are accepted. Not detected, so review it: text passed to other parameters, such as a title, and text inside a nested call, a `when` or `buildString` in `Text(...)`. XML resources are not scanned.
- `file-sizes.sh` exceptions are listed in `scripts/file-size-allowlist.txt`, which may only shrink.
- Spotless applies ktlint and the [Compose rules](https://mrmans0n.github.io/compose-rules/); `./gradlew spotlessApply` fixes what can be fixed. The Compose rules version must be one built for the ktlint version in the catalog.

## Kotlin and Compose

- No `!!`, no `GlobalScope`, no `runBlocking` outside tests. Dispatchers are injected.
- `val` and read-only collections. `sealed interface` for closed states, with an exhaustive `when` and no `else`.
- A `ViewModel` exposes a single `StateFlow<UiState>`, holds no `Context` and no Compose type. Screens read it with `collectAsStateWithLifecycle`.
- `XxxRoute` connects the `ViewModel`, `XxxScreen` is stateless and previewable. `modifier` is the first optional parameter. State goes down, events go up as lambdas.
- `rememberSaveable` for what must survive a rotation. Stable keys in `Lazy` lists.
- `internal` by default in a module, `public` only for its contract. Room entities never leave `core/data`.
- Comment only when the reason cannot be read in the code. Every `@Suppress` states its reason.

Scripts are POSIX `sh`: no bashisms, quoted variables, `set -eu`, and a test.

## Branches

One ticket, one branch, one pull request. Name the branch `feat/`, `fix/`, `docs/` or `chore/` followed by the ticket code and a short slug, for example `feat/DOM-001-targets`. Never push to `main`.

## Commits

- [Conventional Commits](https://www.conventionalcommits.org): `type(scope): subject`, scope optional and in lower case. Types: `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore`, `revert`.
- Subject starts in lower case, has no final period, and the whole first line stays within 72 characters.
- No attribution trailers such as `Co-Authored-By`.
- The ` (#12)` suffix added by a squash merge does not count in the 72 characters.
- Messages written by git pass: merges, reverts, `fixup!`, `squash!` and `amend!`. So do long `chore(deps): bump ...` titles from Dependabot.

## Pull requests

The title follows the commit rules, since it becomes the squash commit. Fill in the template, keep it factual and link the issue. The [merge rule](docs/workflow.md#merge-rule) applies.

## Releases and versions

- A release is a `vX.Y.Z` tag and a signed APK in a GitHub Release. The releases planned are listed with the [tickets](docs/specs/issues/README.md#releases).
- The application id is `io.github.tbltgr.lowcalc`. Test builds from pull requests carry the `.debug` suffix and install alongside a release.
- `v0.1.0` is a test build signed with the shared debug key. Put no real data in it and uninstall it before installing the next one.
- The permanent signing key is created before any real data is imported. Every later version uses it, or Android refuses the update. The maintainer keeps it, with an offline copy, and gives it to CI as secrets. It is never committed.
