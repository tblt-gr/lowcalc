# Review

Read the diff against the ticket first: does it do what was asked, all of it, and nothing else? Then go through the grid.

## Severity

| Level | Meaning | Merge |
|---|---|---|
| Critical | Wrong figure, data loss or leak, secret committed, crash, broken acceptance criterion | blocked |
| Warning | Broken project rule, missing test or state, accessibility failure, likely bug | blocked |
| Suggestion | Readability or simplification that can wait | allowed |

Each finding gives the file and line, the problem, the level and a proposed fix.

## Grid

**Calculations**
- Results match [calculations](calculations.md), including bounds and rounding order.
- Unknown stays unknown. No calculation outside `core/domain`.

**Data**
- One action, one transaction. Concurrent writes do not overwrite each other.
- Migrations are tested and not destructive. Past days are untouched.
- Failures leave data intact.

**Boundaries**
- [Module dependencies](architecture.md#modules) respected. Nothing made public without need.
- No new network access or permission.

**States**
- Loading, empty, error and unknown are handled.
- Rotation, process death and going to the background keep what the user expects.

**Accessibility**
- [The accessibility rules](design.md#states-and-accessibility) are met and tested where possible.

**Style**
- [Code conventions](../CONTRIBUTING.md#kotlin-and-compose) and [design rules](design.md) followed.
- No hard-coded colour, dimension or text. No dead code, no duplicated fact.
- Versioned text is in English, data is fictional.
