package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyStatus
import io.github.tbltgr.lowcalc.core.domain.meal.MAX_QUANTITY
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.NutrientTotal
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.nutrition.rounded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.math.nextUp

class DayTotalsTest {
    private fun energy(
        kcal: Double,
        name: String = "Invented rice",
    ) = item(Nutrient.ENERGY to kcal, name = name)

    private val unknownEnergy = item(Nutrient.SALT to 1.0)

    @Test
    fun `an item is worth its values for its quantity, as its base says`() {
        val cases =
            listOf(
                item(Nutrient.ENERGY to 380.0, quantity = 80.0) to 304.0,
                item(Nutrient.ENERGY to 380.0, quantity = 80.0, base = FoodBase.ML100) to 304.0,
                item(Nutrient.ENERGY to 90.0, quantity = 2.0, base = FoodBase.PIECE) to 180.0,
            )

        for ((item, kcal) in cases) {
            assertEquals("$item", Nutrients(mapOf(Nutrient.ENERGY to kcal)), item.eaten)
        }
    }

    @Test
    fun `an item without a valid quantity can be held but nothing of it is eaten`() {
        for (quantity in listOf(Double.NaN, Double.POSITIVE_INFINITY, 0.0, -1.0, MAX_QUANTITY.nextUp())) {
            val item = item(Nutrient.ENERGY to 100.0, quantity = quantity)

            assertThrows("$quantity", IllegalArgumentException::class.java) { item.eaten }
        }
    }

    @Test
    fun `nothing is rounded before the sum of a meal or of a day`() {
        val carbs = item(Nutrient.CARBS to 33.4)
        val day = day(slot("Matin", carbs), slot("Midi", carbs), slot("Soir", carbs))

        assertEquals(100.0, Nutrient.CARBS.rounded(day.total(Nutrient.CARBS).value!!), 0.0)
        assertEquals(100.0, Nutrient.CARBS.rounded(meal(carbs, carbs, carbs).total(Nutrient.CARBS).value!!), 0.0)
    }

    @Test
    fun `500 ml at 523,3 kcal per 100 ml display as 2617`() {
        val drink = item(Nutrient.ENERGY to 523.3, quantity = 500.0, base = FoodBase.ML100)

        val total = day(slot("Soir", drink)).total(Nutrient.ENERGY)

        assertEquals(2617.0, Nutrient.ENERGY.rounded(total.value!!), 0.0)
    }

    @Test
    fun `an unknown value is left out of a total and counted`() {
        val day = day(slot("Matin", energy(100.0), unknownEnergy), slot("Midi"), slot("Soir", energy(50.0)))

        assertEquals(NutrientTotal(150.0, 1), day.total(Nutrient.ENERGY))
    }

    @Test
    fun `a total with no known value has no value, one without food is 0`() {
        assertEquals(NutrientTotal(null, 1), day(slot("Matin", unknownEnergy)).total(Nutrient.ENERGY))
        assertEquals(NutrientTotal(0.0, 0), day(slot("Matin")).total(Nutrient.ENERGY))
        assertEquals(NutrientTotal(null, 1), meal(unknownEnergy).total(Nutrient.ENERGY))
    }

    @Test
    fun `the energy status is that of the total against the target and rule of the day`() {
        val slots = arrayOf(slot("Matin", energy(1500.0)), slot("Midi", energy(700.0)))

        assertEquals(EnergyStatus.Over(200), day(*slots).energyStatus())
        assertEquals(EnergyStatus.Remaining(2000), day(slot("Matin")).energyStatus())
    }

    @Test
    fun `the status rounds the sum of the energy, not each item`() {
        val day = day(slot("Matin", energy(33.4), energy(33.4), energy(33.4)))

        assertEquals(EnergyStatus.Remaining(1900), day.energyStatus())
    }

    @Test
    fun `the status follows the energy rule of the day`() {
        fun status(
            rule: EnergyRule,
            kcal: Double,
        ) = day(slot("Matin", energy(kcal)), targets = TARGETS.copy(energyRule = rule)).energyStatus()

        assertEquals(EnergyStatus.Within, status(EnergyRule.RANGE, 2050.0))
        assertEquals(EnergyStatus.Reached(150), status(EnergyRule.MINIMUM, 2150.0))
    }

    @Test
    fun `only the known energy counts in the status`() {
        val day = day(slot("Matin", energy(1500.0), unknownEnergy))

        assertEquals(EnergyStatus.Remaining(500), day.energyStatus())
    }

    private val day = day(slot("Matin", energy(600.0)), slot("Dîner", energy(900.0)), slot("Soir"))

    @Test
    fun `the status with a meal leaves out the one it replaces`() {
        assertEquals(EnergyStatus.Remaining(1000), day.energyStatusWith("Dîner", meal(energy(400.0))))
    }

    @Test
    fun `the status with a meal adds it on an empty slot`() {
        assertEquals(EnergyStatus.Remaining(100), day.energyStatusWith("Soir", meal(energy(400.0))))
    }

    @Test
    fun `the status with a meal adds it on a slot that the day does not have`() {
        assertEquals(EnergyStatus.Remaining(100), day.energyStatusWith("Collation", meal(energy(400.0))))
    }

    @Test
    fun `the replaced slot is found by its normalised name`() {
        assertEquals(EnergyStatus.Remaining(1000), day.energyStatusWith("  diner ", meal(energy(400.0))))
    }
}
