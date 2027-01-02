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

LowCalc is being built to show at a glance whether the day fits the goal, and to let you adjust it in a few gestures. An unknown value stays unknown: it is never shown as zero.

## Screenshots

Made-up data, with the interface in French.

<p align="center">
  <img src="feature/foods/src/test/screenshots/foods_light.png" alt="Aliments tab: a search field and a list of foods with their energy, fat, carbs and protein, some values unknown" width="200">
  <img src="feature/foods/src/test/screenshots/food_form_warning_light.png" alt="Food form with a barcode button, the values of a yoghurt and a warning that its energy does not match its macros" width="200">
  <img src="feature/meals/src/test/screenshots/composer_light.png" alt="Meal composer: a breakfast with its nutrient totals and the quantity of each food" width="200">
  <img src="feature/meals/src/test/screenshots/composer_lines_dark.png" alt="Meal composer in the dark theme: quantities with their step buttons, and the buttons that add or scan a food" width="200">
</p>

## Status

Early development. `v0.2.0` keeps your foods and saved meals. It does not track a day yet: the day view and the goals come with the next version.

## Features

In `v0.2.0`:

- **Foods**: typed by hand, with an unknown value kept as unknown.
- **Meals**: saved meals made of your foods, with their totals.
- **Barcode scan**: finds a food you have, or fills a new one from Open Food Facts.
- **CSV import**: brings a list of foods in, after a preview ([file format](docs/food-import.md)).
- **Backup and restore**: everything in one file.
- **Archives**: archived foods and meals can be restored.
- **Themes**: light, dark or system.

Not there yet:

- **Day**: calories, macros, salt, free sugar and fibre against the day's goal, with meals planned several days ahead and meals composed on the spot.
- **Goals**: free-form goals computed from body data.

The interface is in French. LowCalc does not give medical advice.

## Privacy

- **On the device**: your data stays on the phone.
- **One network request**: the lookup of a product on [Open Food Facts](https://world.openfoodfacts.org) after a barcode scan. No personal data is sent.
- **Camera**: only to read a barcode, on the scan screen. The images stay on the phone, and none is kept.
- **No account**: no server, synchronisation or advertising.
- **Backup file**: it is not encrypted, so keep it somewhere safe. Android's automatic backup is off: only the file you export keeps your data if the phone is lost.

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

Android 9 or later is required. Each version is in the [GitHub Releases](https://github.com/tblt-gr/lowcalc/releases) of this repository, as an APK and its SHA-256 file.

1. If you have the `v0.1.0` test version, uninstall it. Nothing is carried over from it.
2. Download both files and [check the APK against its SHA-256](CONTRIBUTING.md#making-a-release).
3. Open the APK on the phone, and allow the installation when Android asks.

From `v0.2.0` on, releases are signed with one permanent key, so a new version installs over the one before and keeps your data. The release job refuses to sign with any other [certificate](config/release-certificate.sha256).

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
