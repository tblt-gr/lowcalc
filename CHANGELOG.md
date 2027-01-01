# Changelog

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org).

## [Unreleased]

### Added

- Aliments tab: the list of your foods with their values, a search that ignores accents and case, and archiving by swiping a food left, with a few seconds to undo.
- The Repas tab lists the saved meals with their energy, protein, carbs and fat, and searches them by name. A swipe to the left archives a meal after a confirmation, with 5 seconds to undo.
- Compose a saved meal with the plus button of the Repas tab, or change one with a tap or a swipe right: add foods from a searchable list or by scanning a barcode, set each quantity in its field or by steps, and read the totals as they change. A value that is not known is never counted as zero.
- Food form: add a food with the plus button, or edit one with a tap or a swipe right. It keeps what you type, asks before dropping your changes, says what is missing or impossible, warns when the energy does not match the macros, and archives the food, with the same undo.
- Scan a barcode from the new food form: a food you already have opens; another is filled from Open Food Facts, for you to check before saving. Without an answer you type the values, and the barcode stays. The label a shop prints for what it weighs is not kept. On the form of a stored food, the scan gives it its barcode.
- A food used by a saved meal keeps its base (100 g, 100 ml or 1 piece); a copy of it can take another.
- Réglages saves all your data to a file, which is not encrypted, and restores such a file after a confirmation that shows its date and what it holds.
- Réglages, Archives: the archived foods and meals, each one restored with one tap.
- Réglages imports foods from a [CSV file](docs/food-import.md): a preview shows what is new, what you already have and what is refused, with the reason and the line, before anything is added.
- Réglages credits Open Food Facts, where the scanned products come from.

### Changed

- While the keyboard is up, the bottom bar stays under it, which leaves the screen more room.
- Releases are now signed with a permanent key: from 0.2.0 on, each version installs over the one before and keeps its data.
- 0.2.0 does not update the 0.1.0 test version, which is a separate app: uninstall 0.1.0. Nothing is carried over from it.
- The test build of a pull request is named "LowCalc test", to tell it from a release.

### Fixed

- A failed export warns when an earlier backup may have been damaged, and keeps the file for inspection.
- Foods and meals can still be created and backed up after restoring a file with IDs at the format’s limit.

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
