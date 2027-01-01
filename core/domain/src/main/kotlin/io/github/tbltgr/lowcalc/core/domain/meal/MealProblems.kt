package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH
import io.github.tbltgr.lowcalc.core.domain.text.storedName

sealed interface MealProblem {
    data object BlankName : MealProblem

    data object NameTooLong : MealProblem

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
        val stored = storedName(name)
        if (stored.isEmpty()) add(MealProblem.BlankName)
        if (stored.length > MAX_NAME_LENGTH) add(MealProblem.NameTooLong)
        if (ingredients.isEmpty()) add(MealProblem.NoIngredient)
        ingredients.forEachIndexed { index, ingredient ->
            if (!ingredient.quantity.isValidQuantity()) add(MealProblem.InvalidQuantity(index))
            if (ingredient.food.isIncomplete) add(MealProblem.IncompleteFood(index))
        }
    }
