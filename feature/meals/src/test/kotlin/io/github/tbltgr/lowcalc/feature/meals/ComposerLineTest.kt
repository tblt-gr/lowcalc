package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import org.junit.Assert.assertEquals
import org.junit.Test

/** The lines of the composer under a finger, under TalkBack and on the keyboard. */
internal class ComposerLineTest : ComposerRouteTest() {
    @Test
    fun aTapOnALineShowsItsValuesAndAnUnknownOneReadsInconnu() {
        show(id = 1)
        compose.onNodeWithContentDescription("Retirer, Œuf").assertDoesNotExist()

        tapName("Œuf")

        compose.onNodeWithContentDescription("Retirer, Œuf").assertExists()
        compose.onNodeWithContentDescription("Sucre libre\u00A0: inconnu").assertExists()
        compose.onNodeWithContentDescription("Fibres\u00A0: inconnu").assertExists()
        compose.onNodeWithContentDescription("Énergie\u00A0: 144 kilocalories").assertExists()
        // The free sugar and the fibre of an egg.
        compose.onAllNodesWithText("inconnu", useUnmergedTree = true).assertCountEquals(2)

        tapName("Œuf")

        compose.onNodeWithContentDescription("Retirer, Œuf").assertDoesNotExist()
    }

    @Test
    fun talkBackUnfoldsALineAndFoldsItBack() {
        show(id = 1)

        line("Œuf").performSemanticsAction(SemanticsActions.Expand)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Retirer, Œuf").assertExists()

        line("Œuf").performSemanticsAction(SemanticsActions.Collapse)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Retirer, Œuf").assertDoesNotExist()
        line("Œuf").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithContentDescription("Retirer, Œuf").assertExists()
    }

    @Test
    fun theButtonOfAnUnfoldedLineRemovesIt() {
        show(id = 1)
        tapName("Œuf")

        tapSaid("Retirer, Œuf")

        field(EGG_QUANTITY).assertDoesNotExist()
        assertTotals("Énergie\u00A0: 338 kilocalories")
    }

    @Test
    fun aSwipeToTheLeftRemovesALineAndToTheRightDoesNothing() {
        show(id = 1)

        line("Flocons d’avoine").performTouchInput { swipeRight() }
        compose.waitForIdle()
        field(OATS_QUANTITY).assertExists()

        line("Flocons d’avoine").performTouchInput { swipeLeft() }
        compose.waitForIdle()

        field(OATS_QUANTITY).assertDoesNotExist()
        assertEquals("250", typed(MILK_QUANTITY))
        assertTotals("Énergie\u00A0: 259 kilocalories")
    }

    @Test
    fun talkBackRemovesALine() {
        show(id = 1)

        talkBackRemoves("Lait demi-écrémé")

        field(MILK_QUANTITY).assertDoesNotExist()
        assertEquals("2", typed(EGG_QUANTITY))
    }

    @Test
    fun theSameFoodTwiceUnfoldsAndGoesLineByLine() {
        show()
        onViewModel {
            scanned(Egg.id)
            scanned(Egg.id)
        }
        val lines = compose.onAllNodes(describedAs("Œuf, 72 kilocalories"))

        compose.onAllNodesWithText("Œuf", useUnmergedTree = true)[1].performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Retirer, Œuf").performScrollTo().performClick()
        compose.waitForIdle()

        lines.fetchSemanticsNodes().let { assertEquals(1, it.size) }
        compose.onNodeWithContentDescription("Retirer, Œuf").assertDoesNotExist()
    }

    // TalkBack reads the state of the button under the finger as it changes.
    @Test
    fun aStepButtonSaysTheNewQuantityAndNoQuickTapIsLost() {
        show(id = 1)
        val more = compose.onNodeWithContentDescription("Plus 10\u00A0g, Flocons d’avoine")
        more.performScrollTo().assert(stated("60 g"))

        repeat(3) { more.performClick() }
        compose.waitForIdle()

        assertEquals("90", typed(OATS_QUANTITY))
        more.assert(stated("90 g"))
        compose.onNodeWithContentDescription("Plus 1\u00A0pièce, Œuf").assert(stated("2 pièces"))
    }

    @Test
    fun moinsIsOffWhenItWouldReachZero() {
        show(id = 1)

        type(OATS_QUANTITY, "10")

        compose.onNodeWithContentDescription("Moins 10\u00A0g, Flocons d’avoine").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Plus 10\u00A0g, Flocons d’avoine").assertIsEnabled()
        type(OATS_QUANTITY, "100000")
        compose.onNodeWithContentDescription("Plus 10\u00A0g, Flocons d’avoine").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Moins 10\u00A0g, Flocons d’avoine").assertIsEnabled()
    }

    @Test
    fun theKeyOfTheKeyboardGoesFromQuantityToQuantity() {
        show(id = 1)
        field(MEAL_NAME).performClick()
        val order = listOf(MEAL_NAME, OATS_QUANTITY, MILK_QUANTITY, EGG_QUANTITY)

        order.zipWithNext().forEach { (from, to) ->
            field(from).performImeAction()
            field(to).assertIsFocused().assertIsDisplayed()
        }
    }

    private fun tapName(name: String) {
        compose.onNodeWithText(name, useUnmergedTree = true).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun describedAs(sentence: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(sentence))

    private fun stated(state: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)
}
