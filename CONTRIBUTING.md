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
.github/        CI, rulesets of main and of the release tags, ownership, templates, Definition of Done, Dependabot
docs/           architecture, design, calculations, workflow, tickets, review, decisions
scripts/        checks, CI gate, release and their tests
.githooks/      git hooks
app/            application module
core/           domain, data and design system modules
feature/        one module per tab
build-logic/    Gradle convention plugins
config/         shared debug key, fingerprint of the release certificate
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

`release-test.sh` also signs with the real tools and a throwaway key when `ANDROID_HOME` has the build-tools that `release.yml` names. Without them it says `skipped`, except on GitHub, where it fails.

A new home-made check is written only when the same fault has come back twice and no existing tool finds it.

`check.sh` takes an optional argument. `tests` runs the unit, screen and screenshot tests, `static` everything else, and `all`, the default, the whole.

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

CameraX brings a vulnerable Guava into the app: `feature/foods` raises it with a constraint of its own, dropped the same way.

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

- A release is a `vX.Y.Z` tag and an APK in a GitHub Release, signed with the [permanent key](#the-signing-key) from `v0.2.0` on. The releases planned are listed with the [tickets](docs/tickets.md#versions).
- The application id is `io.github.tbltgr.lowcalc`. Test builds from pull requests carry the `.debug` suffix, are named "LowCalc test" and install alongside a release.
- `v0.1.0` is a test build signed with the shared debug key. It has the `.debug` id, so installing the APK of a pull request replaces it. Put no real data in it and uninstall it before installing the next one.
- The permanent signing key is created before any real data is imported. The release refuses to publish a debug build of any version but 0.1.x, and a `versionCode` that is not greater than that of every release.

### The signing key

Every version from `v0.2.0` on is signed with one permanent key and has a greater `versionCode` than the last, or Android refuses the update. The key is never committed. The maintainer alone creates it, keeps it with its password, gives them to CI and approves each signing: no one else creates, reads, asks for or receives them.

[`release.yml`](.github/workflows/release.yml) keeps the key apart from the build. `build` runs Gradle, gets no secret and leaves an unsigned APK. `sign` checks out nothing and runs no Gradle: with `zipalign` and `apksigner` of the runner, it aligns and signs that APK, then refuses it unless the certificate is the one in `config/release-certificate.sha256`. `publish` takes only those bytes, and checks the `versionCode` against the published releases again. The secrets `LOWCALC_KEYSTORE_BASE64` and `LOWCALC_KEYSTORE_PASSWORD` belong to the environment `release`, which:

- serves the branch `main` and the tags `v*` only, so a workflow changed on another branch or in a pull request gets no secret;
- waits for the maintainer's approval at each run, which gives the key to the workflow as it is at the commit of that run ([step 5](#setting-up-the-signing-once)).

The [ruleset of the release tags](.github/rulesets/release-tags.json) lets only the repository administrator create, move or delete a `v*` tag.

Signing does not vouch for the content: what a build dependency puts into the APK is signed with the rest.

A token of the maintainer has the rights of the maintainer: it can approve a run and change these protections. No agent does either.

### Setting up the signing, once

These steps come before the first run of `sign`, and the maintainer runs them one command at a time, in a terminal of their own. `gh` must be signed in as the owner of the repository.

**0. Protect first**, before any secret exists. From a clone that has the ruleset file:

```sh
gh api -X PUT repos/tblt-gr/lowcalc/environments/release --input - <<EOF
{
  "reviewers": [{ "type": "User", "id": $(gh api users/tblt-gr --jq .id) }],
  "prevent_self_review": false,
  "deployment_branch_policy": { "protected_branches": false, "custom_branch_policies": true }
}
EOF
gh api -X POST repos/tblt-gr/lowcalc/environments/release/deployment-branch-policies -f name=main -f type=branch
gh api -X POST repos/tblt-gr/lowcalc/environments/release/deployment-branch-policies -f name='v*' -f type=tag
gh api -X POST repos/tblt-gr/lowcalc/rulesets --input .github/rulesets/release-tags.json
```

Each prints the JSON of what it made. Then, on GitHub, under Settings, Environments, `release`, untick "Allow administrators to bypass configured protection rules" and save. Check the result:

```sh
gh api repos/tblt-gr/lowcalc/environments/release --jq '[.can_admins_bypass, .protection_rules[].type, .protection_rules[].reviewers[]?.reviewer.login]'
gh api repos/tblt-gr/lowcalc/environments/release/deployment-branch-policies --jq '.branch_policies[] | "\(.type) \(.name)"'
gh api repos/tblt-gr/lowcalc/rulesets --jq '.[] | "\(.id) \(.name) \(.enforcement)"'
gh api repos/tblt-gr/lowcalc/rulesets/ID --jq .current_user_can_bypass
```

In the last one, replace `ID` with the number that the third one printed for `release tags`. They show, in turn:

1. `false`, `"required_reviewers"`, `"branch_policy"` and `"tblt-gr"`, the only reviewer;
2. `branch main` and `tag v*`, nothing else;
3. a line ending in `release tags active`, which starts with its number;
4. `always`: the administrator, and so the maintainer, can push tags.

**1. Create the key**, in a new folder outside any clone. First make a password in a password manager and save it there: 20 characters or more, without accented letters.

```sh
mkdir -m 700 ~/lowcalc-key
cd ~/lowcalc-key
keytool -genkeypair -keystore lowcalc-release.keystore -alias lowcalc -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=LowCalc"
```

`keytool` asks `Enter keystore password:` then `Re-enter new password:`, shows nothing while you type, and then says `Generating 4,096 bit RSA key pair`. It is the only password: a PKCS12 keystore has the same for the key. `-dname` answers the questions about a name, which would be public in every APK.

**2. Keep two copies, and check each.** Copy `lowcalc-release.keystore` to two different places off this computer that would not be lost together, for instance an attachment in the password manager and a USB stick kept elsewhere. Keep the password in two places as well, such as the password manager and paper. Losing every copy of the key, or the password, means that every user reinstalls and restores a backup. In WSL, `explorer.exe .`, run in `~/lowcalc-key`, opens that folder in the Windows file manager. Then check what you stored, one place after the other: get the file back from that place, into the same folder, under the name `copy.keystore`, and run:

```sh
keytool -list -v -keystore lowcalc-release.keystore -alias lowcalc
keytool -list -v -keystore copy.keystore -alias lowcalc
```

At both prompts, paste or type the password from where you keep it (in Windows Terminal, a right click pastes). Both must show the same `SHA256:` line. `keystore password was incorrect`, or a `WARNING` and no `SHA256:` line, means that what you entered is not the password of the key. Then remove the file you got back with `rm copy.keystore`, and do the same for the second place.

**3. Give both to CI.** The first command says nothing but that the secret is set. The second asks `Paste your secret`: type or paste the password and press Enter. It shows as stars at most.

```sh
base64 -w0 lowcalc-release.keystore | gh secret set LOWCALC_KEYSTORE_BASE64 --env release --repo tblt-gr/lowcalc
gh secret set LOWCALC_KEYSTORE_PASSWORD --env release --repo tblt-gr/lowcalc
```

`gh secret list --env release --repo tblt-gr/lowcalc` now shows the two names, and `gh secret list --repo tblt-gr/lowcalc` neither: a repository secret would be readable from any branch. The alias is no secret of CI: the keystore holds one key, and `apksigner` takes an alias as an argument only.

**4. Give the fingerprint.** The `SHA256:` line of step 2, under `Certificate fingerprints`, holds 32 pairs such as `AB:CD`. It is public: it goes, alone on one line, into `config/release-certificate.sha256`, by a pull request. Keep `~/lowcalc-key` for now.

**5. Check, then approve each signing.** Approving gives the key to the workflow as it is at the commit of the run. The waiting run shows "Review deployments", and its page names that commit, here `COMMIT`. `LAST` is the commit of the last run whose `sign` job succeeded, never the waiting run or a rejected one: the Deployments page of the repository, environment `release`, lists those too, so open the run and check that `sign` is green. Before approving, in a clone:

```sh
git fetch origin
git merge-base --is-ancestor COMMIT origin/main && echo 'on main' || echo 'NOT on main: do not approve'
git diff LAST COMMIT -- .github/workflows
```

No output from the last command means that no workflow changed; otherwise read every change, in every file, since any workflow can name the environment `release`. The first time there is no `LAST`: read each file that `git ls-tree --name-only COMMIT .github/workflows/` lists, with `git show COMMIT:FILE`. The run summary shows the version, `versionCode`, commit and SHA-256 of the unsigned APK: the build writes it, so judge the commit that GitHub names, not that one. If all is as expected, tick `release`, then "Approve and deploy"; otherwise reject.

Once a first dry run on `main` has signed, the secrets are proven. Then, and only if both copies of step 2 exist and were checked, delete the original with `rm -r ~/lowcalc-key`, and any copy left on this computer, the recycle bin included. Nothing here needs the key.

**After a mistake.** Running step 1 again answers `alias <lowcalc> already exists`: `keytool` does not replace a key. As long as no release has been signed with it, remove it with `rm ~/lowcalc-key/lowcalc-release.keystore` and redo steps 1 to 4: two new copies in place of the old ones, new secrets, a new fingerprint. Once a release is signed with the key, never delete it or its copies.

A lost or leaked key cannot be replaced for an installed app: its users save a backup, uninstall, install a version signed with a new key and restore. Delete the secrets of a leaked key, then redo steps 1 to 4.

### Making a release

1. Merge the preparation: `versionName` and `versionCode` in `app/build.gradle.kts`, and a `## [X.Y.Z]` section in `CHANGELOG.md`.
2. Once `CI gate` is green on `main`, try the job: `gh workflow run release.yml --ref main`. This dry run builds the APK, waits for the [approval](#setting-up-the-signing-once) to sign it, shows the notes in the run summary and creates nothing. `gh run download <run id> -n lowcalc-release` gets the signed APK. On another branch a dry run builds only.
3. With the maintainer's approval, and never without it, tag the commit of that dry run, which `main` may have left behind, and push the tag:

   ```sh
   commit=$(gh run list --workflow release.yml --event workflow_dispatch --branch main --status success -L 1 --json headSha --jq '.[0].headSha')
   git fetch origin
   git tag vX.Y.Z "$commit"
   git push origin vX.Y.Z
   ```

   An annotated or signed tag works too; git asks for a message if it signs tags.

[`release.yml`](.github/workflows/release.yml) then builds the APK, signs it once the maintainer approves, and publishes it with its SHA-256 file and the changelog section. A `v0.*` version is a pre-release. Check a download with `sha256sum -c lowcalc-vX.Y.Z.apk.sha256`.

### When a release fails

A run uses the workflow and the scripts of the tagged commit: a fix to them needs a new tag on a newer commit.

| Failure | What to do |
|---|---|
| The tag is refused | Fix what the message names. If it needs a new commit, delete the tag with `git push origin :refs/tags/vX.Y.Z` and `git tag -d vX.Y.Z`, then tag again, with the maintainer's approval |
| `CI gate` was not green yet, or a download failed | `gh run rerun <run id> --failed` |
| The signing was rejected, or not approved within 30 days | `gh run rerun <run id> --failed`, then approve. After 30 days, see below |
| `sign` says that a secret is empty or not base64, or `apksigner` that the password was incorrect | Set the secret again ([step 3](#setting-up-the-signing-once)), then `gh run rerun <run id> --failed` and approve |
| `sign` says that the certificate is not that of the file | The secrets hold another key, or the file another fingerprint. Once a release is signed, the file is right: set the secrets from the copy of the key. Before that, correct the wrong one: a new fingerprint needs a new commit and tag |
| `sign` says that the runner has no tool of the build-tools | The runner image changed: change `BUILD_TOOLS` in `release.yml` by a pull request, then tag the new commit |
| `publish` says that the `versionCode` is not greater than that of a release | A later release came out while this one waited. Do not publish this one: release the next version |
| `publish` failed and left nothing | `gh run rerun <run id> --failed` |
| `publish` failed and left a draft or a release without all its files | `gh release delete vX.Y.Z`, which keeps the tag, then `gh run rerun <run id> --failed` |

The files of a run are kept 14 days: after that, use `gh run rerun <run id>` to build them again. GitHub refuses a re-run 30 days after the first run: then, with the maintainer's approval, delete the tag as above, tag the same commit again and push it, which starts a new run. A release that people may have downloaded is not replaced: publish the next patch version.
