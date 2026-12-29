---
id: SET-001
title: Export, restore and archives in the settings
sprint: 2
release: v0.2.0
order: 15
area: settings
depends_on: [BAK-001, ARC-002]
---

## Problem and scope

Backup exists without a screen, and archived items cannot be brought back.

Files: `feature/settings` (screen, view models, `strings_data.xml`, `strings_archives.xml`, `build.gradle.kts`, tests, screenshots), `app/.../navigation/SettingsNavigation.kt` (route `settings/archives`), the app tests and screenshots of Réglages, `CHANGELOG.md`.

Left out: CSV import (FOOD-004), goals, body data and meal schema.

## Settings screen

Below the theme, a section "Données", rows of at least 48 dp:

- "Exporter une sauvegarde", "Un fichier à garder où tu veux, non chiffré".
- "Restaurer une sauvegarde", "Remplace les données actuelles".
- "Archives", "Repas et aliments à restaurer".

Then, above the version: "Les produits scannés viennent d’Open Food Facts (openfoodfacts.org), base sous licence ODbL."

**Export**: sheet "Exporter une sauvegarde", "Le fichier n’est pas chiffré : garde-le dans un endroit sûr.", "Annuler" / "Exporter"; then the system file picker (`ACTION_CREATE_DOCUMENT`, `application/json`, `lowcalc-AAAA-MM-JJ.json`). "Sauvegarde enregistrée." or "La sauvegarde n’a pas pu être enregistrée."

**Restore**: the system picker (`ACTION_OPEN_DOCUMENT`), then `read`:

- Valid: sheet "Restaurer cette sauvegarde ?", "Du {date} : {n} aliments, {m} repas. Toutes tes données actuelles seront remplacées.", "Annuler" / "Restaurer".
- `TooRecent`: "Cette sauvegarde vient d’une version plus récente de LowCalc. Mets l’application à jour pour la restaurer."
- `Invalid` or unreadable: "Ce fichier n’est pas une sauvegarde LowCalc lisible. Tes données n’ont pas changé."
- After restoring: "Données restaurées." or "La restauration a échoué. Tes données n’ont pas changé."

While reading or writing, the row shows progress and a second start is impossible. A cancelled picker does nothing.

**Archives** screen: title "Archives", back button "Retour", sections "Aliments" and "Repas" (a section without item is absent), each row with the name and "Restaurer" (TalkBack: "Restaurer {nom}"). Empty: "Aucune archive" / "Ce que tu archives apparaît ici." Failure: "La restauration a échoué."

## Dependencies

BAK-001 for `BackupRepository`, ARC-002 for the route.

## Acceptance criteria

Tests are written first and fail, with fake repositories. `./gradlew :feature:settings:testDebugUnitTest` runs them.

- [ ] Each message above has a test; nothing is restored without the confirmation.
- [ ] A rotation during the picker or the confirmation loses neither.
- [ ] An archived food and meal are listed, restored, and leave the list.
- [ ] At 200 % on 360 dp nothing is truncated; screenshots in light and dark are reviewed.
- [ ] No storage permission is added.
- [ ] On a phone: export, change the data, restore: the data is that of the file; a text file picked instead is refused.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- A failed restore leaves the data intact.
- The export screen says that the file is not encrypted.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
