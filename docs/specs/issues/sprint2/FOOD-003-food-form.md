---
id: FOOD-003
title: Food form
sprint: 2
release: v0.2.0
order: 11
area: food
depends_on: [FOOD-002, DAT-003]
---

## Problem and scope

Foods are created and edited in one form.

Files: `feature/foods` (form route, screen, view model, `strings_food_form.xml`, the list screen, tests, screenshots), `core/designsystem` (`component/`: a figure field and a text choice, with tests and screenshots), `app/.../navigation/FoodsNavigation.kt`, `CHANGELOG.md`.

Navigation: routes `foods/new?barcode={barcode}` and `foods/{id}`. The list gets the plus button ("Ajouter un aliment"), and a tap or a swipe right on a row ("Modifier") opens the form.

Left out: the scan button (SCAN-003).

## Form

Title "Nouvel aliment" or "Modifier un aliment", a close button "Fermer".

| Field | Text | Notes |
|---|---|---|
| Name | "Nom de l’aliment" | required |
| Base | "Valeurs pour": "100 g", "100 ml", "1 pièce" | 100 g on a new food |
| Energy | "Énergie", kcal | required |
| Macros | "Protéines", "Glucides", "Lipides", g, with their icons | required |
| Others | "Fibres", "Sel", "Sucre total", g | may stay empty |
| Free sugar | "Dont sucre libre": "Aucun", "Tout", "Valeur" (then a field) | help "Fruits entiers et lait nature : aucun. Miel, sirop, jus, sucre ajouté : tout." |

Numbers use the decimal keyboard, `parseDecimal` and `editableDecimal`. An empty field shows "inconnu". Choosing the selected free sugar option again clears the choice. "Tout" follows the total sugar.

Button "Enregistrer". Errors appear under their field, after a first attempt to save:

- "Ce champ est obligatoire."
- "Entre un nombre positif."
- "Au plus 100 g pour 100 g." / "Au plus 100 g pour 100 ml." / "Au plus 900 kcal pour 100 g." / "Au plus 900 kcal pour 100 ml."
- "Le sucre libre ne peut pas dépasser le sucre total."
- "Indique le sucre total pour choisir « Tout »."

Non-blocking warning under the energy when `energyMismatch` answers: "L’énergie ne correspond pas aux macros (environ {n} kcal). L’alcool peut l’expliquer." Saving stays possible.

Locked base (`isBaseLocked`): the choice is disabled, with "Un repas utilise cet aliment : sa base ne change plus, sinon « 30 g » deviendrait « 30 pièces »." and a button "Créer une copie". The copy is a new, unsaved food: same values, name "{nom} (copie)", no barcode, origin `MANUAL`, free base. The original is untouched.

A barcode is shown read-only ("Code-barres {code}"). `BarcodeTaken`: "Ce code-barres est déjà celui de « {nom} »." with "Ouvrir", or, if that food is archived, "Restaurer", which restores it and opens it.

An existing food has an "Archiver" button, with the confirmation and undo of the list. A failed save keeps the form and says "L’aliment n’a pas pu être enregistré."

## Dependencies

FOOD-002 for the list, DAT-003 for the locked base.

## Acceptance criteria

Tests are written first and fail. `./gradlew :feature:foods:testDebugUnitTest` runs them.

- [ ] Saving with only the required fields stores the others as unknown, not 0; editing and saving without a change stores the same values.
- [ ] Each error and the warning have a test; a food with an error is not saved.
- [ ] On a food used by a meal the base cannot be changed; the copy can change it and the original keeps its own.
- [ ] A taken barcode offers to open, or to restore when archived; no database error reaches the screen.
- [ ] Typed values survive rotation and process death.
- [ ] Fields and choices have a label read by TalkBack, errors are announced, targets are 48 dp, and at 200 % on 360 dp nothing is truncated.
- [ ] Screenshots in light and dark are reviewed against `docs/design.md`.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- An empty field is unknown, never 0.
- The base of a food used by a meal never changes.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
