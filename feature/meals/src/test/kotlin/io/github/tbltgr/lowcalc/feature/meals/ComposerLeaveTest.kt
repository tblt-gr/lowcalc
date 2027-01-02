package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

private const val ARCHIVE_TITLE = "Archiver «\u00A0Petit-déjeuner\u00A0»\u00A0?"
private const val ARCHIVE_MESSAGE =
    "Il disparaît de tes repas. Les journées passées ne changent pas, et tu peux le restaurer depuis Réglages."

/** Leaving the composer, archiving from it, and what rotation and the death of the process keep. */
internal class ComposerLeaveTest : ComposerRouteTest() {
    private fun close() {
        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.waitForIdle()
    }

    private fun back() {
        // What was just typed is not yet taken into account.
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun aMealLeftUnchangedAsksNothing() {
        show(id = 1)

        close()

        compose.onNodeWithText(LEAVE_TITLE).assertDoesNotExist()
        assertEquals(listOf("close"), calls)
    }

    @Test
    fun aMealRetypedAsItWasAsksNothingAndSaysNothingOfChanges() {
        show(id = 1)
        type(MEAL_NAME, "Petit-déjeuner ")
        type(OATS_QUANTITY, "60,0")
        compose.onNodeWithText("Archiver").performScrollTo().performClick()
        compose.onNodeWithText(ARCHIVE_MESSAGE).assertIsDisplayed()
        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        close()

        compose.onNodeWithText(LEAVE_TITLE).assertDoesNotExist()
        assertEquals(listOf("close"), calls)
    }

    @Test
    fun leavingWithChangesAsksAndContinuerStays() {
        show(id = 1)
        type(MEAL_NAME, "Goûter")

        close()

        compose.onNodeWithText(LEAVE_TITLE).assertIsDisplayed()
        compose.onNodeWithText("Ils ne seront pas enregistrés.").assertIsDisplayed()
        compose.onNodeWithText("Continuer").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(LEAVE_TITLE).assertDoesNotExist()
        assertEquals("Goûter", typed(MEAL_NAME))
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun backAsksTooAndAbandonnerWritesNothing() {
        show()
        type(MEAL_NAME, "Goûter")

        back()
        compose.onNodeWithText("Abandonner").performClick()
        compose.waitForIdle()

        assertEquals(listOf("close"), calls)
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun theArchiveButtonAsksThenArchivesOnce() {
        show(id = 1)

        compose.onNodeWithText("Archiver").performScrollTo().performClick()

        compose.onNodeWithText(ARCHIVE_TITLE).assertIsDisplayed()
        compose.onNodeWithText(ARCHIVE_MESSAGE).assertIsDisplayed()
        // The sheet has its own window: a second tap can come before it is gone.
        val confirm =
            compose
                .onAllNodes(hasText("Archiver"))
                .fetchSemanticsNodes()
                .last()
                .config
                .getOrNull(SemanticsActions.OnClick)!!
                .action!!
        compose.runOnUiThread { repeat(2) { assertTrue(confirm()) } }
        compose.waitForIdle()
        assertEquals(listOf("archive 1"), repository.writes)
        assertEquals(listOf("archived 1 Petit-déjeuner"), calls)
    }

    @Test
    fun theSheetSaysThatChangesAreNotSaved() {
        show(id = 1)
        type(MEAL_NAME, "Goûter")

        compose.onNodeWithText("Archiver").performScrollTo().performClick()

        // The stored name, not the one typed.
        compose.onNodeWithText(ARCHIVE_TITLE).assertIsDisplayed()
        compose
            .onNodeWithText("$ARCHIVE_MESSAGE Tes changements ne seront pas enregistrés.")
            .assertIsDisplayed()
    }

    @Test
    fun aMealRemovedWhileItIsOpenSaysSo() {
        show(id = 1)

        compose.runOnUiThread { repository.delete(1) }
        compose.waitForIdle()

        compose.onNodeWithText("Ce repas n’existe plus.").assertIsDisplayed()
        compose.onNodeWithText(SAVE_MEAL).assertDoesNotExist()
        close()
        assertEquals(listOf("close"), calls)
    }

    @Test
    fun aMealThatCannotBeReadSaysSo() {
        repository.readFailure = IllegalStateException("damaged database")

        show(id = 1)

        compose.onNodeWithText("Le repas n’a pas pu être lu.").assertIsDisplayed()
    }

    private fun changeTheMeal() {
        show(id = 1)
        type(MEAL_NAME, "Goûter")
        type(OATS_QUANTITY, "75")
        type(MILK_QUANTITY, "")
        talkBackRemoves("Œuf")
        onViewModel { scanned(Oats.id) }
        onViewModel {
            toggle(
                state.value.lines
                    .first()
                    .key,
            )
        }
    }

    private fun assertTheMealAsChanged() {
        assertEquals("Goûter", typed(MEAL_NAME))
        field(MILK_QUANTITY).assertExists()
        field(EGG_QUANTITY).assertDoesNotExist()
        val oats = compose.onAllNodes(hasText(OATS_QUANTITY)).fetchSemanticsNodes()
        assertEquals(
            listOf("75", "100"),
            oats.map { it.config[SemanticsProperties.EditableText].text },
        )
        compose.onNodeWithContentDescription("Retirer, Flocons d’avoine").assertExists()
        assertTotals("Énergie\u00A0: inconnu")
    }

    @Test
    fun theNameTheIngredientsAndTheQuantitiesSurviveARotation() {
        changeTheMeal()

        rotate()

        assertTheMealAsChanged()
    }

    @Test
    fun theySurviveTheDeathOfTheProcessToo() {
        changeTheMeal()

        killTheProcess()

        assertTheMealAsChanged()
    }

    // The meal is not read again: the food comes with the archived ones.
    @Test
    fun anArchivedIngredientIsStillThereAfterTheDeathOfTheProcess() {
        foods.put(Egg.copy(archivedAt = Instant.EPOCH))
        show(id = 1)

        killTheProcess()

        assertEquals("2", typed(EGG_QUANTITY))
        assertTotals("Énergie\u00A0: 482 kilocalories")
    }

    @Test
    fun theCursorAndTheFocusComeBack() {
        show(id = 1)
        field(OATS_QUANTITY).performClick()
        type(OATS_QUANTITY, "75")
        field(OATS_QUANTITY).performClick()

        killTheProcess()

        field(OATS_QUANTITY).assertIsFocused()
    }
}
