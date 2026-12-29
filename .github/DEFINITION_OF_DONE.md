# Definition of Done

Every ticket meets these requirements in addition to its own acceptance criteria. A section that does not apply to a change is skipped, not waived. The rules under [Never violate](../AGENTS.md#never-violate) always apply and are not repeated here.

## Exactness

- Numbers follow [the calculation rules](../docs/calculations.md).
- Each acceptance criterion was checked by running something, not by reading the code.

## Data safety

- A change to the database schema ships a tested migration.
- A past day is never modified by a change made elsewhere.
- A failed operation leaves the data as it was.

## States and accessibility

- Loading, empty, error and unknown states are handled.
- The accessibility rules in [design](../docs/design.md) are met, and tested where possible.

## Tests

- New behaviour has a test that failed before the change.

## Documentation

- The document that owns a changed fact is updated in the same pull request.
- `CHANGELOG.md` gets an entry for a change a user of the app can notice.

## Quality gates

- The checks listed in [contributing](../CONTRIBUTING.md#checks) pass locally.
- The review has no open Critical or Warning finding ([review grid](../docs/review.md)).
