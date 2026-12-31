package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.NutrientTotal
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.nutrition.forQuantity
import io.github.tbltgr.lowcalc.core.domain.nutrition.total
import java.time.Instant

/** [quantity] is in grams, millilitres or pieces, as the base of [food] says. A draft may hold an invalid one. */
data class MealIngredient(
    val food: Food,
    val quantity: Double,
) {
    /** What this quantity of the food holds. Only for a quantity above 0 and at most [MAX_QUANTITY]. */
    val nutrients: Nutrients
        get() {
            require(quantity.isValidQuantity()) { "quantity must be above 0 and at most $MAX_QUANTITY, was $quantity" }
            return food.nutrients.forQuantity(food.base, quantity)
        }
}

data class SavedMeal(
    val id: Long,
    val name: String,
    val ingredients: List<MealIngredient>,
    val archivedAt: Instant?,
)

data class SavedMealDraft(
    val name: String,
    val ingredients: List<MealIngredient>,
)

fun List<MealIngredient>.total(nutrient: Nutrient): NutrientTotal = map { it.nutrients }.total(nutrient)
