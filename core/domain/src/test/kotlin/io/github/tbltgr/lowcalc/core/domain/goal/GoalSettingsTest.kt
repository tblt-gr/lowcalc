package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.Bounds
import org.junit.Assert.assertEquals
import org.junit.Test

class GoalSettingsTest {
    private val goal = GoalSettings(adjustment = 0.0, proteinPerKg = 2.0, fatPerKg = 1.0)

    private val bounds =
        listOf(
            Bounds("adjustment", -0.25, 0.15) { goal.copy(adjustment = it) },
            Bounds("proteinPerKg", 1.5, 2.3) { goal.copy(proteinPerKg = it) },
            Bounds("fatPerKg", 0.7, 1.5) { goal.copy(fatPerKg = it) },
        )

    @Test
    fun `the sign of the adjustment gives the energy rule`() {
        val cases =
            listOf(
                -0.25 to EnergyRule.MAXIMUM,
                -0.01 to EnergyRule.MAXIMUM,
                0.0 to EnergyRule.RANGE,
                -0.0 to EnergyRule.RANGE,
                0.01 to EnergyRule.MINIMUM,
                0.15 to EnergyRule.MINIMUM,
            )

        for ((adjustment, rule) in cases) {
            assertEquals("adjustment $adjustment", rule, goal.copy(adjustment = adjustment).energyRule)
        }
    }

    @Test
    fun `values on the bounds are accepted`() = bounds.forEach { it.assertAccepted() }

    @Test
    fun `values outside the bounds and non finite values are rejected`() = bounds.forEach { it.assertRejected() }
}
