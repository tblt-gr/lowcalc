---
id: FOOD-004
title: Import foods from a CSV file
sprint: 2
release: v0.2.0
order: 18
area: food
depends_on: [DAT-002, FOOD-003, SET-001]
---

## Problem and scope

A list of foods kept elsewhere should not be typed again. The app reads a CSV file, shows what it would add, then adds it.

Files: `core/domain` (`importing/`), `core/data` (`import/`, `di/ImportModule.kt`), `feature/settings` (screen, view model, `strings_import.xml`, the settings screen, tests, screenshots), `app/.../navigation/SettingsNavigation.kt` (route `settings/import`), `docs/food-import.md`, `AGENTS.md` (the new document), `CHANGELOG.md`.

Interface, under `io.github.tbltgr.lowcalc.core.domain.importing`:

```kotlin
fun parseFoodCsv(content: ByteArray): CsvResult // rows and rejected lines, or a reason for the file
fun planImport(rows: List<CsvRow>, existing: List<Food>): ImportPlan
interface FoodImporter { suspend fun import(drafts: List<FoodDraft>) } // one transaction
```

`existing` holds active and archived foods. The types of `CsvResult`, `CsvRow` and `ImportPlan` are free.

## File

UTF-8, with or without BOM; line ends LF or CRLF; separator `;` or `,`, found from the header line; fields may be quoted, with `""` for a quote and separators or line breaks inside; lines that are empty or hold separators only are ignored. First line: column names, in any order, trimmed, case ignored. A column with no name and no value is ignored.

`nom;base;energie_kcal;proteines_g;glucides_g;lipides_g;fibres_g;sel_g;sucre_g;sucre_libre_g;code_barres`

`nom` and `base` are required columns; an absent column is unknown for every line. An unknown column name refuses the file. `base` is `100g`, `100ml` or `piece` (or `pièce`), never guessed. Numbers take a comma or a point. An empty cell is unknown. At most 5 MB and 5,000 lines.

A line is rejected, with its number and reason: wrong number of cells, blank name, unknown base, unreadable or negative number, a limit or the free sugar rule of FOOD-001, a bad barcode, a barcode already used by a food or an earlier line.

- Duplicate: a normalised name equal to that of an existing food, archived or not, or of an earlier line. Skipped unless the user includes duplicates.
- "À compléter": imported without energy or a macro. Kept, marked in the list (FOOD-002), and not usable in a meal until completed.
- Imported foods have origin `IMPORT`. No existing food is changed.

## Screen

"Importer des aliments" (row in "Données", "Depuis un fichier CSV"), then the system picker. The preview shows counts and the lines concerned: "Nouveaux", "Doublons", "Énergie incohérente" (`energyMismatch`, imported anyway), "À compléter", "Lignes refusées" ("Ligne {n} : {raison}"). Switch "Importer aussi les doublons", off. Button "Importer {n} aliments", disabled at 0; "Annuler". Result "{n} aliments importés." or "L’import a échoué. Aucun aliment n’a été ajouté."

File refusals: "Ce fichier n’est pas en UTF-8.", "La colonne « {nom} » n’est pas reconnue.", "Les colonnes « nom » et « base » sont obligatoires.", "Ce fichier est trop gros.", "Ce fichier n’est pas un CSV lisible."

## Dependencies

DAT-002 for the table, FOOD-003 to complete a food, SET-001 for the "Données" section.

## Acceptance criteria

The tests use made-up files in the test resources.

- [ ] Parsing: both separators, decimal comma, quotes, accents, BOM, CRLF, empty and separator-only lines, spaced and capitalised column names, a nameless empty column, a Windows-1252 file refused (`./gradlew :core:domain:test`).
- [ ] An empty cell or absent column stays unknown; "0" is 0.
- [ ] Each rejection reason and the duplicate rules have a test.
- [ ] Nothing is written before "Importer"; a failure half-way adds nothing (`./gradlew :core:data:testDebugUnitTest`).
- [ ] Importing the same file twice adds nothing the second time.
- [ ] `docs/food-import.md` documents the columns with a made-up example that a test imports.
- [ ] On a phone: a file exported by a spreadsheet is previewed and imported.

## Business invariants

- An empty cell is unknown, never 0.
- One import is one transaction and changes no existing food.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
