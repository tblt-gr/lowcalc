package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.requireWithin
import java.math.BigDecimal

enum class EnergyRule { MAXIMUM, RANGE, MINIMUM }

/** A value of [GoalSettings]. */
enum class GoalSetting { ADJUSTMENT, PROTEIN, FAT }

/** The accepted values, bounds included: a fraction for the adjustment, g per kg of lean mass for the others. */
val GoalSetting.bounds: ClosedFloatingPointRange<Double>
    get() =
        when (this) {
            GoalSetting.ADJUSTMENT -> -0.25..0.15
            GoalSetting.PROTEIN -> 1.5..2.3
            GoalSetting.FAT -> 0.7..1.5
        }

/** [adjustment] is a fraction of the maintenance energy: -0.15 for -15 %. Ratios are per kg of lean mass. */
data class GoalSettings(
    val adjustment: Double,
    val proteinPerKg: Double,
    val fatPerKg: Double,
) {
    init {
        requireWithin("adjustment", adjustment, GoalSetting.ADJUSTMENT.bounds)
        requireWithin("proteinPerKg", proteinPerKg, GoalSetting.PROTEIN.bounds)
        requireWithin("fatPerKg", fatPerKg, GoalSetting.FAT.bounds)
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

/** The goals proposed at the first setup: a cut, maintenance and a gain, in that order. */
val STARTER_GOALS: List<GoalSettings> =
    listOf(-0.13, 0.0, 0.10).map { GoalSettings(adjustment = it, proteinPerKg = 2.0, fatPerKg = 1.0) }

/** 1 % for the adjustment, 0.1 g for a ratio. */
private val GoalSetting.step: BigDecimal
    get() =
        when (this) {
            GoalSetting.ADJUSTMENT -> BigDecimal("0.01")
            GoalSetting.PROTEIN, GoalSetting.FAT -> BigDecimal("0.1")
        }

/** These settings with [setting] one step up, computed in decimal, or null when that would pass a bound. */
fun GoalSettings.increased(setting: GoalSetting): GoalSettings? = stepped(setting, setting.step)

/** These settings with [setting] one step down, computed in decimal, or null when that would pass a bound. */
fun GoalSettings.decreased(setting: GoalSetting): GoalSettings? = stepped(setting, setting.step.negate())

private fun GoalSettings.stepped(
    setting: GoalSetting,
    step: BigDecimal,
): GoalSettings? {
    // In binary, 0.7 plus 0.1 is 0.7999999999999999.
    fun Double.moved(): Double? = (toBigDecimal() + step).toDouble().takeIf { it in setting.bounds }
    return when (setting) {
        GoalSetting.ADJUSTMENT -> adjustment.moved()?.let { copy(adjustment = it) }
        GoalSetting.PROTEIN -> proteinPerKg.moved()?.let { copy(proteinPerKg = it) }
        GoalSetting.FAT -> fatPerKg.moved()?.let { copy(fatPerKg = it) }
    }
}
