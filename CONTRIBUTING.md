# Contributing

## Setup

You need git, a POSIX shell, [jq](https://jqlang.org) for the script tests and, to publish or track issues, the [GitHub CLI](https://cli.github.com).

The app will need JDK 21 and the Android SDK. The installation steps are added by ARC-001. Git hooks are added by QLT-001.

## Repository layout

```text
.github/        ownership, templates, Definition of Done, Dependabot
docs/           architecture, design, calculations, workflow, review, decisions
docs/specs/     tickets and roadmap
scripts/        issue scripts and their tests
```

Added by ARC-001: the Gradle modules described in [architecture](docs/architecture.md#modules), and `build-logic/`.

## Checks

| Check | Command | Available |
|---|---|---|
| Issue scripts | `sh scripts/tests/issues-test.sh` | now |
| Build, lint and tests | `./gradlew check` | added by ARC-001 |
| All checks, as CI runs them | `sh scripts/check.sh` | added by QLT-001 |
| CI gate on pull requests | `CI gate` status | added by QLT-002 |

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

- [Conventional Commits](https://www.conventionalcommits.org): `type(scope): subject`, scope optional.
- Subject starts in lower case, has no final period, and the whole first line stays within 72 characters.
- No attribution trailers such as `Co-Authored-By`.

## Pull requests

The title follows the commit rules, since it becomes the squash commit. Fill in the template, keep it factual and link the issue. The [merge rule](docs/workflow.md#merge-rule) applies.

## Releases and versions

- A release is a `vX.Y.Z` tag and a signed APK in a GitHub Release. The releases planned are listed with the [tickets](docs/specs/issues/README.md#releases).
- The application id is `io.github.tbltgr.lowcalc`. Test builds from pull requests carry the `.debug` suffix and install alongside a release.
- `v0.1.0` is a test build signed with the shared debug key. Put no real data in it and uninstall it before installing the next one.
- The permanent signing key is created before any real data is imported. Every later version uses it, or Android refuses the update. The maintainer keeps it, with an offline copy, and gives it to CI as secrets. It is never committed.
