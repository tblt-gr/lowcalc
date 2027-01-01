package io.github.tbltgr.lowcalc.feature.foods

import android.database.SQLException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

private const val ASK = "Archiver «\u00A0Riz\u00A0»\u00A0?"
private const val DONE = "«\u00A0Riz\u00A0» archivé"
private const val FAILED = "L’opération n’a pas abouti. Réessaie."

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodsArchiveTest {
    @get:Rule
    val compose = createComposeRule()

    private val repository = FakeFoodRepository(food(1, "Riz"), food(2, "Pain"))
    private val viewModel by lazy { FoodsViewModel(repository, SavedStateHandle()) }

    private fun show() = compose.setContent(foodsTab(viewModel))

    private fun swipeToArchive(name: String) = compose.row(name).performTouchInput { swipeLeft() }

    @Test
    fun aSwipeLeftAsksFirstAndCancellingWritesNothing() {
        show()

        swipeToArchive("Riz")

        compose.onNodeWithText(ASK).assertIsDisplayed()
        compose
            .onNodeWithText(
                "Il disparaît de tes aliments. Tes repas et les journées passées ne changent pas, " +
                    "et tu peux le restaurer depuis Réglages.",
            ).assertIsDisplayed()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText(ASK).assertDoesNotExist()
        compose.row("Riz").assertIsDisplayed()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun aSwipeRightDoesNotArchive() {
        show()

        compose.row("Riz").performTouchInput { swipeRight() }

        compose.onNodeWithText(ASK).assertDoesNotExist()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun talkBackHasAnActionToArchive() {
        show()

        val actions = compose.row("Riz").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Modifier", "Archiver"), actions.map { it.label })
        compose.runOnIdle { check(actions.last().action()) }

        compose.onNodeWithText(ASK).assertIsDisplayed()
    }

    @Test
    fun confirmingArchivesAndUndoBringsTheFoodBack() {
        show()

        compose.archive("Riz")

        compose.row("Riz").assertDoesNotExist()
        compose.onNodeWithText(DONE).assertIsDisplayed()
        compose.onNodeWithText("Annuler").performClick()
        compose.row("Riz").assertIsDisplayed()
        compose.onNodeWithText(DONE).assertDoesNotExist()
        assertEquals(listOf("archive 1", "restore 1"), repository.writes)
    }

    @Test
    fun aSecondTapOnTheSheetBeforeItLeavesDoesNothing() {
        show()
        swipeToArchive("Riz")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false

        repeat(2) { compose.onNodeWithText("Archiver").performClick() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals(listOf("archive 1"), repository.writes)
    }

    @Test
    fun ofTwoArchivingsInARowUndoRestoresTheSecondOnly() {
        show()
        compose.archive("Riz")
        compose.archive("Pain")

        compose.onNodeWithText("Annuler").performClick()

        compose.row("Pain").assertIsDisplayed()
        compose.row("Riz").assertDoesNotExist()
        assertEquals(listOf(1L), repository.archived)
    }

    @Test
    fun theMessageGoesAfterFiveSecondsAndDoesNotComeBack() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(foodsTab(viewModel))
        compose.archive("Riz")
        compose.onNodeWithText(DONE).assertIsDisplayed()

        compose.mainClock.advanceTimeBy(5_100)
        compose.onNodeWithText(DONE).assertDoesNotExist()
        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(DONE).assertDoesNotExist()
        assertEquals(listOf(1L), repository.archived)
    }

    @Test
    fun theOpenSheetSurvivesARotation() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(foodsTab(viewModel))
        swipeToArchive("Riz")

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(ASK).assertIsDisplayed()
        compose.onNodeWithText("Archiver").performClick()
        assertEquals(listOf("archive 1"), repository.writes)
    }

    @Test
    fun theMessageSurvivesARotationAndStillRestoresItsFood() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(foodsTab(viewModel))
        compose.archive("Riz")

        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Annuler").performClick()

        compose.row("Riz").assertIsDisplayed()
        assertEquals(emptyList<Long>(), repository.archived)
    }

    // What the pager does with the page of a tab that is left.
    @Test
    fun theMessageIsStillThereAfterTheScreenWasLeft() {
        var shown by mutableStateOf(true)
        compose.setContent {
            val holder = rememberSaveableStateHolder()
            if (shown) holder.SaveableStateProvider("foods", foodsTab(viewModel))
        }
        compose.archive("Riz")

        compose.runOnIdle { shown = false }
        compose.waitForIdle()
        compose.runOnIdle { shown = true }
        compose.onNodeWithText("Annuler").performClick()

        compose.row("Riz").assertIsDisplayed()
        assertEquals(emptyList<Long>(), repository.archived)
    }

    @Test
    fun aFailedArchiveIsSaidAndKeepsTheFood() {
        show()
        repository.writeFailure = SQLException("disk is full")

        compose.archive("Riz")

        compose
            .onNodeWithText(FAILED)
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.row("Riz").assertIsDisplayed()
        compose.onNodeWithText(DONE).assertDoesNotExist()
    }

    @Test
    fun aFailedUndoIsSaid() {
        show()
        compose.archive("Riz")
        repository.writeFailure = SQLException("disk is full")

        compose.onNodeWithText("Annuler").performClick()

        compose.onNodeWithText(FAILED).assertIsDisplayed()
        assertEquals(listOf(1L), repository.archived)
    }

    @Test
    fun aFailedUndoGivesTheMessageBackToTryAgain() {
        show()
        compose.archive("Riz")
        repository.writeFailure = SQLException("disk is full")
        compose.onNodeWithText("Annuler").performClick()

        compose.onNodeWithText(DONE).assertIsDisplayed()
        repository.writeFailure = null
        compose.onNodeWithText("Annuler").performClick()

        compose.row("Riz").assertIsDisplayed()
        compose.onNodeWithText(FAILED).assertDoesNotExist()
    }

    @Test
    fun theMessageIsNotShownAgainLongAfterTheArchiving() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent(foodsTab(viewModel))
        compose.archive("Riz")
        ShadowSystemClock.advanceBy(Duration.ofSeconds(11))

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(DONE).assertDoesNotExist()
        assertEquals(listOf(1L), repository.archived)
    }
}
