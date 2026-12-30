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
| `pre-commit` | Runs the four source checks on the staged files, without Gradle |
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
.github/        CI, ruleset of main, ownership, templates, Definition of Done, Dependabot
docs/           architecture, design, calculations, workflow, tickets, review, decisions
scripts/        checks, CI gate, release and their tests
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
| Release script and workflow | `sh scripts/tests/release-test.sh` | now |
| Format, build, lint and tests | `./gradlew spotlessCheck check` | now |
| CI gate on pull requests | `CI gate` status | now |

A new home-made check is written only when the same fault has come back twice and no existing tool finds it.

`check.sh` takes one argument. `tests` runs the unit, screen and screenshot tests, `static` everything else, and `all`, the default, the whole. In CI the job `tests` runs `tests` and the job `check` runs `static`.

`all` and `static` run every script of `scripts/checks/` except `commit-message.sh`, which needs a message, and every script of `scripts/tests/`, then Gradle. `static` leaves out of `spotlessCheck check`, with `-x`, the tasks that `tests` runs. `check.sh` needs the Android SDK.

Last, `all` and `static` fail if `core/data/schemas` differs from git, since the build rewrites the schemas and would hide a wrong one. It compares with the index: `git add` the schema of a new database version, then run it.

| Script in `scripts/checks/` | Refuses |
|---|---|
| `design-values.sh` | A colour, a `dp` or `sp` value, or text in `Text(...)` or `contentDescription` written in Kotlin |
| `file-sizes.sh` | A Kotlin file over 250 lines with `@Composable`, 300 otherwise |
| `kotlin-rules.sh` | `!!`, `GlobalScope` or `runBlocking` outside test sources; a `@Suppress` without a reason |
| `module-boundaries.sh` | A module dependency outside [the architecture](docs/architecture.md#modules), an Android import in `core/domain` |
| `commit-message.sh` | A message outside the [commit rules](#commits); with `--title`, a title outside the [pull request rules](#pull-requests) |

- `design-values.sh` leaves out the `theme/` folder of `core/designsystem`, `*Previews.kt` files and test sources. Put preview sample text in a `*Previews.kt` file. `0.dp`, `Color.Transparent` and `Color.Unspecified` are accepted. Not detected, so review it: text passed to other parameters, such as a title, and text inside a nested call, a `when` or `buildString` in `Text(...)`. XML resources are not scanned.
- `kotlin-rules.sh` takes as a reason any comment on the line of `@Suppress`, or alone on the line above. It does not judge the text, and does not look at `@SuppressLint`. ktlint and the Compose rules have no rule for what it refuses.
- `file-sizes.sh` exceptions are listed in `scripts/file-size-allowlist.txt`, which may only shrink.
- Spotless applies ktlint and the [Compose rules](https://mrmans0n.github.io/compose-rules/); `./gradlew spotlessApply` fixes what can be fixed. The Compose rules version must be one built for the ktlint version in the catalog.

### Screenshot tests

The reference images are in `src/test/screenshots/` of the module. `check` compares them with what the code renders now, and fails when any pixel differs. The images are verified on Linux x86_64; another system may render them differently.

| Command | What it does |
|---|---|
| `./gradlew verifyRoborazziDebug` | Compare. Differences are drawn in `build/outputs/roborazzi/` of the module |
| `./gradlew recordRoborazziDebug` | Record the images again. Open each one before committing it |

A module gets screenshot tests by applying `lowcalc.android.screenshot` after its Compose convention. A test captures with `captureScreenshot`, and runs on Robolectric with native graphics, `SCREENSHOT_SDK` and `SCREENSHOT_QUALIFIERS`. When the `tests` job fails, the differences are in its `roborazzi-differences` artifact.

## CI

[`ci.yml`](.github/workflows/ci.yml) runs on pull requests and on pushes to `main`. `main` requires one status, `CI gate`, which is green only if the jobs it needs are.

| Failed job | What to do |
|---|---|
| `pr-title` | Edit the title so that it follows the [pull request rules](#pull-requests); the run starts again |
| `check` | Run `sh scripts/check.sh static`, fix and push |
| `tests` | Run `sh scripts/check.sh tests`, fix and push |
| `build` | Run `./gradlew :app:assembleDebug`, fix and push |
| `secrets` | Revoke the secret first, then remove it from the history of the branch |
| `dependencies` | Move to a version without the reported vulnerability |
| `dependency-submission` | On `main` only: read the log, then re-run the job |
| `CI gate` | Fix the job it names |

`dependencies` compares only what GitHub knows before the merge, such as the actions of the workflows. It does not see Gradle libraries, whose graph is submitted from `main` only: those are covered after the merge by Dependabot alerts on `main`. In review, check the advisories of a new library by hand.

`check`, `tests`, `build` and `dependency-submission` restore the Gradle cache, and only a successful `tests` on `main` saves one. After a change of libraries, a pull request starts from an earlier entry, while `main` starts empty, so that the new entry holds nothing older. Before saving it, `tests` also runs what `check` and `build` need. The Robolectric jars have an entry of their own, handled the same way. To start from nothing, run `gh cache delete --all`.

The build tools bring some vulnerable libraries: the `patched-build` bundle of [the version catalog](gradle/libs.versions.toml) raises them. `build-logic` covers the plugin classpaths, its conventions cover `ksp` and Lint. A constraint is dropped, with its version, once the Android Gradle Plugin, or another tool that brings the library, brings that version itself.

A failure that the change cannot explain, such as a download error, is handled with "Re-run failed jobs".

To try the app of a pull request, download `lowcalc-debug-apk` from the summary of its last CI run, or with `gh run download <run id> -n lowcalc-debug-apk`. It is kept 14 days. An APK built from a fork runs the contributor's code and can read the data of an installed debug build, so install it only after reading the diff.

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
- The message is the subject line only, and the check refuses a body: details go in the pull request.
- No attribution trailers such as `Co-Authored-By`.
- The ` (#12)` suffix added by a squash merge does not count in the 72 characters.
- Messages written by git pass: merges, reverts, `fixup!`, `squash!` and `amend!`. So do long `chore(deps): bump ...` titles from Dependabot.

## Pull requests

The title follows the commit rules, since it becomes the squash commit. Of the messages written by git only `Revert "..."` is accepted, and no CI skip marker such as `[skip ci]`. Fill in the template, keep it factual and link the issue. The [merge rule](docs/workflow.md#merge-rule) applies.

## Releases and versions

- A release is a `vX.Y.Z` tag and an APK in a GitHub Release, signed with the permanent key from sprint 2 on. The releases planned are listed with the [tickets](docs/tickets.md#versions).
- The application id is `io.github.tbltgr.lowcalc`. Test builds from pull requests carry the `.debug` suffix and install alongside a release.
- `v0.1.0` is a test build signed with the shared debug key. It has the `.debug` id, so installing the APK of a pull request replaces it. Put no real data in it and uninstall it before installing the next one.
- The permanent signing key is created before any real data is imported. Every later version uses it, or Android refuses the update: the release job refuses to publish a debug build of any version but 0.1.x. The maintainer keeps it, with an offline copy, and gives it to CI as secrets. It is never committed.

### Making a release

1. Merge the preparation: `versionName` and `versionCode` in `app/build.gradle.kts`, and a `## [X.Y.Z]` section in `CHANGELOG.md`.
2. Once `CI gate` is green on `main`, try the job: `gh workflow run release.yml --ref main`. This dry run builds the APK, shows the notes in the run summary and creates nothing.
3. With the maintainer's approval, and never without it, tag the commit of that dry run, which `main` may have left behind, and push the tag:

   ```sh
   commit=$(gh run list --workflow release.yml --event workflow_dispatch --branch main --status success -L 1 --json headSha --jq '.[0].headSha')
   git fetch origin
   git tag vX.Y.Z "$commit"
   git push origin vX.Y.Z
   ```

   An annotated or signed tag works too; git asks for a message if it signs tags.

[`release.yml`](.github/workflows/release.yml) then builds the APK and publishes it with its SHA-256 file and the changelog section. A `v0.*` version is a pre-release. Check a download with `sha256sum -c lowcalc-vX.Y.Z.apk.sha256`.

### When a release fails

A run uses the workflow and the scripts of the tagged commit: a fix to them needs a new tag on a newer commit.

| Failure | What to do |
|---|---|
| The tag is refused | Fix what the message names. If it needs a new commit, delete the tag with `git push origin :refs/tags/vX.Y.Z` and `git tag -d vX.Y.Z`, then tag again, with the maintainer's approval |
| `CI gate` was not green yet, or a download failed | `gh run rerun <run id> --failed` |
| `publish` failed and left nothing | `gh run rerun <run id> --failed` |
| `publish` failed and left a draft or a release without all its files | `gh release delete vX.Y.Z`, which keeps the tag, then `gh run rerun <run id> --failed` |

The files of a run are kept 14 days: after that, use `gh run rerun <run id>` to build them again. GitHub refuses a re-run 30 days after the first run: then, with the maintainer's approval, delete the tag as above, tag the same commit again and push it, which starts a new run. A release that people may have downloaded is not replaced: publish the next patch version.
