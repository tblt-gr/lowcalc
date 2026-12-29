---
id: MEAL-003
title: Meal composer
sprint: 2
release: v0.2.0
order: 17
area: meal
depends_on: [MEAL-002, SCAN-003]
---

## Problem and scope

Meals cannot be created. The composer creates and edits a saved meal, with its totals as it changes.

Files: `feature/meals` (composer route, screen, view model, food picker, `strings_composer.xml`, `strings_picker.xml`, the list screen, tests, screenshots), `app/.../navigation/MealsNavigation.kt`, `CHANGELOG.md`.

Navigation: routes `meals/new` and `meals/{id}`. The list gets the plus button ("Créer un repas"), and a tap or a swipe right on a row ("Modifier") opens the composer. "Scanner" opens `SCAN_FOOD_ROUTE` and reads `SCANNED_FOOD_ID_KEY` (SCAN-003).

Left out: meals of a day, composing on the fly (sprint 3).

## Screen

- Title "Nouveau repas" or "Modifier un repas", button "Fermer". Field "Nom du repas".
- Live totals: "Énergie" (kcal), "Protéines", "Glucides", "Lipides", "Sel", "Sucre libre", "Fibres" (g). Salt has one decimal. No known value shows "–".
- One line per ingredient: name, energy, quantity field with its unit ("g", "ml", "pièce"), buttons of one step ("Moins 10 g", "Plus 10 g", "Moins 10 ml", "Moins 1 pièce" and so on; TalkBack adds the name). "Moins" is disabled when it would reach 0.
- A tap on a line shows its values; an unknown one reads "inconnu".
- Swipe left, TalkBack action "Retirer", or the "Retirer" button of an expanded line removes the ingredient.
- While a quantity is empty or invalid, its line and every total show "–".
- Buttons "Aliment" and "Scanner". A new ingredient takes `defaultQuantity` and goes last.
- The picker: search "Chercher un aliment", foods not archived; an incomplete one reads "À compléter dans Aliments avant de l’ajouter." and cannot be chosen; empty "Aucun aliment".
- Button "Enregistrer". Errors: "Donne un nom au repas.", "Ajoute au moins un aliment.", "Entre une quantité supérieure à 0.", "Complète d’abord la fiche de cet aliment." Failure: "Le repas n’a pas pu être enregistré."
- Leaving with changes (button or Back): sheet "Abandonner les changements ?", "Ils ne seront pas enregistrés.", "Continuer" / "Abandonner".
- An existing meal has an "Archiver" button, with the confirmation and undo of the list.

Totals, steps and checks come from `core/domain` (MEAL-001).

## Dependencies

MEAL-002 for the list, SCAN-003 for the scan route.

## Acceptance criteria

`./gradlew :feature:meals:testDebugUnitTest` runs the tests.

- [ ] Changing a quantity by field or button updates every total; the totals of a made-up meal match a calculation written in the test.
- [ ] While a quantity is empty or invalid, its line and every total show "–", and saving is blocked.
- [ ] A meal without ingredient or name cannot be saved.
- [ ] A scanned food id adds one ingredient, once, even after a rotation.
- [ ] Editing keeps an ingredient whose food is archived.
- [ ] Name, ingredients and quantities survive rotation and process death.
- [ ] Leaving unchanged asks nothing; leaving changed asks, and "Abandonner" writes nothing.
- [ ] At 200 % on 360 dp nothing is truncated; screenshots in light and dark are reviewed.

## Business invariants

- A saved meal has a name and at least one complete food.
- Unknown is never counted or shown as 0.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
