---
id: QLT-004
title: Sign releases with the permanent key
sprint: 2
release: v0.2.0
order: 16
area: quality
depends_on: []
---

## Problem and scope

Releases are debug builds signed with a public key. Real data needs a permanent key: Android only updates an app signed with the same one.

Files: `.github/workflows/release.yml`, `.github/rulesets/release-tags.json`, `scripts/ci/release.sh`, `scripts/tests/release-test.sh`, `config/release-certificate.sha256`, `app/build.gradle.kts` if the release build needs it, `app/src/debug/res/values/strings.xml`, `CONTRIBUTING.md`, `AGENTS.md`.

Design:

- `VARIANT=release`. The `build` job builds an unsigned release APK and has no secret.
- A `sign` job, in the environment `release`, signs it with `zipalign` and `apksigner` of the runner. It runs no Gradle and no project code, so no build dependency sees the key. It runs on a `v*` tag and on a dry run of `main`; `publish` takes its output.
- The environment `release` allows the branch `main` and tags `v*` only, and holds the secrets `LOWCALC_KEYSTORE_BASE64`, `LOWCALC_KEYSTORE_PASSWORD`, `LOWCALC_KEY_ALIAS`. With PKCS12 the store password is also the key password.
- A tag ruleset on `v*` restricts creation, update and deletion to the repository administrator.
- Before publishing, the SHA-256 of the signing certificate (`apksigner verify --print-certs`) must equal `config/release-certificate.sha256`.
- `plan` refuses a pushed tag whose `versionCode` is not greater than that of every published release.

## Steps of the maintainer, alone

`CONTRIBUTING.md` gives them. Only the maintainer creates the key and the secrets, and types the passwords, at the prompts of `keytool` and `gh`: no command shows one or leaves it in the shell history, and none goes into the repository, a log, an issue or a chat. Steps 0 to 4 come before the merge, since the fingerprint file is part of the pull request.

0. Before any secret is set and before the workflow first runs: the environment `release` exists with its branch and tag policy, and the tag ruleset is active (`gh api`, with the maintainer's approval).
1. In a directory outside any clone: `keytool -genkeypair -keystore lowcalc-release.keystore -alias lowcalc -keyalg RSA -keysize 4096 -validity 10000`
2. Keep the keystore and its password with a copy off this computer. Losing them means every user reinstalls and restores a backup.
3. `base64 -w0 lowcalc-release.keystore | gh secret set LOWCALC_KEYSTORE_BASE64 --env release`, then `gh secret set <name> --env release` for the two others, at the hidden prompt.
4. Give the SHA-256 certificate fingerprint printed by `keytool -list -v`: it is public.

## Dependencies

None. The release job comes from QLT-006.

## Acceptance criteria

- [ ] `sh scripts/tests/release-test.sh`, without GitHub, shows: a debug build of 0.2.0 refused; a `versionCode` equal or lower than a published one refused; a wrong or missing certificate refused; an unsigned APK never published; a missing answer refused.
- [ ] Secrets are read by the `sign` job only, passed to the tools by environment or file, never as arguments, never printed; the keystore file is removed at the end of the job.
- [ ] Only `publish` has `contents: write`; actions are pinned by SHA; no cache is written.
- [ ] A dry run on another branch builds and does not sign.
- [ ] After merge: the environment is restricted to `main` and `v*` (`gh api repos/tblt-gr/lowcalc/environments/release`), the tag ruleset is active, and a dry run on `main` gives an APK whose certificate matches, not debuggable, with the id `io.github.tbltgr.lowcalc`.
- [ ] That APK installs and starts on a phone (maintainer).
- [ ] The debug build is named "LowCalc test".
- [ ] The release notes no longer call a signed build a test version.
- [ ] `CONTRIBUTING.md` describes the key, the environment, the ruleset and the recovery from a failed signing.

## Business invariants

- Every version from `v0.2.0` on is signed with the same key and has a greater `versionCode`.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies. The pull request says `Refs #N`: the issue is closed after the steps that follow the merge.
