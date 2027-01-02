package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.roundToStep
import kotlin.math.abs

/** A range reaches one twentieth, 5 %, on each side of its target. */
internal const val RANGE_DIVISOR = 20

sealed interface EnergyStatus {
    data class Remaining(
        val kcal: Int,
    ) : EnergyStatus

    data object Within : EnergyStatus

    data class Reached(
        val surplusKcal: Int,
    ) : EnergyStatus

    data class Over(
        val kcal: Int,
    ) : EnergyStatus
}

fun energyStatus(
    rule: EnergyRule,
    targetKcal: Int,
    eatenKcal: Double,
): EnergyStatus {
    require(eatenKcal.isFinite() && eatenKcal >= 0) { "eatenKcal must be finite and not negative, was $eatenKcal" }
    val surplus = roundToStep(eatenKcal, 1) - targetKcal
    return when (rule) {
        EnergyRule.MAXIMUM -> {
            when {
                surplus < 0 -> EnergyStatus.Remaining(-surplus)
                surplus == 0 -> EnergyStatus.Reached(0)
                else -> EnergyStatus.Over(surplus)
            }
        }

        EnergyRule.RANGE -> {
            when {
                // Whole kcal on both sides, so the integer division loses nothing.
                abs(surplus) <= targetKcal / RANGE_DIVISOR -> EnergyStatus.Within

                surplus < 0 -> EnergyStatus.Remaining(-surplus)

                else -> EnergyStatus.Over(surplus)
            }
        }

        EnergyRule.MINIMUM -> {
            if (surplus < 0) EnergyStatus.Remaining(-surplus) else EnergyStatus.Reached(surplus)
        }
    }
}
