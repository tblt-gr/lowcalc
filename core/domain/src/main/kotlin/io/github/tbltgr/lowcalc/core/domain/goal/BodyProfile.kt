package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.requireWithin

/**
 * Body fat rates are fractions: 0.20 for 20 %.
 * Backups of version 1 depend on these bounds: widen them only.
 */
data class BodyProfile(
    val weightKg: Double,
    val bodyFat: Double,
    val targetBodyFat: Double,
    val activity: Double,
) {
    init {
        requireWithin("weightKg", weightKg, 35.0..250.0)
        requireWithin("bodyFat", bodyFat, 0.05..0.60)
        requireWithin("targetBodyFat", targetBodyFat, 0.05..0.40)
        requireWithin("activity", activity, 1.15..1.80)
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
