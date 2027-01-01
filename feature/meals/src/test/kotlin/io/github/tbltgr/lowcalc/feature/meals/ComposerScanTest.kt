package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Test

private const val SCAN = "Scanner"

/** The food that a scan brings to the composer. */
internal class ComposerScanTest : ComposerRouteTest() {
    private fun eggLines() = compose.onAllNodes(hasSetTextAction() and hasText(EGG_QUANTITY)).fetchSemanticsNodes().size

    private fun scanEnds(foodId: Long) {
        compose.runOnIdle { scanned = foodId }
        compose.waitForIdle()
    }

    @Test
    fun theButtonAsksForAScanAndLeavesTheKeyboard() {
        show()
        type(MEAL_NAME, "Goûter")

        compose.onNodeWithText(SCAN).performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(listOf("scan"), calls)
        field(MEAL_NAME).assertIsNotFocused()
    }

    @Test
    fun aScannedFoodAddsOneLineAtItsDefaultQuantityAndIsTaken() {
        show()

        scanEnds(3)

        assertEquals(1, eggLines())
        assertEquals("1", typed(EGG_QUANTITY))
        assertEquals(listOf("taken 3"), calls)
    }

    @Test
    fun aRotationOrTheDeathOfTheProcessDoesNotAddItAgain() {
        show()
        scanEnds(3)

        rotate()
        compose.waitForIdle()
        killTheProcess()
        compose.waitForIdle()

        assertEquals(1, eggLines())
        assertEquals(listOf("taken 3"), calls)
    }

    // A food can be twice in a meal, and each scan is one line of it.
    @Test
    fun aScanOfAFoodAlreadyThereAddsASecondLine() {
        show(id = 1)
        scanEnds(3)

        assertEquals(2, eggLines())
        assertTotals("Énergie\u00A0: 554 kilocalories")

        scanEnds(3)
        assertEquals(3, eggLines())
    }

    // The process died under the camera: the meal is there again, and takes the food before its foods are read.
    @Test
    fun aScanThatEndsAfterTheDeathOfTheProcessKeepsTheMealAndAddsTheFood() {
        show()
        type(MEAL_NAME, "Goûter")
        scanEnds(1)
        type(OATS_QUANTITY, "30")
        compose.runOnIdle { scanned = 3 }

        killTheProcess()
        compose.waitForIdle()

        assertEquals("Goûter", typed(MEAL_NAME))
        assertEquals("30", typed(OATS_QUANTITY))
        assertEquals("1", typed(EGG_QUANTITY))
        assertEquals(1, eggLines())
    }
}
