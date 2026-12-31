package io.github.tbltgr.lowcalc.feature.meals

import android.util.Log
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.total
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded

internal fun SavedMeal.toRow() =
    MealRow(
        id = id,
        name = name,
        energy = ingredients.figure(Nutrient.ENERGY),
        protein = ingredients.figure(Nutrient.PROTEIN),
        carbs = ingredients.figure(Nutrient.CARBS),
        fat = ingredients.figure(Nutrient.FAT),
    )

/** A stored quantity that the domain refuses makes the totals of its meal unknown, not the list unreadable. */
private fun List<MealIngredient>.figure(nutrient: Nutrient): Double? =
    try {
        total(nutrient).value?.let(nutrient::rounded)
    } catch (cause: IllegalArgumentException) {
        Log.e("MealsViewModel", "A meal cannot be totalled", cause)
        null
    }
