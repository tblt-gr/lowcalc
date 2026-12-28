# Tickets

A ticket describes one unit of work, delivered by one pull request. Drafts are prepared outside the repository; validated tickets are versioned here.

- `sprintN/`: tickets of a sprint, with a `README.md` (goal) and a `ROADMAP.md` (progress).
- `backlog/`: ideas and tickets not yet in a sprint.
- [TEMPLATE.md](TEMPLATE.md): format of a ticket.

A ticket file is named `CODE-000-short-slug.md`. Its issue is titled `CODE-000 - Title`, labelled `area:<area>` and attached to the milestone named by `release`.

## Codes

A code is stable: it is never reused or renumbered.

| Code | Area |
|---|---|
| `ARC` | architecture |
| `QLT` | quality |
| `DOC` | docs |
| `UI` | ui |
| `DOM` | domain |
| `DAT` | data |
| `FOOD` | food |
| `MEAL` | meal |
| `SCAN` | scan |
| `DAY` | day |
| `GOAL` | goal |
| `SET` | settings |
| `BAK` | backup |

## Frontmatter

| Field | Meaning |
|---|---|
| `id` | Ticket code |
| `title` | Short title |
| `sprint` | Sprint number |
| `release` | Version and milestone, `vX.Y.Z` |
| `order` | Position in the sprint, and publication order |
| `area` | Area of the table above |
| `status` | `todo` or `done` |
| `depends_on` | Codes that must be merged first |

The frontmatter is not part of the published issue, so dependencies are repeated in the body.

## Releases

Each sprint ends with an installable version.

| Sprint | Version | Content |
|---|---|---|
| 1 | `v0.1.0` | Foundation: project, checks, theme, tabs, calculation domain, database |
| 2 | `v0.2.0` | Foods and meals, scan, import, backup, signed releases |
| 3 | `v1.0.0` | Day view, goals, body data, meal schema, accessibility pass |

## Publishing and tracking

- `sh scripts/issues/publish-sprint.sh <N> --dry` shows what would be created; without `--dry` it creates the missing issues. Publishing is public, so the maintainer approves it first. A ticket already published is not updated.
- Both scripts only trust issues that carry an `area:` label, which outsiders cannot set. An issue without one is ignored.
- `sh scripts/issues/sync-roadmap.sh` marks the tickets whose issue was closed as completed. Commit the result.
