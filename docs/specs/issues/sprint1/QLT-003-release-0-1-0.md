---
id: QLT-003
title: Release v0.1.0
sprint: 1
release: v0.1.0
order: 13
area: quality
depends_on: [DOC-001, ARC-001, QLT-001, QLT-002, UI-001, UI-002, DOM-001, DAT-001, UI-003, QLT-006, QLT-007, QLT-008]
---

## Problem and scope

The sprint ends with a version that can be installed and a repository that works from a fresh clone.

Files: `CHANGELOG.md`, `README.md` (screenshots, status, release badge), `app/build.gradle.kts` (`versionName` 0.1.0, `versionCode` 1), `scripts/ci/release.sh` and its tests, `.github/workflows/ci.yml` (temporary cache restore key).

## Dependencies

All the other tickets of the sprint.

## Acceptance criteria

- [ ] The changelog describes `v0.1.0`.
- [ ] The README has a Screenshots section after its introduction, listed in its section links, with 2 screenshots using fictional data.
- [ ] The README has a latest release badge linking to the releases page. It counts pre-releases, and shows `v0.1.0` once the release exists.
- [ ] The release job refuses a pushed tag that would publish a debug build of any version but 0.1.x. A dry run does not, as it publishes nothing.
- [ ] The preparation is merged as `chore: release v0.1.0`.
- [ ] The whole sprint is reviewed with `docs/review.md` with no open Critical or Warning.
- [ ] On a fresh clone, following `CONTRIBUTING.md` to the letter leads to a passing `sh scripts/check.sh` with no missing step.
- [ ] After merge, a dry run of the release job (QLT-006) on `main` succeeds and shows the notes of `v0.1.0`.
- [ ] Then, with the maintainer's approval, the tag `v0.1.0` is pushed. The release job creates the pre-release with the debug APK, and its notes say it is a test version, to uninstall before the next, signed one.
- [ ] The APK installs, the 4 tabs and 3 themes work, the reference data set passes, and the faulty pull request of QLT-002 was blocked.

## Business invariants

- `v0.1.0` holds no real data.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
