package io.github.tbltgr.lowcalc.feature.meals

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The composer against the stored foods, and what a scan or the picker adds. */
internal class ComposerViewModelFoodsTest : ComposerViewModelSupport() {
    @Test
    fun aFoodRenamedOrCompletedMeanwhileIsShownAsStored() {
        val composer = editing()

        foods.put(Egg.copy(name = "Œuf de poule"))
        foods.put(food(1, "Avoine", *macros(400.0, 13.5, 58.7, 7.0)))

        assertEquals(listOf("Avoine", Milk.name, "Œuf de poule"), composer.lines.map { it.food.name })
        assertEquals(
            240.0,
            composer.lines
                .first()
                .figures
                ?.get(Nutrient.ENERGY),
        )
        assertFalse(composer.state.value.changed)
    }

    @Test
    fun aFoodArchivedMeanwhileStaysInTheMealAndIsSaved() {
        val composer = editing()
        foods.put(food(2, Milk.name, *macros(46.0, 3.2, 4.8, 1.6), base = FoodBase.ML100, archived = true))

        composer.save()

        assertEquals(
            listOf(1L, 2L, 3L),
            repository.saved
                .single()
                .second.ingredients
                .map { it.food.id },
        )
    }

    @Test
    fun aMealWhoseFoodIsArchivedOpensWithIt() {
        foods.put(food(3, Egg.name, *macros(72.0, 6.3, 0.4, 5.0), base = FoodBase.PIECE, archived = true))

        val composer = editing()

        assertEquals(3, composer.lines.size)
    }

    @Test
    fun aBaseChangedMeanwhileStartsItsQuantityOver() {
        val composer = newMeal()
        composer.add(Oats)
        composer.quantity(composer.key(0), "30")

        foods.put(food(1, Oats.name, base = FoodBase.PIECE))

        assertEquals("1", composer.quantities.single())
        assertEquals(
            FoodBase.PIECE,
            composer.lines
                .single()
                .food.base,
        )
    }

    @Test
    fun aBaseChangedWhileTheProcessWasDeadStartsItsQuantityOverToo() {
        val handle = SavedStateHandle()
        val composer = newMeal(handle)
        composer.add(Oats)
        composer.quantity(composer.key(0), "30")
        val kept = handle.restored()
        foods.put(food(1, Oats.name, base = FoodBase.PIECE))

        assertEquals("1", newMeal(kept).quantities.single())
    }

    @Test
    fun aScannedFoodAddsOneLineAtItsDefaultQuantity() {
        val composer = editing()

        composer.scanned(Oats.id)

        assertEquals(listOf("60", "250", "2", "100"), composer.quantities)
        assertEquals(composer.key(3), composer.state.value.reveal)
    }

    @Test
    fun aFoodScannedASecondTimeAddsASecondLine() {
        val composer = newMeal()

        composer.scanned(Egg.id)
        composer.scanned(Egg.id)

        assertEquals(listOf("1", "1"), composer.quantities)
    }

    // The scan may just have created it: the line waits for the food to be read.
    @Test
    fun aScannedFoodNotReadYetGetsItsQuantityOnceItIs() {
        val composer = newMeal()

        composer.scanned(9)

        assertEquals(emptyList<LineContent>(), composer.lines)
        assertEquals(NoTotals, composer.totals)
        assertTrue(composer.state.value.changed)
        composer.name("Goûter")
        composer.save()
        assertEquals(emptyList<Any>(), repository.saved)

        foods.put(food(9, "Compote", base = FoodBase.PIECE))

        assertEquals(listOf("1"), composer.quantities)
    }

    @Test
    fun aScannedIncompleteFoodIsAddedAndKeepsTheMealFromBeingSaved() {
        foods.put(food(9, "Soupe", Nutrient.ENERGY to 40.0))
        val composer = editing()
        composer.scanned(9)

        composer.save()

        assertEquals(LineError.INCOMPLETE_FOOD, composer.lines.last().error)
        assertEquals(ComposerTarget.Quantity(composer.key(3)), composer.state.value.attention)
        assertEquals(emptyList<Any>(), repository.saved)
    }

    @Test
    fun anIncompleteFoodCannotBePicked() {
        val soup = food(9, "Soupe", Nutrient.ENERGY to 40.0)
        foods.put(soup)
        val composer = newMeal()

        composer.add(soup)

        assertEquals(emptyList<LineContent>(), composer.lines)
        assertTrue(composer.state.value.picking)
    }

    @Test
    fun aFoodPickedTwiceInARowIsAddedOnce() {
        val composer = newMeal()
        composer.openPicker()

        composer.pick(Oats)
        composer.pick(Oats)

        assertEquals(1, composer.lines.size)
        assertFalse(composer.state.value.picking)
    }
}
