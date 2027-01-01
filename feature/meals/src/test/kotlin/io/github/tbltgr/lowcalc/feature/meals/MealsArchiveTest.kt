package io.github.tbltgr.lowcalc.feature.meals

import android.database.SQLException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Archiving, its confirmation and its undo. */
internal class MealsArchiveTest : MealsRouteTest() {
    @Test
    fun aSwipeToTheLeftAsksBeforeArchiving() {
        show()

        row("Porridge").performTouchInput { swipeLeft() }

        compose.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
        compose
            .onNodeWithText(
                "Il disparaît de tes repas. Les journées passées ne changent pas, " +
                    "et tu peux le restaurer depuis Réglages.",
            ).assertIsDisplayed()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun cancellingTheSheetWritesNothing() {
        show()
        askToArchive("Porridge")

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        compose.onNodeWithText(SHEET_TITLE).assertDoesNotExist()
        assertEquals(emptyList<String>(), repository.writes)
    }

    // Out of the list for a search or a change made elsewhere, then back.
    @Test
    fun theSheetOfAMealThatLeftTheListDoesNotComeBackWithIt() {
        show()
        askToArchive("Porridge")
        compose.runOnUiThread { runBlocking { repository.archive(1) } }
        compose.waitForIdle()
        compose.onNodeWithText(SHEET_TITLE).assertDoesNotExist()

        compose.runOnUiThread { runBlocking { repository.restore(1) } }
        compose.waitForIdle()

        row("Porridge").assertIsDisplayed()
        compose.onNodeWithText(SHEET_TITLE).assertDoesNotExist()
    }

    // After the death of the process, the sheet is restored before the meals are read again.
    @Test
    fun theSheetRestoredWhileTheMealsLoadIsShownOnceTheyAreRead() {
        val restoration = StateRestorationTester(compose)
        val read = MealsUiState(list = MealList.Loaded("", listOf(MealRow(1, "Porridge", 1.0, 1.0, 1.0, 1.0))))
        var state by mutableStateOf(read)
        restoration.setContent {
            LowCalcTheme(darkTheme = false) { MealsScreen(state, {}, { _, _ -> }, {}, {}, {}, {}, {}) }
        }
        askToArchive("Porridge")
        compose.runOnIdle { state = MealsUiState() }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(SHEET_TITLE).assertDoesNotExist()

        compose.runOnIdle { state = read }

        compose.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
    }

    @Test
    fun aReadThatFailsWhileTheSheetIsOpenClosesIt() {
        show()
        askToArchive("Porridge")

        compose.runOnUiThread { repository.breakReads(SQLException("damaged database")) }
        compose.waitForIdle()

        compose.onNodeWithText(SHEET_TITLE).assertDoesNotExist()
        compose.onNodeWithText("Les repas n’ont pas pu être lus.").assertIsDisplayed()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun aSecondTapOnArchiveDoesNothing() {
        show()
        askToArchive("Porridge")
        val confirm =
            compose
                .onNodeWithText("Archiver")
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsActions.OnClick)!!
                .action!!

        compose.runOnUiThread { repeat(2) { assertTrue(confirm()) } }
        compose.waitForIdle()

        assertEquals(listOf("archive 1"), repository.writes)
    }

    @Test
    fun theMessageOfAnArchivingUndoesItAndGoes() {
        show()
        archive("Porridge")
        compose.onNodeWithText(ARCHIVED).assertIsDisplayed()

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        row("Porridge").assertIsDisplayed()
        compose.onNodeWithText(ARCHIVED).assertDoesNotExist()
    }

    @Test
    fun theMessageGoesAfterFiveSeconds() {
        show()
        askToArchive("Porridge")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Archiver").performClick()
        compose.mainClock.advanceTimeBy(4_500)
        compose.onNodeWithText(ARCHIVED).assertIsDisplayed()

        compose.mainClock.advanceTimeBy(1_000)

        compose.onNodeWithText(ARCHIVED).assertDoesNotExist()
        assertEquals(setOf(1L), repository.archivedIds)
    }

    @Test
    fun afterTwoArchivingsUndoRestoresTheSecondOnly() {
        show()
        archive("Porridge")
        archive("Salade")

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        row("Salade").assertIsDisplayed()
        row("Porridge").assertDoesNotExist()
        assertEquals(setOf(1L), repository.archivedIds)
    }

    @Test
    fun theSheetAndTheSearchSurviveARecreation() {
        val restoration = StateRestorationTester(compose)
        val viewModel = MealsViewModel(repository, SavedStateHandle())
        restoration.setContent { LowCalcTheme(darkTheme = false) { MealsRoute(viewModel = viewModel) } }
        compose.onNodeWithText(SEARCH).performTextInput("porr")
        askToArchive("Porridge")

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("porr").assertIsDisplayed()
        compose.onNodeWithText(SHEET_TITLE).assertIsDisplayed()
        compose.onNodeWithText("Archiver").performClick()
        compose.waitForIdle()
        assertEquals(listOf("archive 1"), repository.writes)
    }

    @Test
    fun theMessageSurvivesARecreationAndRestoresItsMeal() {
        val restoration = StateRestorationTester(compose)
        val viewModel = MealsViewModel(repository, SavedStateHandle())
        restoration.setContent { LowCalcTheme(darkTheme = false) { MealsRoute(viewModel = viewModel) } }
        archive("Porridge")

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        row("Porridge").assertIsDisplayed()
    }

    @Test
    fun aFailedArchiveIsSaidAndAnnounced() {
        show()
        repository.writeFailure = SQLException("disk is full")

        archive("Porridge")

        compose.onNodeWithText(FAILED).assertIsDisplayed().assert(isAnnounced)
        row("Porridge").assertIsDisplayed()
        compose.onNodeWithText(ARCHIVED).assertDoesNotExist()
    }

    @Test
    fun aFailedUndoIsSaid() {
        show()
        archive("Porridge")
        repository.writeFailure = SQLException("disk is full")

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        compose.onNodeWithText(FAILED).assertIsDisplayed()
    }

    @Test
    fun aRestoredMealFarFromTheViewIsBroughtIntoIt() {
        show(many())
        archive("Repas 10")
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(25)

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        row("Repas 10").assertIsDisplayed()
    }

    @Test
    fun aFailedUndoGivesTheMessageBackToTryAgain() {
        show()
        archive("Porridge")
        repository.writeFailure = SQLException("disk is full")
        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()
        repository.writeFailure = null

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        row("Porridge").assertIsDisplayed()
        compose.onNodeWithText(FAILED).assertDoesNotExist()
    }

    @Test
    fun theMessageIsNotShownAgainLongAfterTheArchiving() {
        val restoration = StateRestorationTester(compose)
        val viewModel = MealsViewModel(repository, SavedStateHandle())
        restoration.setContent { LowCalcTheme(darkTheme = false) { MealsRoute(viewModel = viewModel) } }
        archive("Porridge")
        ShadowSystemClock.advanceBy(Duration.ofSeconds(11))

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(ARCHIVED).assertDoesNotExist()
    }

    // A lazy list keeps its first row in place: what comes above it would be out of sight.
    @Test
    fun aMealRestoredAtTheTopIsInSight() {
        show(many())
        archive("Repas 10")

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        row("Repas 10").assertIsDisplayed()
    }
}
