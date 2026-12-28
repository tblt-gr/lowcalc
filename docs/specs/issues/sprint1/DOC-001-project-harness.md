---
id: DOC-001
title: Project documentation and sprint tickets
sprint: 1
release: v0.1.0
order: 1
area: docs
status: todo
depends_on: []
---

## Problem and scope

Work cannot be split and checked without written rules. This ticket delivers the project documentation, the repository settings files, the sprint 1 tickets and the two scripts that publish them and track progress.

Files: the Markdown documents, `.gitignore`, `.gitattributes`, `.editorconfig`, `.github/` (except `workflows/` and `rulesets/`), `scripts/issues/`, `scripts/tests/issues-test.sh`, `docs/specs/issues/`. No Gradle, Kotlin or git hook.

## Dependencies

None.

## Acceptance criteria

- [ ] `.gitignore` excludes private files, signing keys except `config/debug.keystore`, local configuration and build output; `git status` shows none of them.
- [ ] `AGENTS.md` has at most 120 lines and the sections Commands, Where the knowledge lives, Never violate, Agent workflow and Traps; its alias symlink points to it.
- [ ] Each fact has one owner document; other documents link to it, and every relative link resolves.
- [ ] A command that does not exist yet names the ticket that adds it.
- [ ] `sh scripts/tests/issues-test.sh` passes, with a fake `gh` and no access to GitHub.
- [ ] The tests show that a dry run lists 10 titles and writes nothing, an existing issue is not created again, publishing twice creates nothing the second time, issue bodies have no frontmatter, the roadmap marks only the completed ticket, and an issue without an `area:` label neither blocks publishing nor completes a ticket.
- [ ] `sh scripts/issues/publish-sprint.sh 1 --dry` lists the 10 tickets of this sprint.
- [ ] After merge and with the maintainer's approval, publishing creates 10 issues in milestone `v0.1.0`.
- [ ] After publishing, the issue of this ticket is closed as completed.

## Business invariants

- Versioned content is in English and uses fictional data only.
- Publishing is public: it is never automatic.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
