package io.github.tbltgr.lowcalc.feature.meals

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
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
