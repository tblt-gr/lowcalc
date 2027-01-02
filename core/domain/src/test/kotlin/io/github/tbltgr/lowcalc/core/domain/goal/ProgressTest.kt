package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.nutrition.total
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.nextDown
import kotlin.math.nextUp

class ProgressTest {
    private val empty = Progress(0.0, 0.0)
    private val full = Progress(1.0, 0.0)

    private fun salt(eaten: Double?) = progress(Nutrient.SALT, NutrientRule.MAXIMUM, 5, eaten)

    private fun energy(
        rule: NutrientRule,
        target: Int,
        eaten: Double,
    ) = progress(Nutrient.ENERGY, rule, target, eaten)

    private fun assertBar(
        filled: Double,
        surplus: Double,
        actual: Progress,
    ) {
        assertEquals("filled of $actual", filled, actual.filled, 1e-12)
        assertEquals("surplus of $actual", surplus, actual.surplus, 1e-12)
    }

    @Test
    fun `each nutrient has its rule, and total sugar none`() {
        val fixed =
            mapOf(
                Nutrient.PROTEIN to NutrientRule.MINIMUM,
                Nutrient.FAT to NutrientRule.MINIMUM,
                Nutrient.FIBER to NutrientRule.MINIMUM,
                Nutrient.CARBS to NutrientRule.REFERENCE,
                Nutrient.SALT to NutrientRule.MAXIMUM,
                Nutrient.FREE_SUGAR to NutrientRule.MAXIMUM,
                Nutrient.SUGAR to null,
            )
        val energy =
            mapOf(
                EnergyRule.MAXIMUM to NutrientRule.MAXIMUM,
                EnergyRule.RANGE to NutrientRule.RANGE,
                EnergyRule.MINIMUM to NutrientRule.MINIMUM,
            )

        for ((energyRule, expected) in energy) {
            val rules = Nutrient.entries.associateWith { it.rule(energyRule) }
            assertEquals("$energyRule", fixed + (Nutrient.ENERGY to expected), rules)
        }
    }

    @Test
    fun `below the target the bar fills in proportion`() {
        assertEquals(empty, salt(0.0))
        assertBar(0.5, 0.0, salt(2.5))
        assertEquals(full, salt(5.0))
    }

    @Test
    fun `above a maximum the whole bar is the value`() {
        assertBar(0.8, 0.2, energy(NutrientRule.MAXIMUM, 2000, 2500.0))
    }

    @Test
    fun `salt of 0,2 + 4,4 + 0,4 g has no surplus, 5,1 g has one`() {
        val day = listOf(0.2, 4.4, 0.4).map { Nutrients(mapOf(Nutrient.SALT to it)) }

        assertEquals(full, salt(day.total(Nutrient.SALT).value))
        assertBar(5 / 5.1, 1 - 5 / 5.1, salt(5.1))
    }

    @Test
    fun `the value is compared as it is displayed`() {
        assertEquals(full, salt(5.049))
        assertTrue(salt(5.05).surplus > 0)
        assertEquals(full, energy(NutrientRule.MAXIMUM, 1950, 1950.49))
        assertTrue(energy(NutrientRule.MAXIMUM, 1950, 1950.5).surplus > 0)
        assertBar(0.5, 0.0, energy(NutrientRule.MINIMUM, 2, 0.5))
        assertEquals(empty, energy(NutrientRule.MINIMUM, 2000, 0.49))
    }

    @Test
    fun `a range has a surplus above five percent of its target only`() {
        assertEquals(full, energy(NutrientRule.RANGE, 2025, 2126.0))
        assertBar(2025 / 2127.0, 1 - 2025 / 2127.0, energy(NutrientRule.RANGE, 2025, 2127.0))
        assertEquals(full, energy(NutrientRule.RANGE, 2000, 2100.0))
        assertTrue(energy(NutrientRule.RANGE, 2000, 2101.0).surplus > 0)
        assertBar(0.95, 0.0, energy(NutrientRule.RANGE, 2000, 1900.0))
    }

    @Test
    fun `protein, fat, fibre and carbs never have a surplus`() {
        val nutrients = listOf(Nutrient.PROTEIN, Nutrient.FAT, Nutrient.FIBER, Nutrient.CARBS)
        for (nutrient in nutrients) {
            for (energyRule in EnergyRule.entries) {
                val rule = checkNotNull(nutrient.rule(energyRule))
                assertEquals("$nutrient", full, progress(nutrient, rule, 100, 5000.0))
            }
        }
        assertEquals(full, energy(NutrientRule.MINIMUM, 2000, 1e12))
    }

    @Test
    fun `an unknown value gives an empty bar`() {
        for (rule in NutrientRule.entries) {
            assertEquals("$rule", empty, progress(Nutrient.SALT, rule, 5, null))
            assertEquals("$rule, target 0", empty, progress(Nutrient.SALT, rule, 0, null))
        }
    }

    @Test
    fun `with a target of 0 any value above 0 gives a full bar`() {
        for (rule in NutrientRule.entries) {
            val bar = progress(Nutrient.CARBS, rule, 0, 1.0)
            assertEquals("$rule", 1.0, bar.filled + bar.surplus, 0.0)
            assertEquals("$rule, nothing eaten", empty, progress(Nutrient.CARBS, rule, 0, 0.0))
            assertEquals("$rule, displayed as 0", empty, progress(Nutrient.CARBS, rule, 0, 0.4))
        }
        assertEquals(full, progress(Nutrient.CARBS, NutrientRule.REFERENCE, 0, 12.0))
        assertEquals(Progress(0.0, 1.0), progress(Nutrient.SALT, NutrientRule.MAXIMUM, 0, 12.0))
    }

    @Test
    fun `a surplus is drawn exactly when the energy status is over`() {
        val rules =
            mapOf(
                EnergyRule.MAXIMUM to NutrientRule.MAXIMUM,
                EnergyRule.RANGE to NutrientRule.RANGE,
                EnergyRule.MINIMUM to NutrientRule.MINIMUM,
            )
        for (target in listOf(0, 850, 1950, 2000, 2025, 2075, 2450, 4475)) {
            // Each limit and the half kcal that rounds to it or past it.
            val limits = listOf(target.toDouble(), target * 0.95, target * 1.05)
            val eaten =
                limits
                    .flatMap { limit -> (-3..3).map { limit + it * 0.5 } }
                    .flatMap { listOf(it.nextDown(), it, it.nextUp()) }
                    .filter { it >= 0 } + listOf(0.0, 1e12)
            for ((energyRule, rule) in rules) {
                for (value in eaten) {
                    assertEquals(
                        "$energyRule, target $target, eaten $value",
                        energyStatus(energyRule, target, value) is EnergyStatus.Over,
                        energy(rule, target, value).surplus > 0,
                    )
                }
            }
        }
    }

    @Test
    fun `a negative or non finite value is rejected`() {
        for (eaten in listOf(-0.1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val error = assertThrows("eaten $eaten", IllegalArgumentException::class.java) { salt(eaten) }
            assertTrue(error.message, "eaten" in error.message.orEmpty())
        }
    }
}
