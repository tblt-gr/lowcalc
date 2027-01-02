package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.requireWithin
import io.github.tbltgr.lowcalc.core.domain.roundHalfUp

private const val WEIGHT_STEPS_PER_KG = 10

/** A value of [BodyProfile]. */
enum class BodyField { WEIGHT, BODY_FAT, TARGET_BODY_FAT, ACTIVITY }

/**
 * The accepted values, bounds included: kg for the weight, fractions for the body fat rates, then a factor.
 * Backups of version 1 depend on these bounds: widen them only.
 */
val BodyField.bounds: ClosedFloatingPointRange<Double>
    get() =
        when (this) {
            BodyField.WEIGHT -> 35.0..250.0
            BodyField.BODY_FAT -> 0.05..0.60
            BodyField.TARGET_BODY_FAT -> 0.05..0.40
            BodyField.ACTIVITY -> 1.15..1.80
        }

/** The activity factors offered to choose from, lowest first. Any factor within the bounds stays possible. */
enum class ActivityLevel(
    val factor: Double,
) {
    SEDENTARY(1.15),
    LIGHT(1.25),
    MODERATE(1.40),
    ACTIVE(1.55),
    VERY_ACTIVE(1.70),
}

/** The level whose factor is [factor], or null for a factor in between or outside. */
fun activityLevelOf(factor: Double): ActivityLevel? = ActivityLevel.entries.find { it.factor == factor }

/** Body fat rates are fractions: 0.20 for 20 %. */
data class BodyProfile(
    val weightKg: Double,
    val bodyFat: Double,
    val targetBodyFat: Double,
    val activity: Double,
) {
    init {
        requireWithin("weightKg", weightKg, BodyField.WEIGHT.bounds)
        requireWithin("bodyFat", bodyFat, BodyField.BODY_FAT.bounds)
        requireWithin("targetBodyFat", targetBodyFat, BodyField.TARGET_BODY_FAT.bounds)
        requireWithin("activity", activity, BodyField.ACTIVITY.bounds)
    }
}

data class BodyMetrics(
    val leanMassKg: Double,
    val targetWeightKg: Double,
    val basalKcal: Double,
    val maintenanceKcal: Double,
)

fun BodyProfile.metrics(): BodyMetrics {
    val leanMass = weightKg * (1 - bodyFat)
    val basal = 370 + 21.6 * leanMass
    return BodyMetrics(
        leanMassKg = leanMass,
        targetWeightKg = leanMass / (1 - targetBodyFat),
        basalKcal = basal,
        maintenanceKcal = basal * activity,
    )
}

/**
 * These metrics as they are displayed: weights to 0.1 kg, energies to 1 kcal. For display only: the targets are
 * computed from the metrics before this rounding.
 */
fun BodyMetrics.rounded(): BodyMetrics =
    BodyMetrics(
        leanMassKg = roundHalfUp(leanMassKg, WEIGHT_STEPS_PER_KG),
        targetWeightKg = roundHalfUp(targetWeightKg, WEIGHT_STEPS_PER_KG),
        basalKcal = roundHalfUp(basalKcal),
        maintenanceKcal = roundHalfUp(maintenanceKcal),
    )
