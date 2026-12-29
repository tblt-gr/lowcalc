---
id: BAK-001
title: Versioned backup, validation and restore
sprint: 2
release: v0.2.0
order: 13
area: backup
depends_on: [DAT-003, SCAN-002]
---

## Problem and scope

The data exists on one phone only. This ticket writes it all to a JSON file and reads it back.

Files: `core/domain` (`backup/`), `core/data` (`backup/`, `di/BackupModule.kt`, a DAO for the restore, tests, `src/test/resources/backups/`), `docs/backup-format.md`, `docs/architecture.md`, `AGENTS.md` (the new document).

Interface, under `io.github.tbltgr.lowcalc.core.domain.backup`:

```kotlin
data class BackupSummary(val createdAt: Instant, val appVersion: String, val foodCount: Int,
    val mealCount: Int, val hasBodyData: Boolean)
interface Backup { val summary: BackupSummary } // a file read and found valid
sealed interface BackupCheck {
    data class Valid(val backup: Backup) : BackupCheck
    data object TooRecent : BackupCheck
    data object Invalid : BackupCheck
}
interface BackupRepository {
    suspend fun export(output: OutputStream)
    suspend fun read(input: InputStream): BackupCheck // writes nothing
    suspend fun restore(backup: Backup)
}
```

## Format, version 1

UTF-8 JSON, documented field by field in `docs/backup-format.md`:

```json
{ "format": "lowcalc-backup", "version": 1, "appVersion": "0.2.0", "createdAt": "2027-01-05T09:00:00Z",
  "profile": { "weightKg": null, "bodyFat": null, "targetBodyFat": null, "activity": null,
               "themeMode": "SYSTEM" },
  "foods": [ { "id": 1, "name": "Flocons", "base": "G100", "barcode": null,
               "nutrients": { "energy": 370.0, "protein": 13.0 }, "origin": "MANUAL",
               "createdAt": "2027-01-01T08:00:00Z", "updatedAt": "2027-01-01T08:00:00Z",
               "archivedAt": null } ],
  "meals": [ { "id": 1, "name": "Porridge", "createdAt": "2027-01-02T08:00:00Z",
               "updatedAt": "2027-01-02T08:00:00Z", "archivedAt": null,
               "items": [ { "foodId": 1, "quantity": 80.0 } ] } ] }
```

- An unknown nutrient has no key. Ids are kept by the restore. Items are in order.
- Any change to the content of the file raises `version`. Every later app reads version 1.
- A `version` above that of the app is `TooRecent`.
- `Invalid`: not JSON or truncated; another `format`; a missing or unknown field; a value the app could not have written (blank name, negative or non-finite number, limits or free sugar rule of FOOD-001, unknown base, origin or theme, body data out of bounds, duplicate id or barcode, an item whose food is absent, a quantity of 0, a meal without item or with an incomplete food); a file over 20 MB. A later version never rejects a value that a released one could write.
- `restore` replaces profile, foods and meals in one transaction. Any failure leaves the data as it was.
- The file is not encrypted.

Left out: the screens (SET-001), automatic backups, merging with the current data.

## Dependencies

DAT-003 for all the tables. SCAN-002 declares kotlinx.serialization, reused here.

## Acceptance criteria

Tests are written first and fail. `./gradlew :core:data:testDebugUnitTest` runs them.

- [ ] Export, restore into an empty database, export again: the two files differ only by `createdAt`. Archived items, barcodes, unknown values, zeros, accents and the theme are kept.
- [ ] `backups/v0.2.0-full.json` and `v0.2.0-empty.json`, made up, are read and restored; a test pins their SHA-256, and no later ticket edits them. Exporting the data of the full one gives its content.
- [ ] A file cut at any of several places, and one per rule of `Invalid`, gives `Invalid` and leaves the database unchanged; `version` 2 gives `TooRecent`.
- [ ] A restore made to fail half-way (a trigger refusing an insert) leaves every row as before.
- [ ] Restoring over other data leaves nothing of it.
- [ ] A food used in a meal keeps its base after restore, and `isBaseLocked` is true for it.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- Nothing is written before the whole file is validated.
- An interrupted or failed restore leaves the data intact.
- A backup of `v0.2.0` stays readable by every later version.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
