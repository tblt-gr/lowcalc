package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.REQUIRED_NUTRIENTS
import io.github.tbltgr.lowcalc.core.domain.meal.MealProblem
import io.github.tbltgr.lowcalc.core.domain.meal.isValidQuantity
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH
import io.github.tbltgr.lowcalc.core.domain.text.storedName

/** Whether a meal of a day is also written among the saved meals. */
sealed interface Keep {
    /** In the days only. */
    data object No : Keep

    /** Also saved as a new meal, which the copies in the days refer to. */
    data object AsNew : Keep

    /** Also written over the saved meal [mealId], which the copies in the days refer to. */
    data class Update(
        val mealId: Long,
    ) : Keep
}

data class ComposedMeal(
    val name: String,
    val items: List<DayItem>,
    val keep: Keep,
)

/**
 * Everything that keeps this meal out of a day, all at once: the rules of a saved meal, its name included, whatever
 * [ComposedMeal.keep] is. An index is that of the item.
 */
fun ComposedMeal.problems(): Set<MealProblem> =
    buildSet {
        val stored = storedName(name)
        if (stored.isEmpty()) add(MealProblem.BlankName)
        if (stored.length > MAX_NAME_LENGTH) add(MealProblem.NameTooLong)
        if (items.isEmpty()) add(MealProblem.NoIngredient)
        items.forEachIndexed { index, item ->
            if (!item.quantity.isValidQuantity()) add(MealProblem.InvalidQuantity(index))
            if (REQUIRED_NUTRIENTS.any { item.nutrients[it] == null }) add(MealProblem.IncompleteFood(index))
        }
    }

/**
 * Whether these items can be written into a saved meal: each still has its food in [foods], by id, complete and
 * with the same base, archived or not.
 */
fun List<DayItem>.canBeKept(foods: Map<Long, Food>): Boolean =
    all { item ->
        val food = item.foodId?.let(foods::get)
        food != null && food.base == item.base && !food.isIncomplete
    }
