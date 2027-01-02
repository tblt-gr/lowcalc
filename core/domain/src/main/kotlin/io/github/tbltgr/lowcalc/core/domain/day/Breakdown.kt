package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient

/** A bar of the day cut into its slots: every figure is a fraction of the whole bar. */
data class Breakdown(
    val parts: List<Double>,
    val target: Double,
)

/**
 * One part per slot, in their order, and where the target stands. The whole bar is the larger of the total and the
 * target. An empty slot and an unknown value have a part of 0. Total sugar has no target: it stands at 0.
 */
fun Day.breakdown(nutrient: Nutrient): Breakdown {
    val amounts = slots.map { slot -> slot.items.mapNotNull { it.eaten[nutrient] }.sum() }
    val target = targets[nutrient]?.toDouble() ?: 0.0
    val whole = maxOf(amounts.sum(), target)

    // Nothing eaten against no target: an empty bar, not a division by 0.
    fun share(amount: Double) = if (whole > 0) amount / whole else 0.0
    return Breakdown(amounts.map(::share), share(target))
}
