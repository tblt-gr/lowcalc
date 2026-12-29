---
id: QLT-002
title: CI gate and protection of main
sprint: 1
release: v0.1.0
order: 4
area: quality
depends_on: [QLT-001]
---

## Problem and scope

Local checks can be skipped. This ticket runs them in CI, gives `main` a single required status and attaches a test APK to each pull request.

Files: `.github/workflows/ci.yml`, `.github/rulesets/main.json`, `.github/dependabot.yml`, `CONTRIBUTING.md`, `README.md`.

## Dependencies

QLT-001.

## Acceptance criteria

- [ ] CI runs on pull requests and on pushes to `main`, with `permissions: contents: read`, actions pinned by SHA and outdated runs cancelled.
- [ ] Job `pr-title` passes the title through an environment variable to `commit-message.sh`, never interpolated into the shell.
- [ ] Job `check` uses JDK 21 and `gradle/actions/setup-gradle`, and runs `sh scripts/check.sh`.
- [ ] Job `build` runs `:app:assembleDebug` and uploads the APK as `lowcalc-debug-apk`, kept 14 days.
- [ ] Job `secrets` runs gitleaks on the history.
- [ ] Job `dependencies` runs `actions/dependency-review-action` on pull requests, failing from `high`, and `gradle/actions/dependency-submission` on `main`; only the submission has `contents: write`.
- [ ] Job `ci-gate`, named `CI gate`, runs `if: always()` and fails if a required job failed or was cancelled; `skipped` is accepted only for `pr-title` and `dependencies` outside pull requests.
- [ ] The ruleset forbids deletion and force push, requires linear history, a pull request with 0 approvals and resolved threads, squash only, `CI gate` on an up-to-date branch, with no bypass.
- [ ] `CONTRIBUTING.md` no longer marks the CI gate as future.
- [ ] The README shows a CI status badge for `ci.yml` on `main`, linking to its runs.
- [ ] On the pull request, `CI gate` is green and the APK can be downloaded.
- [ ] After merge and with the maintainer's approval, `.github/rulesets/main.json` is applied. An existing ruleset is updated by its id, `gh api repos/tblt-gr/lowcalc/rulesets/<id> --method PUT --input .github/rulesets/main.json`; without one, `POST` to `repos/tblt-gr/lowcalc/rulesets`.
- [ ] A throwaway pull request adding `Color(0xFFFF0000)` in `feature/day` turns `check` and `CI gate` red and cannot be merged; it is then closed and its branch deleted.

## Business invariants

- Nothing reaches `main` without a green `CI gate`.
- A pull request from anyone cannot obtain write permissions.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
