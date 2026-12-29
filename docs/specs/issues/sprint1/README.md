# Sprint 1: foundation (`v0.1.0`)

Goal: an installable Android app with four tabs and a theme choice, on top of a tested calculation domain, a Room database and checks that block deviations.

The sprint is accepted when:

- the test APK installs;
- the 4 tabs and 3 themes work;
- the reference data set passes;
- a faulty pull request is blocked by CI.

## Order

| Wave | Tickets that can run in parallel | Waits for |
|---|---|---|
| 1 | DOC-001 | |
| 2 | ARC-001 | DOC-001 |
| 3 | QLT-001 | ARC-001 |
| 4 | QLT-002 | QLT-001 |
| 5 | UI-001, DOM-001, QLT-006 | QLT-002 |
| 6 | UI-002, DAT-001 | respectively UI-001, DOM-001 |
| 7 | UI-003, QLT-007 | UI-002, DAT-001 |
| 8 | QLT-008 | UI-003, QLT-007 |
| 9 | QLT-003 | all the others |

CI comes before the app code: from wave 5 on, a pull request is merged only with a green `CI gate`.

To avoid conflicts, ARC-001 declares in the catalog the dependency versions known at the start; a later ticket that needs another one lists the catalog among its files. After that, only QLT-001 changes the root `build.gradle.kts` and only UI-002 changes `build-logic`, until QLT-007 changes both. A ticket merged after QLT-001 passes `sh scripts/check.sh` on an up-to-date `main`.

Progress: [milestone `v0.1.0`](https://github.com/tblt-gr/lowcalc/milestone/1).
