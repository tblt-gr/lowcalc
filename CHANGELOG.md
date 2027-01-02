# Changelog

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org).

## [Unreleased]

## [0.2.0] - 2027-01-02

Foods and saved meals, for Android 9 or later, with the interface in French. The day view and the goals are not there yet: the Journée tab is still empty.

**If you have 0.1.0, uninstall it.** It was a test version, and 0.2.0 is a separate app that does not update it. Nothing is carried over from it.

### Added

- Foods: add, edit and search your foods, with their values per 100 g, per 100 ml or per piece. An unknown value stays unknown, and is never counted as zero. The form says what is missing or impossible, and warns when the energy does not match protein, carbs and fat.
- Meals: compose a saved meal from your foods, set each quantity, typed or by steps of 1 and 10, and read the totals as they change. A food used by a saved meal keeps its base (100 g, 100 ml or 1 piece): a copy of it can take another.
- Barcode scan, for a new food or while composing a meal: a food you already have is found, and another product is filled from [Open Food Facts](https://world.openfoodfacts.org) for you to check before saving. Without an answer, you type the values and the barcode stays. The label a shop prints for what it weighs is not kept. On the form of a food you already have, the scan gives it its barcode.
- Import of foods from a [CSV file](https://github.com/tblt-gr/lowcalc/blob/v0.2.0/docs/food-import.md): before anything is added, a preview shows what is new, what you already have and what is refused, with the line and the reason.
- Backup: Réglages saves all your data to one file and restores it, after a confirmation that shows its date and what it holds. **The file is not encrypted**: keep it somewhere safe.
- Archives: swipe a food or a meal left to archive it, after a confirmation, with a few seconds to undo. Archived items are restored from Réglages.

### Changed

- Releases are now signed with a permanent key: later versions install over this one and keep your data.

## [0.1.0] - 2026-12-29

First test version, for Android 9 or later, with the interface in French. Nothing can be tracked yet.

### Added

- App icon, with a version for themed icons.
- Four tabs, reached by tapping or swiping: Journée, Repas, Aliments and Réglages. The first three are still empty.
- Theme choice in Réglages (device, light or dark), kept between launches. A theme that cannot be saved is reported.
- App version shown in Réglages.
- A plain message, in place of the app, when the stored data cannot be read.

### For contributors

- Multi-module Android project: Kotlin, Jetpack Compose, Room and Hilt.
- Nutrition targets and totals in `core/domain`, where an unknown value is never counted as zero.
- Local database with its exported schema, and storage of the profile and theme.
- Theme, shared components and screenshot tests.
- Source checks, git hooks, a CI gate on pull requests and a release job.
- Documentation, contribution rules, issue templates and sprint 1 tickets.

[Unreleased]: https://github.com/tblt-gr/lowcalc/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/tblt-gr/lowcalc/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/tblt-gr/lowcalc/releases/tag/v0.1.0
