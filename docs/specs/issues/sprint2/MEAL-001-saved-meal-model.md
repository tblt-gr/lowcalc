---
id: MEAL-001
title: Saved meal model, totals and repository contract
sprint: 2
release: v0.2.0
order: 6
area: meal
depends_on: [FOOD-001]
---

## Problem and scope

A saved meal is a named list of foods with quantities. This ticket defines it, its totals and its rules in `core/domain`.

Files: `core/domain` (`meal/`, tests), `docs/calculations.md`.

Interface, under `io.github.tbltgr.lowcalc.core.domain.meal`:

```kotlin
data class MealIngredient(val food: Food, val quantity: Double) { val nutrients: Nutrients }
data class SavedMeal(val id: Long, val name: String, val ingredients: List<MealIngredient>,
    val archivedAt: Instant?)
data class SavedMealDraft(val name: String, val ingredients: List<MealIngredient>)
sealed interface MealProblem {
    data object BlankName : MealProblem
    data object NoIngredient : MealProblem
    data class InvalidQuantity(val index: Int) : MealProblem
    data class IncompleteFood(val index: Int) : MealProblem
}
fun SavedMealDraft.problems(): Set<MealProblem>
fun List<MealIngredient>.total(nutrient: Nutrient): NutrientTotal
val FoodBase.defaultQuantity: Double // 100 g, 100 ml, 1 piece
val FoodBase.quantityStep: Double // 10 g, 10 ml, 1 piece

interface SavedMealRepository {
    fun meals(query: String = ""): Flow<List<SavedMeal>> // not archived
    fun archivedMeals(): Flow<List<SavedMeal>>
    suspend fun meal(id: Long): SavedMeal?
    suspend fun save(id: Long?, draft: SavedMealDraft): Long // null creates
    suspend fun archive(id: Long)
    suspend fun restore(id: Long)
}
```

Rules:

- A quantity is in grams, millilitres or pieces, as the base of its food says, finite and greater than 0.
- A total is that of `docs/calculations.md`: unknown values are left out and counted; all unknown gives no value; no ingredient gives 0.
- A meal needs a name and at least one ingredient. An incomplete food cannot be in it. A food may appear twice.
- A meal refers to foods, it does not copy them: an edited food changes the totals of the meals using it. An archived food stays in them and keeps counting.

Left out: storage (DAT-003), screens, days.

## Dependencies

FOOD-001, for `Food`.

## Acceptance criteria

Tests are written first and fail. `./gradlew :core:domain:test` runs them.

- [ ] 80 g of a food at 380 kcal per 100 g plus 2 pieces of a food at 90 kcal per piece total 484 kcal.
- [ ] One ingredient with unknown salt gives the sum of the others and `unknownCount` 1; all unknown gives a null value; an empty list gives 0.
- [ ] Each `MealProblem` has a test; a quantity of 0, a negative one and `NaN` are refused.
- [ ] No total is rounded before the sum.
- [ ] `docs/calculations.md` gives the default quantities and steps.
- [ ] `sh scripts/check.sh` passes.

## Business invariants

- An unknown value is never counted as 0.
- All nutrition calculation is here, none in a screen.

## Definition of Done

`.github/DEFINITION_OF_DONE.md` applies.
