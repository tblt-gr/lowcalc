package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Between the two taps of a double tap.
private const val DOUBLE_TAP_MILLIS = 120L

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

    // The next line moves up under the finger as the first one goes.
    @Test
    fun aDoubleTapOnRetirerRemovesOneLineOnly() {
        show(id = 1)
        tapName("Flocons d’avoine")
        tapName("Lait demi-écrémé")
        val remove = compose.onNodeWithContentDescription("Retirer, Flocons d’avoine").performScrollTo()
        val finger = remove.fetchSemanticsNode().boundsInRoot.center

        quickly({ tapAt(finger) }, { tapAt(finger) })

        field(OATS_QUANTITY).assertDoesNotExist()
        field(MILK_QUANTITY).assertExists()
        field(EGG_QUANTITY).assertExists()
        val next = compose.onNodeWithContentDescription("Retirer, Lait demi-écrémé")
        assertEquals(finger, next.fetchSemanticsNode().boundsInRoot.center)

        rest()
        tapAt(finger)
        compose.waitForIdle()

        field(MILK_QUANTITY).assertDoesNotExist()
    }

    @Test
    fun quickTapsWhileTheSameLinesAreThereAllCount() {
        show(id = 1)
        val more = compose.onNodeWithContentDescription("Plus 10\u00A0g, Flocons d’avoine")
        more.performScrollTo()

        quickly({ more.performClick() }, { more.performClick() }, { more.performClick() })

        assertEquals("90", typed(OATS_QUANTITY))
        type(OATS_QUANTITY, "75")
        more.performScrollTo()
        quickly({ more.performClick() })
        assertEquals("85", typed(OATS_QUANTITY))
    }

    @Test
    fun aLineJustAddedTakesATouchOnceTheComposerIsBack() {
        show(id = 1)
        tapSaid("Plus 10\u00A0g, Flocons d’avoine")

        onViewModel { scanned(Egg.id) }
        rest()
        compose.onAllNodes(hasContentDescription("Plus 1\u00A0pièce, Œuf"))[1].performScrollTo().performClick()
        compose.waitForIdle()

        val eggs = compose.onAllNodes(hasText(EGG_QUANTITY)).fetchSemanticsNodes()
        assertEquals(listOf("2", "2"), eggs.map { it.config[SemanticsProperties.EditableText].text })
    }

    @Test
    fun theLinesScrollUnderTheFinger() {
        show(id = 1)
        val name = line("Flocons d’avoine")
        val top = name.fetchSemanticsNode().positionInRoot.y

        name.performTouchInput { swipeUp(startY = bottom, endY = bottom - height * 4) }
        compose.waitForIdle()

        assertTrue(name.fetchSemanticsNode().positionInRoot.y < top)
    }

    // A TalkBack action is no touch, however close to the one before.
    @Test
    fun talkBackRemovesTwoLinesInARow() {
        show(id = 1)

        quickly({ talkBackRemoves("Flocons d’avoine") }, { talkBackRemoves("Lait demi-écrémé") })

        field(OATS_QUANTITY).assertDoesNotExist()
        field(MILK_QUANTITY).assertDoesNotExist()
    }

    private fun tapAt(position: Offset) = compose.onRoot().performTouchInput { click(position) }

    /** Each of [actions] follows the one before as the second tap of a double tap does. */
    private fun quickly(vararg actions: () -> Unit) {
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        actions.forEach {
            it()
            compose.mainClock.advanceTimeBy(DOUBLE_TAP_MILLIS)
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    private fun tapName(name: String) {
        compose.onNodeWithText(name, useUnmergedTree = true).performScrollTo().performClick()
        compose.waitForIdle()
    }

    private fun describedAs(sentence: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(sentence))

    private fun stated(state: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)
}
