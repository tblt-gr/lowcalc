# Architecture

## Platform

Android only, `minSdk` 28, `compileSdk` and `targetSdk` 37, JDK 21. Application id and root package: `io.github.tbltgr.lowcalc`, with the `.debug` suffix on debug builds. Why this stack: [ADR 0001](adr/0001-native-android-stack.md).

## Modules

| Module | Content | May depend on |
|---|---|---|
| `app` | Activity, navigation, dependency injection | every module |
| `core/domain` | Pure Kotlin: models, calculations, repository contracts | nothing |
| `core/data` | Room, Open Food Facts, backup, import | `core/domain` |
| `core/designsystem` | Theme, icons, shared components | nothing |
| `feature/day` | Day view, meal picker | `core/domain`, `core/designsystem` |
| `feature/meals` | Meals, meal composer | `core/domain`, `core/designsystem` |
| `feature/foods` | Foods, food form, scan | `core/domain`, `core/designsystem` |
| `feature/settings` | Settings, goals, body data, meal schema, data | `core/domain`, `core/designsystem` |

A feature never depends on another feature or on `core/data`. Where one screen opens a screen of another feature, `app` wires the navigation. `core/domain` has no Android dependency. The repository checks must enforce these boundaries.

## Screen flow

- A screen is a route that connects the `ViewModel`, and a stateless composable that can be previewed.
- One immutable state object per screen, exposed as a Kotlin flow. Events go back as function calls.
- All nutrition calculation comes from `core/domain`, never from a composable or a `ViewModel`.
- The four tabs, a `HorizontalPager` and its bottom bar, are one `navigation-compose` destination. A sub-screen is another one above them, without the bar, with a string route that starts with the name of its tab (`foods/`). It keeps clear of the system bars itself.
- Routes are declared in [app/.../navigation](../app/src/main/kotlin/io/github/tbltgr/lowcalc/navigation), one file per tab, each destination with `NavGraphBuilder.screen(navController, route, arguments)`: its screen takes touches only while it is the current one. A sub-screen is opened with `NavHostController.open(route)`, which stacks the same route once, and closed with `NavHostController.close(entry)`, which closes it once. After a screen changes, touches are ignored for a double tap or the fade, whichever is longer. Features take lambdas and do not know the library.

Code conventions are in [CONTRIBUTING.md](../CONTRIBUTING.md#kotlin-and-compose).

## Libraries

Compose, Room 3 with KSP, Hilt, Coroutines, kotlinx.serialization, OkHttp, and CameraX with zxing-cpp for barcodes ([ADR 0003](adr/0003-barcode-scanner.md)). Tabs are a `HorizontalPager`, sub-screens are reached with `navigation-compose`. Stable versions only, all declared in `gradle/libs.versions.toml`.

## Network and privacy

No server, account or synchronisation. The only network access is the lookup of one product on Open Food Facts after a scan, with the `User-Agent` `LowCalc/<version>`. No personal data is sent. Android automatic backup is disabled.

The camera is used to read the barcode of a product, while the scan screen is up and nowhere else. Its images are read on the phone, and none is stored or sent. The app installs and works without a camera: foods can be typed by hand.

## Data

Everything is stored in one Room database, profile and preferences included, so that a backup holds everything. A table or a column is added with a migration.

The database is `lowcalc.db`, opened with the SQLite bundled in the app ([ADR 0002](adr/0002-bundled-sqlite.md)). It uses a write-ahead log on one connection, with `synchronous = FULL` so that a power cut does not lose the last writes. A damaged file makes reads and writes fail and is kept as it is.

Schemas are exported to `core/data/schemas`. The build rewrites the file of the current version when an entity changes, so `SchemaTest` pins the content of each version and `scripts/check.sh` compares the folder with git.

| Table | Content |
|---|---|
| `food` | Name, normalised name, base (`G100`, `ML100`, `PIECE`), unique or null barcode, 8 nutrients (null means unknown), origin (`MANUAL`, `IMPORT`, `OFF`), dates, `archived_at` |
| `saved_meal`, `saved_meal_item` | Name, normalised name, dates, `archived_at`; food, quantity, order |
| `schema_slot` | Name, unique normalised name, order, default meal or null |
| `goal` | Name, order, energy adjustment, coefficients, `archived_at`; its id is not given again |
| `profile` (one row) | Weight, body fat rates, activity, followed goal or null, theme |
| `day` | Date (key), goal name, energy rule and targets, **copied** |
| `day_slot` | Date, name, normalised name (unique in its day), order, `added` (a slot that did not come from the schema), meal name or null, source meal or null |
| `day_item` | Slot, order, name, quantity, base and nutrients (null means unknown) **copied**, source food or null |

Deleting a day deletes its slots and their items. Deleting a goal, a saved meal or a food keeps the rows of `profile`, the schema and the days that referred to it, with a null link.

About 12,000 `day_item` rows a year, a few megabytes: nothing is purged.

### Invariants

- A day is a copy. Editing or archiving a food, a meal or the schema changes no existing day.
- A food used by a saved meal, archived or not, keeps its base and stays complete, and the database refuses to delete it.
- A day is stored once it has been opened on that date or edited. A future day shows a preview built from the schema and writes nothing. A past day with no row shows as "Non suivi" and is left out of statistics. Filling it creates the schema slots without their default meals, with the targets of the goal followed now.
- Changing the followed goal, its settings or the body data updates the targets of today and of existing future days, never of past days.
- One user action is one transaction, including an addition to several days.
- Dates are `LocalDate` values in the phone's time zone. If midnight passes while the app is open, returning to the foreground shows the new day.
- The Room schema is exported and versioned, with one tested migration per change. Never a destructive migration.
- Archived items are hidden from lists and search, and can be restored. Version 1 has no permanent deletion.

### Backup and restore

A JSON file with a format version, written through the Android file picker. Restore validates the whole file, shows what it contains, asks for confirmation, then replaces the data in one transaction; any failure leaves the data intact. A file newer than the app is refused with an explanation. The file is not encrypted and the export screen says so. The format, and what a reader accepts, are in [backup-format.md](backup-format.md).

### Food import

UTF-8 CSV, one food per line, documented columns, empty cell means unknown. A preview (new foods, duplicates by normalised name, inconsistent energy values, rejected lines) is shown before anything is written. Duplicates are skipped by default. A food imported without energy or a macro is marked as incomplete and cannot be added to a meal until completed. The file is described in [food-import.md](food-import.md).
