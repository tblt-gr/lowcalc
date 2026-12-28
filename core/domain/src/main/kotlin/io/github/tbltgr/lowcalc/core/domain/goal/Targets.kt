package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.roundToStep

private const val ENERGY_STEP_KCAL = 25
private const val MACRO_STEP_G = 5
private const val SALT_MAXIMUM_G = 5
private const val FREE_SUGAR_MAXIMUM_G = 50

data class Targets(
    val energyKcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val fiberG: Int,
    val saltG: Int,
    val freeSugarG: Int,
    val isFeasible: Boolean,
)

fun GoalSettings.targetsFor(metrics: BodyMetrics): Targets {
    val energy = roundToStep(metrics.maintenanceKcal * (1 + adjustment), ENERGY_STEP_KCAL)
    val protein = proteinPerKg * metrics.leanMassKg
    val fat = fatPerKg * metrics.leanMassKg
    val carbs = (energy - 4 * protein - 9 * fat) / 4
    // Judged before rounding: a slightly negative value would round to zero.
    val isFeasible = carbs >= 0
    return Targets(
        energyKcal = energy,
        proteinG = roundToStep(protein, MACRO_STEP_G),
        carbsG = if (isFeasible) roundToStep(carbs, MACRO_STEP_G) else 0,
        fatG = roundToStep(fat, MACRO_STEP_G),
        fiberG = roundToStep(14.0 * energy / 1000, 1),
        saltG = SALT_MAXIMUM_G,
        freeSugarG = FREE_SUGAR_MAXIMUM_G,
        isFeasible = isFeasible,
    )
}
