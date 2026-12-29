---
id: MEAL-002
title: Saved meal list, search, archive and undo
sprint: 2
release: v0.2.0
order: 12
area: meal
depends_on: [DAT-003, UI-004, ARC-002]
---

## Problem and scope

The Repas tab is empty. This ticket lists the saved meals, searches them and archives them with undo.

Files: `feature/meals` (list route, screen, `MealsViewModel`, `strings.xml`, tests, screenshots, `build.gradle.kts`), `app` (`navigation/MealsNavigation.kt` and the app tests that show this tab), `CHANGELOG.md`.

Left out: the composer, hence the plus button and editing (MEAL-003); the archives (SET-001).

## Screen

- Header "Repas". Search field "Chercher un repas", as for foods.
- Row: name; energy in kcal; protein, carbs and fat in grams with their icons, from `List<MealIngredient>.total`, rounded by the domain. A total with no known value shows "–"; a partial total shows no mark.
- Swipe left (TalkBack action "Archiver"): sheet "Archiver « {nom} » ?", "Il disparaît de tes repas. Les journées passées ne changent pas, et tu peux le restaurer depuis Réglages.", "Annuler" and "Archiver"; then "« {nom} » archivé" with "Annuler" for 5 s.
- States: nothing while loading; empty "Aucun repas" / "Compose ton premier repas avec le bouton plus."; no result "Aucun résultat pour « {recherche} »"; "Les repas n’ont pas pu être lus."; "L’opération n’a pas abouti. Réessaie."

## Dependencies

DAT-003 for the stored meals, UI-004 for the components, ARC-002 for the navigation file.

## Acceptance criteria

Tests are written first and fail, with a fake repository. `./gradlew :feature:meals:testDebugUnitTest` runs them.

- [ ] Each state has a test.
- [ ] Two archivings in quick succession, then "Annuler": the second meal only is restored.
- [ ] A swipe on a row inside a pager does not change page.
- [ ] No calculation or `roundToInt()` in the feature.
- [ ] At 200 % on 360 dp nothing is truncated; screenshots in light and dark are reviewed.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- Archiving deletes nothing.
- Unknown is never shown as 0.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
