package io.github.tbltgr.lowcalc.core.domain.nutrition

enum class Nutrient { ENERGY, PROTEIN, CARBS, FAT, FIBER, SALT, SUGAR, FREE_SUGAR }

enum class FoodBase { G100, ML100, PIECE }

/**
 * Energy in kcal, the rest in grams. A nutrient absent from [values] is unknown, not zero.
 * Backups of version 1 depend on any finite value from 0 being accepted.
 */
data class Nutrients(
    val values: Map<Nutrient, Double>,
) {
    init {
        for ((nutrient, value) in values) {
            require(value.isFinite() && value >= 0) { "$nutrient must be finite and not negative, was $value" }
        }
    }

    operator fun get(n: Nutrient): Double? = values[n]
}

/** Finite and above 0, without which a quantity is worth nothing. */
internal fun Double.isPositiveFinite(): Boolean = isFinite() && this > 0

/** [quantity] is in grams, millilitres or pieces, as [base] says. */
fun Nutrients.forQuantity(
    base: FoodBase,
    quantity: Double,
): Nutrients {
    require(quantity.isPositiveFinite()) { "quantity must be finite and greater than zero, was $quantity" }
    val baseQuantity =
        when (base) {
            FoodBase.G100, FoodBase.ML100 -> 100.0
            FoodBase.PIECE -> 1.0
        }
    return Nutrients(values.mapValues { (_, value) -> value * quantity / baseQuantity })
}
