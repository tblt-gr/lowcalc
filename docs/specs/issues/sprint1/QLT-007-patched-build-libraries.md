---
id: QLT-007
title: Patched versions of the build libraries
sprint: 1
release: v0.1.0
order: 11
area: quality
depends_on: [QLT-002, UI-002, DAT-001]
---

## Problem and scope

Dependabot reports 9 vulnerabilities in libraries that only the build tools bring: the Android Gradle Plugin, Lint and the annotation processors. The app ships none of them, but they run on the machines that build and sign it. This ticket raises them to patched versions with Gradle dependency constraints.

Files: `gradle/libs.versions.toml`, `build.gradle.kts`, `build-logic`, `CONTRIBUTING.md`.

Left out: any change to what the dependency graph covers, and dismissing alerts.

## Dependencies

QLT-002 submits the dependency graph. UI-002 and DAT-001 add the screenshot and annotation processor classpaths that the constraints must cover.

## Acceptance criteria

- [ ] The dependency graph, built locally with the init script of the pinned `gradle/actions/dependency-submission`, holds no version in a vulnerable range of the 9 alerts, in any configuration.
- [ ] No stable Android Gradle Plugin that brings the patched versions by itself is available; otherwise it is used instead of the constraints.
- [ ] Versions are declared once, in the catalog, and are constraints: no `force`, no exclusion.
- [ ] `sh scripts/check.sh`, `:app:assembleDebug` and `:app:assembleRelease` pass, with Lint and signing run again rather than taken from the cache.
- [ ] The screenshots are unchanged and `apksigner verify` accepts the debug APK.
- [ ] `CONTRIBUTING.md` says where the constraints are and when to remove them.
- [ ] After merge, the `dependency-submission` job succeeds and the 9 alerts are closed as fixed.

## Business invariants

- The runtime classpaths of the app and its modules do not change.
- No alert is dismissed and no check is weakened.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
