# Review

Read the diff against the ticket first: does it do what was asked, all of it, and nothing else? Then check [the Definition of Done](../.github/DEFINITION_OF_DONE.md), the rules under [Never violate](../AGENTS.md#never-violate), and the grid, which adds what they do not say.

## Severity

| Level | Meaning | Merge |
|---|---|---|
| Critical | Wrong figure, data loss or leak, secret committed, crash, broken acceptance criterion | blocked |
| Warning | Broken project rule, missing test or state, accessibility failure, likely bug | blocked |
| Suggestion | Readability or simplification that can wait | allowed |

Each finding gives the file and line, the problem, the level and a proposed fix.

## Grid

**Calculations**
- Bounds and rounding order are those of [calculations](calculations.md).

**Data**
- One action, one transaction. Concurrent writes do not overwrite each other.

**Boundaries**
- Nothing made public without need.
- No new network access or permission.

**States**
- Rotation, process death and going to the background keep what the user expects.

**Style**
- [Code conventions](../CONTRIBUTING.md#kotlin-and-compose) and [design rules](design.md) followed.
- No dead code, no duplicated fact.
