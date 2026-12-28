# Definition of Done

Every ticket meets these requirements in addition to its own acceptance criteria. A section that does not apply to a change is skipped, not waived.

## Exactness

- Numbers follow [the calculation rules](../docs/calculations.md).
- An unknown value is never shown or computed as zero.
- Each acceptance criterion was checked by running something, not by reading the code.

## Data safety

- A change to the database schema ships a tested migration. No destructive migration.
- A past day is never modified by a change made elsewhere.
- A failed operation leaves the data as it was.

## Architecture

- Module boundaries in [architecture](../docs/architecture.md) are respected.
- No nutrition calculation outside `core/domain`.
- Visual values only in the theme, user-facing text only in resources.

## States and accessibility

- Loading, empty, error and unknown states are handled.
- The accessibility rules in [design](../docs/design.md) are met.

## Tests

- New behaviour has a test that failed before the change.
- Test data is fictional.

## Documentation

- The document that owns a changed fact is updated in the same pull request.
- `CHANGELOG.md` gets an entry for a change a user of the app can notice.

## Quality gates

- The checks listed in [contributing](../CONTRIBUTING.md#checks) pass locally.
- The review has no open Critical or Warning finding ([review grid](../docs/review.md)).
