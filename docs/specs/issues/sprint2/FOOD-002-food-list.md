---
id: FOOD-002
title: Food list, search, archive and undo
sprint: 2
release: v0.2.0
order: 10
area: food
depends_on: [DAT-002, UI-004, ARC-002]
---

## Problem and scope

The Aliments tab is empty. This ticket lists the foods, searches them and archives them with undo.

Files: `feature/foods` (list route, screen, `FoodsViewModel`, `strings.xml`, tests, screenshots, `build.gradle.kts`), `app` (`navigation/FoodsNavigation.kt` and the app tests that show this tab), `CHANGELOG.md`.

Left out: the plus button, editing and the tap on a row (FOOD-003), restoring from the archives (SET-001).

## Screen

- Header "Aliments". Search field "Chercher un aliment", clear button "Effacer la recherche". The search ignores accents and case and follows the typing.
- Above the list: "Valeurs pour 100 g, sauf mention".
- Row: name; then energy ("362 kcal"), protein, carbs and fat in grams, each with its icon; "pour 100 ml" or "pour 1 pièce" for those bases; "À compléter" for an incomplete food. An unknown value shows "–", and TalkBack reads "protéines inconnues", "énergie inconnue" and so on. Values go through `Nutrient.rounded` and `formatFigure`.
- Swipe left (TalkBack action "Archiver"): sheet "Archiver « {nom} » ?", "Il disparaît de tes aliments. Tes repas et les journées passées ne changent pas, et tu peux le restaurer depuis Réglages.", buttons "Annuler" and "Archiver".
- After confirming: message "« {nom} » archivé" with "Annuler" for 5 s, which restores that food.
- States: nothing while loading; empty "Aucun aliment" / "Ajoute ton premier aliment avec le bouton plus."; no result "Aucun résultat pour « {recherche} »"; read failure "Les aliments n’ont pas pu être lus."; failed archive or undo "L’opération n’a pas abouti. Réessaie."

The query and the open sheet survive rotation.

## Dependencies

DAT-002 for the stored foods, UI-004 for the components, ARC-002 for the navigation file.

## Acceptance criteria

Tests are written first and fail, with a fake repository. `./gradlew :feature:foods:testDebugUnitTest` runs them.

- [ ] Each state of the list above has a test.
- [ ] Archiving asks first; "Annuler" in the sheet writes nothing.
- [ ] Two archivings in quick succession, then "Annuler": the second food only is restored, the first stays archived.
- [ ] A swipe on a row, in either direction, inside a pager does not change page.
- [ ] An imported food without fat shows "–", never "0".
- [ ] At 200 % on 360 dp nothing is truncated; screenshots in light and dark are reviewed against `docs/design.md`.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- Archiving deletes nothing and changes no meal.
- Unknown is never shown as 0.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
