---
id: DAT-003
title: Saved meal tables, repository and migration 2 to 3
sprint: 2
release: v0.2.0
order: 8
area: data
depends_on: [DAT-002, MEAL-001]
---

## Problem and scope

Saved meals must be stored, and a food used by one must keep its base: otherwise "30 g" would become "30 pieces".

Files: `core/data` (`db/`, `RoomSavedMealRepository`, `RoomFoodRepository`, `di/`, `schemas/`, tests).

Tables: `saved_meal` (`id`, `name`, `normalized_name`, `created_at`, `updated_at`, `archived_at`) and `saved_meal_item` (`id`, `meal_id` referring to `saved_meal`, `food_id` referring to `food` with deletion refused, `quantity` `REAL` not null, `position`). Database version 3.

Behaviour:

- `meals(query)` searches and sorts as foods do. Ingredients come in their `position` order, with their food, archived or not.
- `save` writes the meal and its ingredients in one transaction, replacing the old ones. It refuses with an exception a draft that has a `MealProblem`, checked against the stored foods, not those of the draft.
- The flows of meals emit again when a food they use changes.
- `isBaseLocked` is true when a meal, archived or not, uses the food. `save` on such a food with another base returns `BaseLocked` and writes nothing, in the same transaction as the check. It refuses with an exception a change that would make a used food incomplete.

Left out: screens, days.

## Dependencies

DAT-002 for the `food` table, MEAL-001 for the model and `SavedMealRepository`.

## Acceptance criteria

Tests are written first and fail. `./gradlew :core:data:testDebugUnitTest` runs them.

- [ ] A version 2 database with foods and a profile migrates to 3 with all of them unchanged; a version 1 database migrates through to 3.
- [ ] `SchemaTest` records `3.json`; the earlier fingerprints are unchanged; CI passes from nothing.
- [ ] A base change on a food used by a meal, active or archived, gives `BaseLocked`; its name and values can still change, and the meal totals follow.
- [ ] A save that fails on the second ingredient leaves the old meal intact.
- [ ] A food used by a meal cannot lose its energy or a macro.
- [ ] An incomplete food, a quantity of 0 and a meal without ingredient are refused.
- [ ] Archive and restore behave as for foods; archiving a food leaves the meals that use it unchanged.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- The base of a food used by a saved meal never changes.
- One user action is one transaction. No destructive migration.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
