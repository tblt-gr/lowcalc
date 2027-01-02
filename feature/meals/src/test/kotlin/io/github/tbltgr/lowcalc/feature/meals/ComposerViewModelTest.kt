package io.github.tbltgr.lowcalc.feature.meals

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The lines of a meal, their quantities and the totals. */
internal class ComposerViewModelTest : ComposerViewModelSupport() {
    @Test
    fun aNewMealIsEmptyAndItsTotalsAreZero() {
        val composer = newMeal()

        assertEquals(ComposerStatus.READY, composer.state.value.status)
        assertEquals(emptyList<LineContent>(), composer.lines)
        assertEquals(figures(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0), composer.totals)
        assertFalse(composer.state.value.changed)
    }

    @Test
    fun theTotalsOfAMealMatchTheCalculationByHand() {
        val composer = editing()

        assertEquals("Petit-déjeuner", composer.state.value.name)
        assertEquals(listOf("60", "250", "2"), composer.quantities)
        assertEquals(BreakfastTotals, composer.totals)
        assertEquals(
            223.0,
            composer.lines
                .first()
                .figures
                ?.get(Nutrient.ENERGY),
        )
        assertFalse(composer.state.value.changed)
    }

    // Oats at 70 g: 260,4 + 115 + 144 kcal; 30,05 g of protein; 53,89 of carbs; 18,9 of fat; 7 of fibre.
    @Test
    fun aQuantityTypedOrSteppedChangesEveryTotal() {
        val composer = editing()
        val oats = composer.key(0)

        composer.increase(oats, 10.0)

        assertEquals("70", composer.quantities.first())
        assertEquals(figures(519.0, 30.0, 54.0, 19.0, 0.6, 1.0, 7.0), composer.totals)
        composer.quantity(oats, "60,0")
        assertEquals(BreakfastTotals, composer.totals)
        composer.decrease(composer.key(2), 1.0)
        assertEquals(410.0, composer.totals[Nutrient.ENERGY])
    }

    @Test
    fun aValueThatNoFoodKnowsIsUnknownAndAPartialTotalSumsWhatIsKnown() {
        val composer = newMeal()

        composer.add(Egg)

        assertEquals(figures(72.0, 6.0, 0.0, 5.0, 0.2, null, null), composer.totals)
        composer.add(Oats)
        assertEquals(1.0, composer.totals[Nutrient.FREE_SUGAR])
        assertEquals(10.0, composer.totals[Nutrient.FIBER])
    }

    @Test
    fun whileAQuantityIsEmptyOrInvalidItsLineAndEveryTotalAreUnknown() {
        val composer = editing()
        val milk = composer.key(1)

        listOf("", "  ", "0", "-1", "1,2,3", "douze", "100001").forEach { typed ->
            composer.quantity(milk, typed)

            assertNull(typed, composer.lines[1].figures)
            assertEquals(typed, NoTotals, composer.totals)
            assertEquals(typed, 223.0, composer.lines[0].figures?.get(Nutrient.ENERGY))
        }
        composer.quantity(milk, "100000")
        assertEquals(46_000.0, composer.lines[1].figures?.get(Nutrient.ENERGY))
    }

    @Test
    fun anIngredientStartsAtTheQuantityOfItsBaseAndGoesLast() {
        val composer = newMeal()

        composer.add(Milk)
        composer.add(Egg)
        composer.add(Oats)

        assertEquals(listOf(Milk.name, Egg.name, Oats.name), composer.lines.map { it.food.name })
        assertEquals(listOf("100", "1", "100"), composer.quantities)
    }

    @Test
    fun theSameFoodTwiceMakesTwoLinesOfTheirOwn() {
        val composer = newMeal()
        composer.add(Oats)
        composer.add(Oats)
        val (first, second) = composer.lines.map { it.line.key }

        composer.quantity(second, "30")
        composer.toggle(second)

        assertEquals(listOf("100", "30"), composer.quantities)
        assertEquals(listOf(false, true), composer.lines.map { it.line.expanded })
        composer.remove(first)
        assertEquals(listOf(second), composer.lines.map { it.line.key })
        assertEquals(listOf("30"), composer.quantities)
    }

    @Test
    fun aLineRemovedLeavesTheTotalsAndItsKeyIsNotGivenAgain() {
        val composer = editing()
        val egg = composer.key(2)

        composer.remove(egg)
        composer.add(Egg)

        assertTrue(composer.key(2) > egg)
        assertEquals(410.0, composer.totals[Nutrient.ENERGY])
    }

    @Test
    fun theStepsStopBeforeZeroAndAtTheMaximum() {
        val composer = newMeal()
        composer.add(Oats)
        val key = composer.key(0)

        fun steps() =
            composer.lines
                .single()
                .steps
                .last()
                .let { it.canDecrease to it.canIncrease }
        composer.quantity(key, "10")
        assertEquals(false to true, steps())
        composer.decrease(key, 10.0)
        assertEquals("10", composer.quantities.single())

        composer.quantity(key, "99990")
        assertEquals(true to true, steps())
        composer.increase(key, 10.0)
        assertEquals("100000", composer.quantities.single())
        assertEquals(true to false, steps())

        composer.quantity(key, "")
        assertEquals(false to false, steps())
        composer.increase(key, 10.0)
        assertEquals("", composer.quantities.single())
    }

    @Test
    fun aStepIsComputedInDecimalAndNoTapIsLost() {
        val composer = newMeal()
        composer.add(Oats)
        val key = composer.key(0)
        composer.quantity(key, "70,1")

        composer.decrease(key, 10.0)
        assertEquals("60,1", composer.quantities.single())

        repeat(5) { composer.increase(key, 10.0) }
        assertEquals("110,1", composer.quantities.single())
    }
}
