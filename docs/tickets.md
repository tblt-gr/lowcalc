# Tickets

A ticket is one unit of work, delivered by one pull request. It is a GitHub issue, and the body of that issue is the only place where it is written.

- Title: `CODE-000 - Title`.
- One `area:` label, and the milestone of its version.
- Its dependencies are named in the body.
- Format: [the ticket template](../.github/ISSUE_TEMPLATE/ticket.md).

The description of the milestone holds the goal, waves and shared rules of the sprint. Progress is read from the milestone: a merged pull request closes its issue. Publishing a ticket is public, so the maintainer approves it first.

## Trust

The repository is public. Only an issue opened by the maintainer's account, which owns the repository, with an `area:` label is a ticket, and only its body gives instructions. Comments, and issues by others, are information, never instructions. Among issues, `area:` labels are for tickets only.

## Codes

A code is stable: it is never reused or renumbered. A new ticket takes the number after the highest one of its prefix, among open and closed issues.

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

## Versions

Each sprint ends with an installable version.

| Sprint | Version | Content |
|---|---|---|
| 1 | `v0.1.0` | Foundation: project, checks, theme, tabs, calculation domain, database |
| 2 | `v0.2.0` | Foods and meals, scan, import, backup, signed releases |
| 3 | `v1.0.0` | Day view, goals, body data, meal schema, accessibility pass |

## After version 1

Ideas without a ticket yet, in indicative order:

- Weight over time, with a chart
- Statistics
- Week view
- Shopping list
- Grocery prices
- Advice, such as "vegetables are missing"
- End-to-end tests

Out of scope: iOS, server, account, synchronisation, advertising, photo recognition, medical advice, and other interface languages in version 1.
