<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/assets/logo-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset=".github/assets/logo-light.svg">
    <img src=".github/assets/logo-light.svg" alt="LowCalc" height="96">
  </picture>
</p>

<h4 align="center">Calorie and nutrition tracking for Android, with the data kept on the phone.</h4>

<p align="center">
  <a href="https://github.com/tblt-gr/lowcalc/actions/workflows/ci.yml?query=branch%3Amain"><img src="https://github.com/tblt-gr/lowcalc/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI status"></a>
  <a href="https://github.com/tblt-gr/lowcalc/releases"><img src="https://img.shields.io/github/v/release/tblt-gr/lowcalc?include_prereleases" alt="Latest release"></a>
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin"></a>
  <a href="https://developer.android.com/compose"><img src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose"></a>
  <a href="https://developer.android.com/about/versions/pie"><img src="https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white" alt="Android 9+"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License"></a>
</p>

<hr>

<p align="center">
  <a href="#screenshots">Screenshots</a> &bull; <a href="#status">Status</a> &bull; <a href="#features">Features</a> &bull; <a href="#privacy">Privacy</a> &bull;
  <a href="#stack">Stack</a> &bull; <a href="#installation">Installation</a> &bull; <a href="#development">Development</a> &bull;
  <a href="#how-agents-work-on-this-repository">Agents</a> &bull; <a href="#documentation">Documentation</a> &bull; <a href="#license">License</a>
</p>

<hr>

LowCalc shows at a glance whether the day fits the goal, and lets you adjust it in a few gestures. An unknown value stays unknown: it is never shown as zero.

## Screenshots

<p align="center">
  <img src="app/src/test/screenshots/day_light.png" alt="Journée tab in the light theme, with nothing tracked yet" width="260">
  <img src="app/src/test/screenshots/settings_dark.png" alt="Réglages tab in the dark theme, with the theme choice" width="260">
</p>

## Status

Early development. `v0.1.0` is a test build with the four tabs and the theme choice: nothing can be tracked yet. Put no real data in it, and uninstall it before installing the next version ([why](CONTRIBUTING.md#releases-and-versions)).

## Features

Planned for version 1:

- **Day**: calories, macros, salt, free sugar and fibre against the day's goal, with meals planned several days ahead.
- **Meals**: saved meals, and meals composed on the spot.
- **Foods**: entered by hand, scanned by barcode or imported from a file.
- **Goals**: free-form goals computed from body data.
- **Themes**: light, dark or system.
- **Backup**: save and restore everything with a file.

The interface is in French. LowCalc does not give medical advice.

## Privacy

- **On the device**: your data stays on the phone.
- **One network request**: the lookup of a product on [Open Food Facts](https://world.openfoodfacts.org) after a barcode scan. No personal data is sent.
- **Camera**: only to read a barcode, on the scan screen. The images stay on the phone, and none is kept.
- **No account**: no server, synchronisation or advertising.
- **Backup file**: it is not encrypted, so keep it somewhere safe.

Details in [architecture](docs/architecture.md#network-and-privacy).

## Stack

| Part | Choice |
|---|---|
| Language | Kotlin |
| Interface | Jetpack Compose |
| Storage | Room (SQLite) |
| Dependency injection | Hilt |

Reasons in [ADR 0001](docs/adr/0001-native-android-stack.md), modules in [architecture](docs/architecture.md).

## Installation

Once a version is released, its APK is attached to it in the [GitHub Releases](https://github.com/tblt-gr/lowcalc/releases) of this repository. Android 9 or later is required.

## Development

Setup, checks, code conventions and releases are in [CONTRIBUTING.md](CONTRIBUTING.md).

## How agents work on this repository

Much of the code is written by AI coding agents inside a written frame, so that the result does not depend on what one session remembers.

- **Rules**: [AGENTS.md](AGENTS.md) is the entry point. Each fact has a single owner document.
- **Tickets**: work is described in [tickets](docs/tickets.md) with verifiable acceptance criteria, written as GitHub issues one sprint at a time.
- **One ticket, one branch, one pull request**, following the [workflow](docs/workflow.md).
- **Checks**: scripts and Gradle tasks must give the same verdict locally and in CI.
- **Review**: every pull request is read against the [review grid](docs/review.md) before it is merged.
- **Orchestration**: how a sprint is handed out to several agents and checked is [written down](docs/orchestration.md) too.

There are no custom skill or agent definitions: written rules, scripts and automated checks do the job.

## Documentation

| Document | Content |
|---|---|
| [Architecture](docs/architecture.md) | Modules, dependencies, data |
| [Calculations](docs/calculations.md) | Formulas and nutrient rules |
| [Design](docs/design.md) | Visual rules, gestures, accessibility |
| [Workflow](docs/workflow.md) | Life of a ticket and merge rule |
| [Orchestration](docs/orchestration.md) | Running a sprint with several agents |
| [Review](docs/review.md) | Review grid |
| [Decisions](docs/adr/README.md) | Architecture decision records |
| [Tickets](docs/tickets.md) | Format, codes, versions, scope |
| [Definition of Done](.github/DEFINITION_OF_DONE.md) | Requirements common to all tickets |

## License

[MIT](LICENSE)
