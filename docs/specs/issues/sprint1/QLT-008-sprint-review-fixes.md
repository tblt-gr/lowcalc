---
id: QLT-008
title: Fix the findings of the sprint review
sprint: 1
release: v0.1.0
order: 12
area: quality
depends_on: [QLT-007, UI-003]
---

## Problem and scope

The review of sprint 1 found defects to fix before `v0.1.0`: an exported activity of the tooling in the published debug APK, promises that no test protects, and smaller faults in the app, the build and the checks.

Files: `app`, `core/data`, `core/designsystem`, `feature/settings`, `build-logic`, `gradle/libs.versions.toml`, `scripts`, `CONTRIBUTING.md`.

Left out: any new feature.

## Dependencies

UI-003 and QLT-007: the last tickets that change the app and the build.

## Acceptance criteria

- [ ] In the merged debug manifest and the debug APK, the only exported activity is `MainActivity`; every other exported component is protected by a system permission.
- [ ] A test on the installed package fails if backup is allowed, if the requested permissions change or if another activity is exported.
- [ ] A test fails if a tab is announced twice.
- [ ] A second failure in a row to save the theme is announced again.
- [ ] After a failed read, leaving the app and coming back reads again; a rotation shows no loading state.
- [ ] On a clean tree, a build restores no reference image, and verification still fails on a wrong or missing one.
- [ ] A test fails if a theme write emits the unchanged body again.
- [ ] A stored body is read without catching anything but the refusal of the domain.
- [ ] The theme choice takes no selected value without a nullable type at its call site.
- [ ] The version catalog has no unused entry, Guava and Bouncy Castle are up to date, and `CONTRIBUTING.md` says that a constraint is dropped once the Android Gradle Plugin brings that version.
- [ ] The commit message check refuses a body.

## Business invariants

- The screenshots are unchanged.
- No check or test is weakened.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
