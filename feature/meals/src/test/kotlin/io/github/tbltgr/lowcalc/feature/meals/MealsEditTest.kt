package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

private const val CREATE = "Créer un repas"

/** The ways from the list to the composer, and what the composer leaves to the list. */
internal class MealsEditTest : MealsRouteTest() {
    @Test
    fun thePlusButtonAsksForANewMeal() {
        show()

        compose.onNodeWithContentDescription(CREATE).performClick()

        assertEquals(listOf("add"), calls)
    }

    @Test
    fun anEmptyListStillHasThePlusButton() {
        show(FakeSavedMealRepository())

        compose.onNodeWithContentDescription(CREATE).assertIsDisplayed()
    }

    @Test
    fun aTapOnAMealOpensIt() {
        show()

        row("Salade").performClick()

        assertEquals(listOf("open 2"), calls)
    }

    @Test
    fun aSwipeToTheRightOpensTheMealAndWritesNothing() {
        show()

        row("Porridge").performTouchInput { swipeRight() }
        compose.waitForIdle()

        assertEquals(listOf("open 1"), calls)
        compose.onNodeWithText(SHEET_TITLE).assertDoesNotExist()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun talkBackOpensAMealWithModifier() {
        show()
        val actions = row("Porridge").fetchSemanticsNode().config[SemanticsActions.CustomActions]

        compose.runOnUiThread { actions.single { it.label == "Modifier" }.action() }
        compose.waitForIdle()

        assertEquals(listOf("open 1"), calls)
    }

    // The composer archived it, and left for the list.
    @Test
    fun aMealArchivedElsewhereIsOfferedBackOnce() {
        val restoration = StateRestorationTester(compose)
        val viewModel = MealsViewModel(repository, SavedStateHandle())
        var received = 0
        runBlocking { repository.archive(1) }
        restoration.setContent {
            LowCalcTheme(darkTheme = false) {
                MealsRoute(
                    viewModel = viewModel,
                    archived = ArchivedMeal(1, "Porridge").takeIf { received == 0 },
                    onArchivedReceive = { received++ },
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText(ARCHIVED).assertIsDisplayed()

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        row("Porridge").assertIsDisplayed()
        assertEquals(1, received)
        assertEquals(listOf("archive 1", "restore 1"), repository.writes)
    }
}
