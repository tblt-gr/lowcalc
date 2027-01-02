package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded
import kotlin.math.min

/** What a target asks of the amount eaten. Only [MAXIMUM] and [RANGE] can be exceeded. */
enum class NutrientRule { MAXIMUM, RANGE, MINIMUM, REFERENCE }

/** The rule of this nutrient for a goal whose energy follows [energy], or null for total sugar, which has no target. */
fun Nutrient.rule(energy: EnergyRule): NutrientRule? =
    when (this) {
        Nutrient.ENERGY -> {
            when (energy) {
                EnergyRule.MAXIMUM -> NutrientRule.MAXIMUM
                EnergyRule.RANGE -> NutrientRule.RANGE
                EnergyRule.MINIMUM -> NutrientRule.MINIMUM
            }
        }

        Nutrient.PROTEIN, Nutrient.FAT, Nutrient.FIBER -> {
            NutrientRule.MINIMUM
        }

        Nutrient.CARBS -> {
            NutrientRule.REFERENCE
        }

        Nutrient.SALT, Nutrient.FREE_SUGAR -> {
            NutrientRule.MAXIMUM
        }

        Nutrient.SUGAR -> {
            null
        }
    }

/** A bar: [filled] and [surplus] are fractions of its whole length, together at most 1. */
data class Progress(
    val filled: Double,
    val surplus: Double,
)

/**
 * The bar of [eaten], in kcal or g, against [target]. The value is compared as [nutrient] is displayed.
 *
 * Above a maximum, or above a range by more than 5 % of its target, the whole bar is the value: the target fills it
 * up to its share, the surplus is the rest. Otherwise the whole bar is the target, filled by the value up to its end.
 * A null [eaten] is unknown and gives an empty bar.
 *
 * For the energy, there is a surplus exactly when [energyStatus] answers [EnergyStatus.Over].
 */
fun progress(
    nutrient: Nutrient,
    rule: NutrientRule,
    target: Int,
    eaten: Double?,
): Progress {
    if (eaten == null) return Progress(0.0, 0.0)
    require(eaten.isFinite() && eaten >= 0) { "eaten must be finite and not negative, was $eaten" }
    val value = nutrient.rounded(eaten)
    val isExceeded =
        when (rule) {
            NutrientRule.MAXIMUM -> value > target
            NutrientRule.RANGE -> value - target > target.toDouble() / RANGE_DIVISOR
            NutrientRule.MINIMUM, NutrientRule.REFERENCE -> false
        }
    return when {
        isExceeded -> Progress(target / value, 1 - target / value)

        // Nothing eaten leaves the bar empty, against a target of 0 too.
        value == 0.0 -> Progress(0.0, 0.0)

        else -> Progress(min(value / target, 1.0), 0.0)
    }
}
