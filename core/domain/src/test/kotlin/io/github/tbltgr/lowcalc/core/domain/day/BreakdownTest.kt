package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Test

private const val EXACT = 1e-12

class BreakdownTest {
    private fun energy(kcal: Double) = item(Nutrient.ENERGY to kcal)

    private fun check(
        breakdown: Breakdown,
        target: Double,
        vararg parts: Double,
    ) {
        assertEquals("$breakdown", parts.size, breakdown.parts.size)
        parts.forEachIndexed { index, part -> assertEquals("$breakdown", part, breakdown.parts[index], EXACT) }
        assertEquals("$breakdown", target, breakdown.target, EXACT)
    }

    @Test
    fun `under the target, the whole bar is the target`() {
        val day = day(slot("Matin", energy(500.0)), slot("Midi", energy(300.0), energy(200.0)))

        check(day.breakdown(Nutrient.ENERGY), target = 1.0, 0.25, 0.25)
    }

    @Test
    fun `over the target, the whole bar is the total`() {
        val day = day(slot("Matin", energy(1500.0)), slot("Midi", energy(1000.0)))

        check(day.breakdown(Nutrient.ENERGY), target = 0.8, 0.6, 0.4)
    }

    @Test
    fun `each slot has its part, an empty one 0, however many there are`() {
        val day =
            day(
                slot("Matin", energy(200.0)),
                slot("Midi"),
                slot("Goûter", energy(400.0)),
                slot("Soir", energy(600.0)),
                slot("Nuit"),
                slot("Collation", energy(800.0)),
            )

        check(day.breakdown(Nutrient.ENERGY), target = 1.0, 0.1, 0.0, 0.2, 0.3, 0.0, 0.4)
    }

    @Test
    fun `no amount is rounded before the bar is cut`() {
        val carbs = item(Nutrient.CARBS to 33.4)
        val day = day(slot("Matin", carbs, carbs), slot("Midi", carbs))

        check(day.breakdown(Nutrient.CARBS), target = 1.0, 66.8 / 240, 33.4 / 240)
    }

    @Test
    fun `an unknown value has a part of 0`() {
        val unknown = item(Nutrient.ENERGY to 100.0)
        val day = day(slot("Matin", item(Nutrient.SALT to 1.0), unknown), slot("Midi", unknown))

        check(day.breakdown(Nutrient.SALT), target = 1.0, 0.2, 0.0)
    }

    @Test
    fun `with a target of 0, the total fills the bar and the target stands at 0`() {
        val day = day(slot("Matin", item(Nutrient.CARBS to 30.0)), targets = TARGETS.copy(carbsG = 0))

        check(day.breakdown(Nutrient.CARBS), target = 0.0, 1.0)
    }

    @Test
    fun `with a target of 0 and nothing eaten, the bar is empty`() {
        val day = day(slot("Matin"), targets = TARGETS.copy(carbsG = 0))

        check(day.breakdown(Nutrient.CARBS), target = 0.0, 0.0)
    }

    @Test
    fun `a day without meal has parts of 0 and its target at the end of the bar`() {
        check(day(slot("Matin"), slot("Midi")).breakdown(Nutrient.ENERGY), target = 1.0, 0.0, 0.0)
        check(day().breakdown(Nutrient.ENERGY), target = 1.0)
    }

    @Test
    fun `total sugar has no target, and stands at 0`() {
        val day = day(slot("Matin", item(Nutrient.SUGAR to 30.0)), slot("Midi", item(Nutrient.SUGAR to 10.0)))

        check(day.breakdown(Nutrient.SUGAR), target = 0.0, 0.75, 0.25)
    }
}
