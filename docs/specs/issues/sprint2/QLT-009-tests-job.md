---
id: QLT-009
title: Separate tests job and a Gradle cache that does not grow
sprint: 2
release: v0.2.0
order: 4
area: quality
depends_on: []
---

## Problem and scope

In CI the tests are hidden in the `check` job: a failed test and a failed style rule look the same. The Gradle cache also grows at each change of libraries, since a new entry starts from the previous one (1.5 to 2.8 GB in a day, for a limit of 10 GB per repository).

Files: `.github/workflows/ci.yml`, `scripts/check.sh`, `scripts/ci/gate.sh`, `scripts/tests/ci-gate-test.sh`, `scripts/tests/checks-test.sh` if `check.sh` is tested there, `CONTRIBUTING.md`, `AGENTS.md`.

Interface: `sh scripts/check.sh [all|static|tests]`, default `all`. `tests` runs the unit, screen and screenshot tests; `static` runs everything else. A job named `tests` runs the second, `check` the first.

Left out: emulator tests; the release workflow.

## Cache

The entry saved on `main` must hold what one build of the current libraries needs, and nothing older. One way: fall back to the previous entry (`restore-keys`) on pull requests only, and start empty on `main` when the key changes. Another way is fine if it meets the criteria.

## Dependencies

None.

## Acceptance criteria

- [ ] CI shows a job `tests` next to `check`, and the two run in parallel.
- [ ] `CI gate` needs `tests` and fails when it fails, is cancelled or is missing: `sh scripts/tests/ci-gate-test.sh` covers it.
- [ ] No check is lost: the tasks of `./gradlew spotlessCheck check --dry-run` before the change are all among those of `static` and `tests` after it. The two lists and their difference are in the pull request.
- [ ] The repository scripts and their tests still run in CI, and the check of `core/data/schemas` against git still fails on a wrong schema.
- [ ] A broken unit test and a changed reference image make `tests` red and leave `check` green; a style fault does the opposite (shown on a throwaway pull request, then closed).
- [ ] The `roborazzi-differences` artifact comes from `tests`.
- [ ] Time from start to `CI gate` with a warm cache is at most 1.2 times that of the last runs of `main`; both figures are in the pull request.
- [ ] A second run with unchanged libraries downloads no dependency in `check`, `tests` or `build`.
- [ ] After a change of libraries, the entry saved on `main` is within 10 % of one built from an empty cache; the sizes (`gh cache list`) are in the pull request or, for what only `main` shows, in a comment after merge.
- [ ] `CONTRIBUTING.md` and `AGENTS.md` describe the job, the argument of `check.sh` and the cache.

## Business invariants

- Nothing reaches `main` without a green `CI gate`.
- A pull request gets no write permission and saves no cache.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
