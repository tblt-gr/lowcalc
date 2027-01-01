package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.isPositiveFinite

/**
 * The highest quantity of a food, in grams, millilitres or pieces.
 * Backups of version 1 depend on it, and on any quantity above 0 being valid: never lower it.
 */
const val MAX_QUANTITY = 100_000.0

internal fun Double.isValidQuantity(): Boolean = isPositiveFinite() && this <= MAX_QUANTITY

/** The quantity a food starts with when it is added. */
val FoodBase.defaultQuantity: Double
    get() =
        when (this) {
            FoodBase.G100, FoodBase.ML100 -> 100.0
            FoodBase.PIECE -> 1.0
        }

/** By how much one step changes a quantity. */
val FoodBase.quantityStep: Double
    get() =
        when (this) {
            FoodBase.G100, FoodBase.ML100 -> 10.0
            FoodBase.PIECE -> 1.0
        }

/**
 * [quantity] one step up, computed in decimal. The result is always a valid quantity, above 0 and at most
 * [MAX_QUANTITY], or null. From an invalid [quantity] it is the same: one step up from 0 is one step, and a
 * [quantity] that is not finite gives null.
 */
fun FoodBase.increased(quantity: Double): Double? = stepped(quantity, quantityStep)

/**
 * [quantity] one step down, computed in decimal. The result is always a valid quantity, above 0 and at most
 * [MAX_QUANTITY], or null. From an invalid [quantity] it is the same: one step down from just above the maximum
 * can be valid, and a [quantity] that is not finite gives null.
 */
fun FoodBase.decreased(quantity: Double): Double? = stepped(quantity, -quantityStep)

private fun stepped(
    quantity: Double,
    step: Double,
): Double? {
    if (!quantity.isFinite()) return null
    // In binary, 70.1 less 10 is 60.099999999999994.
    val result = (quantity.toBigDecimal() + step.toBigDecimal()).toDouble()
    return result.takeIf { it.isValidQuantity() }
}
