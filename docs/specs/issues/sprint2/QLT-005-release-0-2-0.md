---
id: QLT-005
title: Release v0.2.0
sprint: 2
release: v0.2.0
order: 19
area: quality
depends_on: [FOOD-001, UI-004, SCAN-001, QLT-009, DAT-002, MEAL-001, ARC-002, DAT-003, SCAN-002, FOOD-002, FOOD-003, MEAL-002, BAK-001, SCAN-003, SET-001, QLT-004, MEAL-003, FOOD-004]
---

## Problem and scope

The sprint ends with the first version meant to hold real data.

Files: `CHANGELOG.md`, `README.md` (screenshots, status, features, installation), `app/build.gradle.kts` (`versionName` 0.2.0, `versionCode` 2).

## Dependencies

All the other tickets of the sprint.

## Acceptance criteria

- [ ] The changelog describes `v0.2.0`, and says to uninstall `v0.1.0`, whose data it does not take over.
- [ ] The README describes foods, meals, scan, import, backup and the signed installation, with screenshots of made-up data.
- [ ] The whole sprint is reviewed with `docs/review.md` with no open Critical or Warning.
- [ ] On a fresh clone, `CONTRIBUTING.md` leads to a passing `sh scripts/check.sh`.
- [ ] The preparation is merged as `chore: release v0.2.0`, and a dry run of the release on `main` succeeds.
- [ ] With the maintainer's approval, the tag `v0.2.0` is pushed; the release holds the signed APK and its checksum.
- [ ] On a phone, by the maintainer, with that APK and before real data: a CSV file is imported; a product is scanned; a meal is created and its totals match a hand calculation; a backup is exported; after uninstalling and reinstalling, restoring it gives the same foods, meals and theme.
- [ ] Only then does real data go in.

## Business invariants

- Real data goes only into a build signed with the permanent key.
- No tag without the maintainer's approval.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies. The pull request says `Refs #N`: the issue is closed after the release and the trial.
