---
id: DAT-002
title: Food table, repository and migration 1 to 2
sprint: 2
release: v0.2.0
order: 5
area: data
depends_on: [FOOD-001]
---

## Problem and scope

Foods must be stored, searched and archived. This ticket adds the `food` table and implements `FoodRepository`.

Files: `core/data` (`db/`, `RoomFoodRepository`, `di/`, `schemas/`, tests).

Table `food`: `id` (auto-generated, never reused), `name`, `normalized_name` (`normalizeName`), `base` (`G100`, `ML100`, `PIECE`), `barcode` (unique, nullable), eight nullable `REAL` columns (`energy`, `protein`, `carbs`, `fat`, `fiber`, `salt`, `sugar`, `free_sugar`: null is unknown), `origin`, `created_at`, `updated_at`, `archived_at` (milliseconds, the last nullable). Database version 2.

Behaviour:

- `foods(query)` returns the foods not archived whose normalised name contains the normalised query, sorted by normalised name then id. `%` and `_` in a query are ordinary characters.
- `save` trims the name. It returns `BarcodeTaken` with the other food, archived or not, and writes nothing. It refuses with an exception a draft with a problem other than a missing value.
- `save(id, ...)` keeps `createdAt` and `archivedAt`, and sets `updatedAt` from an injected clock.
- `isBaseLocked` answers `false` until DAT-003.

Left out: saved meals (DAT-003), screens, import.

## Dependencies

FOOD-001, for the model and `FoodRepository`.

## Acceptance criteria

Tests are written first and fail. `./gradlew :core:data:testDebugUnitTest` runs them.

- [ ] A version 1 database with a filled profile migrates to 2 with the profile unchanged and an empty `food` table (`MigrationTestHelper`).
- [ ] `SchemaTest` records the fingerprint of `2.json`; that of `1.json` is unchanged. `sh scripts/check.sh` passes, and CI, which starts from nothing, too.
- [ ] A food saved with unknown values reads back with them unknown, and one with 0 reads back 0; in SQL the first are `NULL`.
- [ ] Search finds "Crème" with "creme" and "CRÈME"; "%" finds only names holding it.
- [ ] A second food with the same barcode, the first archived or not, gives `BarcodeTaken` and writes nothing; two foods without barcode are accepted.
- [ ] Archiving removes a food from `foods` and adds it to `archivedFoods`; `restore` does the reverse; both flows emit.
- [ ] A failed write leaves the table as it was.
- [ ] `fallbackToDestructiveMigration` appears nowhere.

## Business invariants

- An unknown value is stored as null, never 0.
- No food is deleted.
- Room entities never leave `core/data`.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
