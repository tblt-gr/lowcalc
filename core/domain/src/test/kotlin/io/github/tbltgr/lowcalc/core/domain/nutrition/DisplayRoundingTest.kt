package io.github.tbltgr.lowcalc.core.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayRoundingTest {
    // Compared as exact doubles: a step of 0.1 must give the double that is written 0.3, not a neighbour.
    private fun assertRounds(
        nutrient: Nutrient,
        vararg cases: Pair<Double, Double>,
    ) {
        for ((value, expected) in cases) {
            assertEquals("$nutrient $value", expected.toString(), nutrient.rounded(value).toString())
        }
    }

    @Test
    fun `salt is rounded to a tenth of a gram, halves up`() {
        assertRounds(
            Nutrient.SALT,
            0.0 to 0.0,
            0.04 to 0.0,
            0.05 to 0.1,
            0.1 + 0.2 to 0.3,
            0.15 to 0.2,
            // 1.05 in decimal, held just below it.
            0.7 + 0.35 to 1.1,
            0.2 + 4.4 + 0.4 to 5.0,
            5.04 to 5.0,
        )
    }

    @Test
    fun `everything else is rounded to a whole number, halves up`() {
        for (nutrient in Nutrient.entries - Nutrient.SALT) {
            assertRounds(
                nutrient,
                0.0 to 0.0,
                0.49 to 0.0,
                0.5 to 1.0,
                2.5 to 3.0,
                // 232.5 in decimal, held just below it.
                2.0 * 116.25 to 233.0,
            )
        }
    }

    @Test
    fun `a very large value does not overflow`() {
        for (nutrient in Nutrient.entries) {
            assertRounds(
                nutrient,
                3_000_000_000.0 to 3_000_000_000.0,
                1e300 to 1e300,
                Double.MAX_VALUE to Double.MAX_VALUE,
                4_503_599_627_370_497.0 to 4_503_599_627_370_497.0,
            )
        }
    }
}
