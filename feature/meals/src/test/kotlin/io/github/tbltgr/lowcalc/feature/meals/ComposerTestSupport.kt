package io.github.tbltgr.lowcalc.feature.meals

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient

// A made-up breakfast. Its totals, by hand, with 60 g, 250 ml and 2 pieces:
//
// |            | oats 60 g | milk 250 ml | 2 eggs | total  | shown |
// | energy     |     223,2 |         115 |    144 |  482,2 |   482 |
// | protein    |       8,1 |           8 |   12,6 |   28,7 |    29 |
// | carbs      |     35,22 |          12 |    0,8 |  48,02 |    48 |
// | fat        |       4,2 |           4 |     10 |   18,2 |    18 |
// | salt       |     0,012 |       0,275 |   0,36 |  0,647 |   0,6 |
// | free sugar |      0,72 |           0 |      ? |   0,72 |     1 |
// | fibre      |         6 |           0 |      ? |      6 |     6 |
internal val Oats =
    food(
        1,
        "Flocons d’avoine",
        *macros(372.0, 13.5, 58.7, 7.0),
        Nutrient.SALT to 0.02,
        Nutrient.FREE_SUGAR to 1.2,
        Nutrient.FIBER to 10.0,
    )
internal val Milk =
    food(
        2,
        "Lait demi-écrémé",
        *macros(46.0, 3.2, 4.8, 1.6),
        Nutrient.SALT to 0.11,
        Nutrient.FREE_SUGAR to 0.0,
        Nutrient.FIBER to 0.0,
        base = FoodBase.ML100,
    )
internal val Egg =
    food(3, "Œuf", *macros(72.0, 6.3, 0.4, 5.0), Nutrient.SALT to 0.18, base = FoodBase.PIECE)

internal val Breakfast =
    SavedMeal(
        id = 1,
        name = "Petit-déjeuner",
        ingredients = listOf(MealIngredient(Oats, 60.0), MealIngredient(Milk, 250.0), MealIngredient(Egg, 2.0)),
        archivedAt = null,
    )

internal fun figures(
    energy: Double?,
    protein: Double?,
    carbs: Double?,
    fat: Double?,
    salt: Double?,
    freeSugar: Double?,
    fibre: Double?,
): Map<Nutrient, Double?> =
    mapOf(
        Nutrient.ENERGY to energy,
        Nutrient.PROTEIN to protein,
        Nutrient.CARBS to carbs,
        Nutrient.FAT to fat,
        Nutrient.SALT to salt,
        Nutrient.FREE_SUGAR to freeSugar,
        Nutrient.FIBER to fibre,
    )

internal val BreakfastTotals = figures(482.0, 29.0, 48.0, 18.0, 0.6, 1.0, 6.0)

internal val NoTotals = figures(null, null, null, null, null, null, null)

/** What the system keeps of the handle, and gives to the next process. */
internal fun SavedStateHandle.restored() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

internal fun foodsOf(vararg more: Food) = FakeFoodRepository(Oats, Milk, Egg, *more)
