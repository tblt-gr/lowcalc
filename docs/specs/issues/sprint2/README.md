# Sprint 2: foods and meals (`v0.2.0`)

Goal: keep one's own foods and saved meals, scan a product, import a list, back everything up and restore it, in a release signed with the permanent key.

The sprint is accepted when, on a phone:

- a list of foods is imported from a CSV file;
- a product is scanned;
- a meal is created and its totals are right;
- all of it is restored on a fresh install.

No emulator or end-to-end test in this sprint: they come at the end of the app.

## Order

| Wave | Tickets that can run in parallel | Waits for |
|---|---|---|
| 1 | FOOD-001, UI-004, SCAN-001, QLT-009 | |
| 2 | DAT-002, MEAL-001, ARC-002 | FOOD-001 (not ARC-002) |
| 3 | DAT-003, SCAN-002, FOOD-002 | wave 2 |
| 4 | FOOD-003, MEAL-002, BAK-001 | wave 3 |
| 5 | SCAN-003, SET-001, QLT-004 | wave 4, SCAN-001 |
| 6 | MEAL-003, FOOD-004 | wave 5 |
| 7 | QLT-005 | all the others |

The exact dependencies of each ticket are in the ticket.

## Shared rules

Two tickets of the same wave do not edit the same files. To keep it so:

- Database migrations go one at a time: DAT-002, then DAT-003.
- ARC-002 creates one navigation file per feature in `app`. Later tickets edit the file of their feature only.
- Each screen has its own string resource file, `strings_<screen>.xml`.
- Only ARC-002, SCAN-002 and SCAN-003 add entries to `gradle/libs.versions.toml`.
- A feature opens a screen of another feature through the navigation of `app`, never through a dependency.

`CHANGELOG.md` is the one file that several tickets of a wave edit: each adds its own line under "Unreleased", and the pull request merged second brings its branch up to date first. The same goes for `AGENTS.md`, edited by SCAN-003 and QLT-004 in different sections.

## French texts

The texts of the screens are given in the tickets. In the resources, they use the typographic apostrophe (’), and a non-breaking space (`\u00A0`) before `:`, `?`, `!`, `;` and inside « ». Counted texts are `plurals`.

## Real data

No real data goes into the app before the release signed with the permanent key is installed (QLT-004, QLT-005).

Progress: [milestone `v0.2.0`](https://github.com/tblt-gr/lowcalc/milestone/2).
