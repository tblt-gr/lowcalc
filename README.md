# LowCalc

An Android app to track calories and nutrition: see at a glance whether the day fits the goal, and adjust it in a few gestures.

## Status

Early development: there is no installable version yet, and the project checks and CI are still being set up ([sprint 1 progress](https://github.com/tblt-gr/lowcalc/milestone/1)).

## Scope of version 1

- A day view: calories, macros, salt, free sugar and fibre against the day's goal, with meals planned several days ahead.
- Saved meals and meals composed on the spot.
- Foods entered by hand, scanned by barcode or imported from a file.
- Free-form goals computed from body data.
- Light, dark or system theme. Backup and restore to a file.

The interface is in French. Data stays on the phone: no account, no server, no advertising. The only network request is a product lookup on [Open Food Facts](https://world.openfoodfacts.org) after a barcode scan.

LowCalc does not give medical advice.

## Installation

Once a version is released, its APK is attached to it in the GitHub Releases of this repository. To work on the project, see [CONTRIBUTING.md](CONTRIBUTING.md).

## How agents work on this repository

Much of the code is written by AI coding agents inside a written frame, so that the result does not depend on what one session remembers.

- **Rules**: [AGENTS.md](AGENTS.md) is the entry point. Each fact has a single owner document.
- **Tickets**: work is described in [versioned tickets](docs/specs/issues/README.md) with verifiable acceptance criteria, published as issues one sprint at a time.
- **One ticket, one branch, one pull request**, following the [workflow](docs/workflow.md).
- **Checks**: scripts and Gradle tasks must give the same verdict locally and in CI.
- **Review**: every pull request is read against the [review grid](docs/review.md) before it is merged.

There are no custom skill or agent definitions: written rules, scripts and automated checks do the job.

## License

[MIT](LICENSE)
