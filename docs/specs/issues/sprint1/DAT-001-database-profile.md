---
id: DAT-001
title: Room database and profile storage
sprint: 1
release: v0.1.0
order: 8
area: data
depends_on: [DOM-001]
---

## Problem and scope

The theme choice and body data must be stored. This ticket creates the database with its `profile` table only, its exported schema and the profile repository.

Files: `core/domain` (`settings/`), `core/data` (database, repository, injection, `schemas/`, tests), `docs/architecture.md`.

Interface:

```kotlin
enum class ThemeMode { SYSTEM, LIGHT, DARK }
interface ProfileRepository {
    val themeMode: Flow<ThemeMode>
    val body: Flow<BodyProfile?>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setBody(body: BodyProfile)
}
```

Table `profile`, one row `id = 1`: nullable `REAL` columns `weight_kg`, `body_fat`, `target_body_fat`, `activity`; `theme_mode` `TEXT`, not null, default `SYSTEM`. File `lowcalc.db`, version 1.

## Dependencies

DOM-001, for `BodyProfile`.

## Acceptance criteria

- [ ] `RoomProfileRepositoryTest` (Robolectric, in-memory database, Turbine) was written first and failed. On an empty database `themeMode` emits `SYSTEM` and `body` emits `null`; `setThemeMode(DARK)` emits `DARK`.
- [ ] `setBody` keeps the theme and `setThemeMode` keeps the body; 50 of each launched in parallel leave the last value of both.
- [ ] A theme value `"SEPIA"` written in SQL reads as `SYSTEM`; an incomplete body reads as `null`.
- [ ] `SchemaTest` uses `MigrationTestHelper` of `room3-testing`: `core/data/schemas/.../1.json` exists and a database created from it opens with Room.
- [ ] Room 3 (`androidx.room3`) with KSP and its Gradle plugin exports the schema to `core/data/schemas`, which is committed.
- [ ] The driver is `BundledSQLiteDriver`, and an ADR records why. A damaged database file makes reads fail and is not deleted or emptied. Commits are written with `synchronous = FULL`.
- [ ] Each write is one transaction that inserts the default row if absent, then updates only its own columns.
- [ ] `./gradlew :core:data:testDebugUnitTest` and `sh scripts/check.sh` pass.

## Business invariants

- Two concurrent writes of the profile never overwrite each other.
- `fallbackToDestructiveMigration` is forbidden.
- Room entities never leave `core/data`.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
