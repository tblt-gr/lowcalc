package io.github.tbltgr.lowcalc.feature.meals

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Leaving the composer, archiving its meal, and a meal that is gone or cannot be read. */
internal class ComposerViewModelLeaveTest : ComposerViewModelSupport() {
    @Test
    fun leavingUnchangedAsksNothing() {
        val composer = editing()

        composer.leave()

        assertFalse(composer.state.value.asksLeave)
        assertEquals(ComposerDone.Left, composer.state.value.done)
    }

    @Test
    fun aNewMealLeftAsItCameAsksNothing() {
        val composer = newMeal()

        composer.leave()

        assertEquals(ComposerDone.Left, composer.state.value.done)
    }

    @Test
    fun leavingWithChangesAsksAndAbandonWritesNothing() {
        val composer = editing()
        composer.remove(composer.key(0))

        composer.leave()

        assertTrue(composer.state.value.asksLeave)
        assertNull(composer.state.value.done)
        composer.stay()
        assertFalse(composer.state.value.asksLeave)
        composer.leave()
        composer.abandon()
        assertEquals(ComposerDone.Left, composer.state.value.done)
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun aLineUnfoldedIsNoChange() {
        val composer = editing()

        composer.toggle(composer.key(0))
        composer.leave()

        assertEquals(ComposerDone.Left, composer.state.value.done)
    }

    @Test
    fun whatASaveWouldWriteAsBeforeAsksNothing() {
        val composer = editing()
        composer.name(" Petit-déjeuner ")
        composer.quantity(composer.key(0), "60,0")
        composer.quantity(composer.key(1), " 250.")
        composer.quantity(composer.key(2), "02")

        composer.leave()

        assertFalse(composer.state.value.asksLeave)
        assertEquals(ComposerDone.Left, composer.state.value.done)
    }

    @Test
    fun aNewMealWithOnlyASpaceForItsNameAsksNothing() {
        val composer = newMeal()
        composer.name(" ")

        composer.leave()

        assertEquals(ComposerDone.Left, composer.state.value.done)
    }

    @Test
    fun whatASaveWouldWriteOtherwiseOrCouldNotWriteStillAsks() {
        val changes =
            mapOf<String, ComposerViewModel.() -> Unit>(
                "another name" to { name("Petit-déjeuner 2") },
                "no name" to { name("") },
                "another quantity" to { quantity(key(0), "60,5") },
                "no quantity" to { quantity(key(0), "") },
                "no number" to { quantity(key(0), "60x") },
                "a line added" to { add(Oats) },
                "a line removed" to { remove(key(2)) },
                "lines in another order" to {
                    remove(key(0))
                    add(Oats)
                    quantity(key(2), "60")
                },
            )

        changes.forEach { (what, change) ->
            val composer = editing()
            composer.change()

            composer.leave()

            assertTrue(what, composer.state.value.asksLeave)
        }
    }

    // A stored quantity that is no number opens as an empty field.
    @Test
    fun aTextTypedWhereTheStoredQuantityCouldNotBeShownStillAsks() {
        val damaged = meal(2, "Reste", MealIngredient(Oats, Double.NaN))
        val handle = SavedStateHandle(mapOf("id" to 2L))
        val composer = ComposerViewModel(FakeSavedMealRepository(damaged), foods, handle)
        composer.quantity(composer.key(0), "60x")

        composer.leave()

        assertTrue(composer.state.value.asksLeave)
    }

    @Test
    fun archivingAsksThenWritesOnce() {
        val composer = editing()
        composer.name("Autre nom")

        composer.askToArchive()
        assertTrue(composer.state.value.asksArchive)
        composer.confirmArchive()
        composer.confirmArchive()

        assertEquals(listOf("archive 1"), repository.writes)
        assertEquals(ComposerDone.Archived(ArchivedMeal(1, "Petit-déjeuner")), composer.state.value.done)
    }

    @Test
    fun aNewMealHasNothingToArchive() {
        val composer = newMeal()

        composer.askToArchive()

        assertFalse(composer.state.value.asksArchive)
    }

    @Test
    fun aFailedArchiveIsSaid() {
        val composer = editing()
        repository.writeFailure = SQLException("disk is full")

        composer.askToArchive()
        composer.confirmArchive()

        assertEquals(ComposerFailure.OPERATION, composer.state.value.failure)
        assertNull(composer.state.value.done)
        assertFalse(composer.state.value.busy)
    }

    @Test
    fun aMealArchivedWhileItIsOpenIsNoLongerOfferedTheArchive() {
        val composer = editing()
        composer.askToArchive()

        runBlocking { repository.archive(1) }

        assertTrue(composer.state.value.archived)
        assertFalse(composer.state.value.asksArchive)
        assertEquals(ComposerStatus.READY, composer.state.value.shownStatus)
    }

    @Test
    fun aMealRemovedWhileItIsOpenIsGoneAndLeftWithoutAsking() {
        val composer = editing()
        composer.name("Autre nom")

        repository.delete(1)

        assertEquals(ComposerStatus.GONE, composer.state.value.shownStatus)
        composer.leave()
        assertEquals(ComposerDone.Left, composer.state.value.done)
    }

    @Test
    fun aMealThatDoesNotExistIsGone() {
        val composer = editing(SavedStateHandle(mapOf("id" to 7L)))

        assertEquals(ComposerStatus.GONE, composer.state.value.shownStatus)
    }

    @Test
    fun aMealThatCannotBeReadIsSaid() {
        repository.readFailure = SQLException("damaged database")

        assertEquals(ComposerStatus.UNREADABLE, editing().state.value.shownStatus)
    }

    @Test
    fun foodsThatCannotBeReadAfterTheProcessDiedAreSaid() {
        val handle = SavedStateHandle()
        newMeal(handle).add(Oats)
        foods.readFailure = SQLException("damaged database")

        assertEquals(ComposerStatus.UNREADABLE, newMeal(handle.restored()).state.value.shownStatus)
    }

    @Test
    fun theOpenSheetsAndThePickerSurviveTheDeathOfTheProcess() {
        val handle = SavedStateHandle(mapOf("id" to 1L))
        editing(handle).askToArchive()
        assertTrue(editing(handle.restored()).state.value.asksArchive)

        val other = SavedStateHandle()
        val composer = newMeal(other)
        composer.name("Goûter")
        composer.leave()
        assertTrue(newMeal(other.restored()).state.value.asksLeave)

        composer.stay()
        composer.openPicker()
        assertTrue(newMeal(other.restored()).state.value.picking)
    }
}
