package io.github.tbltgr.lowcalc.core.domain.meal

sealed interface MealProblem {
    data object BlankName : MealProblem

    data object NoIngredient : MealProblem

    data class InvalidQuantity(
        val index: Int,
    ) : MealProblem

    data class IncompleteFood(
        val index: Int,
    ) : MealProblem
}

/** Everything that keeps this draft from being saved, all at once. An index is that of the ingredient. */
fun SavedMealDraft.problems(): Set<MealProblem> =
    buildSet {
        if (name.isBlank()) add(MealProblem.BlankName)
        if (ingredients.isEmpty()) add(MealProblem.NoIngredient)
        ingredients.forEachIndexed { index, ingredient ->
            val quantity = ingredient.quantity
            if (!quantity.isFinite() || quantity <= 0) add(MealProblem.InvalidQuantity(index))
            if (ingredient.food.isIncomplete) add(MealProblem.IncompleteFood(index))
        }
    }
