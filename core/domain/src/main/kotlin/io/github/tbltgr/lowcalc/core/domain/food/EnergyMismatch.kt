package io.github.tbltgr.lowcalc.core.domain.food

import io.github.tbltgr.lowcalc.core.domain.isAbove
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import kotlin.math.abs

/** A mismatch is more than one fifth, 20 %, of the stated energy, and more than 40 kcal. */
private const val RELATIVE_DIVISOR = 5
private const val ABSOLUTE_GAP_KCAL = 40.0

/** The energy the macros give, when it disagrees with the stated one. */
fun energyMismatch(nutrients: Nutrients): Double? {
    val stated = nutrients[Nutrient.ENERGY]
    val protein = nutrients[Nutrient.PROTEIN]
    val carbs = nutrients[Nutrient.CARBS]
    val fat = nutrients[Nutrient.FAT]
    if (stated == null || protein == null || carbs == null || fat == null) return null
    // An unknown fibre leaves its term out.
    val fiberEnergy = nutrients[Nutrient.FIBER]?.let { 2 * it }
    val computed = listOfNotNull(4 * protein, 4 * carbs, 9 * fat, fiberEnergy).sum()
    val gap = abs(computed - stated)
    return computed.takeIf { gap.isAbove(stated / RELATIVE_DIVISOR) && gap.isAbove(ABSOLUTE_GAP_KCAL) }
}
