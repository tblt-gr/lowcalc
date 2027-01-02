package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.NutrientTotal
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName

private const val TOP_FOODS = 5

/** What a food brings to a day, in kcal or grams, not rounded. */
data class FoodAmount(
    val name: String,
    val amount: Double,
)

/** [total] counts unknown items, [unknownFoods] the different foods with an unknown value. */
data class NutrientDetail(
    val total: NutrientTotal,
    val top: List<FoodAmount>,
    val unknownFoods: Int,
)

/**
 * The total of [nutrient] and the foods that bring the most of it.
 *
 * Items are the same food when they have the same `foodId` or, without one, the same normalised name. It is shown
 * under the name of the last of them. [NutrientDetail.top] has at most 5 foods, the largest first, then by name,
 * and none whose amount displays as 0.
 */
fun Day.detail(nutrient: Nutrient): NutrientDetail {
    // The key is the id of the food, a Long, or else a name: one never equals the other.
    val foods = slots.flatMap { it.items }.groupBy { it.foodId ?: normalizeName(it.name) }.values
    val top =
        foods
            .map { items -> FoodAmount(items.last().name, items.mapNotNull { it.eaten[nutrient] }.sum()) }
            .filter { nutrient.rounded(it.amount) > 0 }
            .sortedWith(compareByDescending<FoodAmount> { it.amount }.thenBy { normalizeName(it.name) })
            .take(TOP_FOODS)
    val unknownFoods = foods.count { items -> items.any { it.eaten[nutrient] == null } }
    return NutrientDetail(total(nutrient), top, unknownFoods)
}
