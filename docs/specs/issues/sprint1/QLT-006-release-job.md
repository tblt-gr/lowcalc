---
id: QLT-006
title: Release job
sprint: 1
release: v0.1.0
order: 10
area: quality
depends_on: [QLT-002]
---

## Problem and scope

A release made by hand can publish an APK built from the wrong commit, under the wrong version or before CI passed. This ticket adds a job that publishes the GitHub Release from a version tag, and refuses when something is off. It also checks the Kotlin code conventions that ktlint and its Compose rules do not cover.

Files: `.github/workflows/release.yml`, `scripts/ci/release.sh`, `scripts/tests/release-test.sh`, `scripts/checks/kotlin-rules.sh`, `scripts/checks/lib/`, `scripts/tests/checks-test.sh`, `.githooks/pre-commit`, `CONTRIBUTING.md`, `AGENTS.md`.

Left out: the permanent signing key, which comes in sprint 2. Until then the APK is the debug build signed with the shared debug key.

## Dependencies

QLT-002: the job requires its `CI gate` status.

## Acceptance criteria

- [ ] Pushing a tag `v*` runs the job. A run started by hand builds the APK and shows the notes, and creates no release.
- [ ] Before building, the job refuses unless the tag is `vX.Y.Z`, equals the `versionName` of the app, its commit is on `main` with a green `CI gate`, `CHANGELOG.md` has a section for the version, and no release exists for it. A missing or failed answer refuses too.
- [ ] The release holds `lowcalc-vX.Y.Z.apk`, its SHA-256 file and the changelog section as notes. A `v0.*` version is a pre-release.
- [ ] While the APK is a debug build, the notes say it is a test version, to hold no real data and to uninstall before the next, signed one.
- [ ] Permissions are read-only by default. Only the publishing job has `contents: write`, and it runs no Gradle and no project code.
- [ ] Actions are pinned by SHA, the job writes no cache, and no value of a tag, branch or commit message is interpolated in a shell line.
- [ ] The refusals and the publishing step are tested without reaching GitHub: `sh scripts/tests/release-test.sh`.
- [ ] `CONTRIBUTING.md` says how to make a release and what to do when one fails half-way.
- [ ] `scripts/checks/kotlin-rules.sh` refuses `!!`, `GlobalScope` and `runBlocking` outside test sources, and a `@Suppress` without a reason in a comment on its line or alone above. Comments and strings are not code. `check.sh` and the `pre-commit` hook run it, and `sh scripts/tests/checks-test.sh` shows what it accepts and refuses.

## Business invariants

- A tag is pushed only after the maintainer approves.
- A version is published once, from a commit of `main` that passed `CI gate`.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
