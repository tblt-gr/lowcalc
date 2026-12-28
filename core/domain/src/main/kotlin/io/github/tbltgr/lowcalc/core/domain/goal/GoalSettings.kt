package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.requireWithin

enum class EnergyRule { MAXIMUM, RANGE, MINIMUM }

/** [adjustment] is a fraction of the maintenance energy: -0.15 for -15 %. Ratios are per kg of lean mass. */
data class GoalSettings(
    val adjustment: Double,
    val proteinPerKg: Double,
    val fatPerKg: Double,
) {
    init {
        requireWithin("adjustment", adjustment, -0.25..0.15)
        requireWithin("proteinPerKg", proteinPerKg, 1.5..2.3)
        requireWithin("fatPerKg", fatPerKg, 0.7..1.5)
    }

    val energyRule: EnergyRule
        get() =
            if (adjustment < 0) {
                EnergyRule.MAXIMUM
            } else if (adjustment > 0) {
                EnergyRule.MINIMUM
            } else {
                EnergyRule.RANGE
            }
}
