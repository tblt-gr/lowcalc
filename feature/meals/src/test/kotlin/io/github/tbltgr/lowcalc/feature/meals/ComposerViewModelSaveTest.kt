package io.github.tbltgr.lowcalc.feature.meals

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Saving a meal, and what the death of the process keeps of it. */
internal class ComposerViewModelSaveTest : ComposerViewModelSupport() {
    @Test
    fun savingANewMealWritesItAndEndsTheComposer() {
        val composer = newMeal()
        composer.name("  Goûter ")
        composer.add(Oats)
        composer.quantity(composer.key(0), "45,5")

        composer.save()

        val draft = SavedMealDraft("  Goûter ", listOf(MealIngredient(Oats, 45.5)))
        assertEquals(listOf(null to draft), repository.saved)
        assertEquals(ComposerDone.Saved, composer.state.value.done)
    }

    @Test
    fun savingAStoredMealWritesOverItInItsOrder() {
        val composer = editing()
        composer.remove(composer.key(1))
        composer.add(Milk)

        composer.save()

        val (id, draft) = repository.saved.single()
        assertEquals(1L, id)
        assertEquals(listOf(Oats.id, Egg.id, Milk.id), draft.ingredients.map { it.food.id })
        assertEquals(listOf(60.0, 2.0, 100.0), draft.ingredients.map { it.quantity })
    }

    @Test
    fun nothingIsSavedWithoutANameOrAnIngredient() {
        val composer = newMeal()

        composer.save()

        assertEquals(emptyList<Any>(), repository.saved)
        assertEquals(NameError.BLANK, composer.state.value.content.nameError)
        assertTrue(composer.state.value.content.hasNoIngredient)
        assertTrue(composer.state.value.tried)
        assertEquals(ComposerTarget.Name, composer.state.value.attention)

        composer.attended()
        composer.name("Goûter")
        composer.save()

        assertEquals(ComposerTarget.Add, composer.state.value.attention)
        assertEquals(emptyList<Any>(), repository.saved)
    }

    @Test
    fun aNameOfMoreThan200CharactersIsNotSaved() {
        val composer = editing()
        composer.name("a".repeat(201))

        composer.save()

        assertEquals(NameError.TOO_LONG, composer.state.value.content.nameError)
        assertEquals(emptyList<Any>(), repository.saved)
    }

    @Test
    fun anInvalidQuantityIsNotSavedAndTheFirstOneIsPointedAt() {
        val composer = editing()
        composer.quantity(composer.key(1), "100000,5")
        composer.quantity(composer.key(2), "")

        composer.save()

        assertEquals(emptyList<Any>(), repository.saved)
        assertEquals(
            listOf(null, LineError.ABOVE_MAXIMUM, LineError.NOT_ABOVE_ZERO),
            composer.lines.map { it.error },
        )
        assertEquals(ComposerTarget.Quantity(composer.key(1)), composer.state.value.attention)
    }

    @Test
    fun aFailedSaveIsSaidAndCanBeTriedAgain() {
        val composer = editing()
        repository.writeFailure = IllegalStateException("disk is full")

        composer.save()

        assertEquals(ComposerFailure.SAVE, composer.state.value.failure)
        assertEquals(1, composer.state.value.failures)
        assertFalse(composer.state.value.busy)
        assertNull(composer.state.value.done)

        repository.writeFailure = null
        composer.save()

        assertEquals(ComposerDone.Saved, composer.state.value.done)
    }

    @Test
    fun aSaveAskedTwiceWritesOnce() {
        val composer = editing()
        val gate = held()

        composer.save()
        composer.save()
        composer.leave()
        gate.complete(Unit)

        assertEquals(1, repository.saved.size)
        assertEquals(ComposerDone.Saved, composer.state.value.done)
    }

    @Test
    fun theLinesTheirQuantitiesAndTheNameSurviveTheDeathOfTheProcess() {
        val handle = SavedStateHandle()
        val composer = newMeal(handle)
        composer.name("Goûter")
        composer.add(Oats)
        composer.add(Oats)
        composer.add(Egg)
        composer.quantity(composer.key(1), "12,")
        composer.toggle(composer.key(2))
        composer.quantity(composer.key(0), "")
        composer.save()

        val restored = newMeal(handle.restored())

        assertEquals("Goûter", restored.state.value.name)
        assertEquals(listOf("", "12,", "1"), restored.quantities)
        assertEquals(composer.lines.map { it.line }, restored.lines.map { it.line })
        assertTrue(restored.state.value.tried)
        assertTrue(restored.state.value.changed)
        restored.add(Milk)
        assertEquals(listOf(0L, 1L, 2L, 3L), restored.lines.map { it.line.key })
        assertEquals(
            FoodBase.ML100,
            restored.lines
                .last()
                .food.base,
        )
    }

    @Test
    fun aStoredMealComesBackAsTypedNotAsStored() {
        val handle = SavedStateHandle(mapOf("id" to 1L))
        val composer = editing(handle)
        composer.quantity(composer.key(0), "80")

        val restored = editing(handle.restored())

        assertEquals(listOf("80", "250", "2"), restored.quantities)
        assertTrue(restored.state.value.changed)
        restored.quantity(restored.key(0), "60")
        assertFalse(restored.state.value.changed)
    }
}
