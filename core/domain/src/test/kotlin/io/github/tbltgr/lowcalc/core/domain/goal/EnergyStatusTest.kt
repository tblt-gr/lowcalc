package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.goal.EnergyStatus.Over
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyStatus.Reached
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyStatus.Remaining
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyStatus.Within
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyStatusTest {
    private fun assertStatuses(
        rule: EnergyRule,
        targetKcal: Int,
        vararg cases: Pair<Double, EnergyStatus>,
    ) {
        for ((eaten, expected) in cases) {
            val actual = energyStatus(rule, targetKcal, eaten)
            assertEquals("$rule, target $targetKcal, eaten $eaten", expected, actual)
        }
    }

    @Test
    fun `a maximum is reached on the target and exceeded above it`() =
        assertStatuses(
            EnergyRule.MAXIMUM,
            1950,
            0.0 to Remaining(1950),
            1630.0 to Remaining(320),
            1949.0 to Remaining(1),
            1950.0 to Reached(0),
            1951.0 to Over(1),
            2364.0 to Over(414),
        )

    @Test
    fun `a range covers five percent on each side of the target`() =
        assertStatuses(
            EnergyRule.RANGE,
            2000,
            1680.0 to Remaining(320),
            2180.0 to Over(180),
            1899.0 to Remaining(101),
            1900.0 to Within,
            2000.0 to Within,
            2100.0 to Within,
            2101.0 to Over(101),
        )

    @Test
    fun `a range whose five percent is not whole stops at the last kcal inside it`() {
        // 5 % of 2025 is 101.25 kcal, 5 % of 2075 is 103.75 kcal.
        assertStatuses(
            EnergyRule.RANGE,
            2025,
            1923.0 to Remaining(102),
            1924.0 to Within,
            2126.0 to Within,
            2127.0 to Over(102),
        )
        assertStatuses(
            EnergyRule.RANGE,
            2075,
            1971.0 to Remaining(104),
            1972.0 to Within,
            2178.0 to Within,
            2179.0 to Over(104),
        )
    }

    @Test
    fun `a minimum is reached on the target and counts the surplus above it`() =
        assertStatuses(
            EnergyRule.MINIMUM,
            2475,
            2155.0 to Remaining(320),
            2474.0 to Remaining(1),
            2475.0 to Reached(0),
            2625.0 to Reached(150),
        )

    @Test
    fun `energy eaten is rounded to the kcal before comparison`() {
        assertStatuses(EnergyRule.MAXIMUM, 1950, 1949.4999 to Remaining(1), 1949.5 to Reached(0), 1950.49 to Reached(0))
        assertStatuses(EnergyRule.RANGE, 2000, 1899.5 to Within, 2100.49 to Within, 2100.5 to Over(101))
        assertStatuses(EnergyRule.MINIMUM, 2475, 2474.5 to Reached(0))
    }

    @Test
    fun `energy far above any target is over it`() =
        assertStatuses(EnergyRule.RANGE, 2000, 1e12 to Over(Int.MAX_VALUE - 2000))

    @Test
    fun `negative or non finite energy eaten is rejected`() {
        for (eaten in listOf(-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val error =
                assertThrows("eaten $eaten", IllegalArgumentException::class.java) {
                    energyStatus(EnergyRule.MAXIMUM, 2000, eaten)
                }
            assertTrue(error.message, "eatenKcal" in error.message.orEmpty())
        }
    }
}
