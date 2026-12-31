package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.height
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// What becomes of a gesture on a row once claimed, and what is left to the list around it.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class SwipeClaimTest : PagerOfRows() {
    // Up or down once the row has the drag: neither the list nor the pager may take it over.
    @Test
    fun aSwipeThatTurnsVerticalStaysInTheRow() {
        show()

        listOf(400f, -400f).forEach { dy ->
            fired.clear()
            compose.onNodeWithTag("both").performTouchInput {
                down(start(-1f))
                creep(distance(-0.8f))
                creep(Offset(0f, dy))
            }
            compose.waitForIdle()
            assertStill("vertical $dy")
            assertEquals("vertical $dy", 0, list.firstVisibleItemScrollOffset)
            compose.onRoot().performTouchInput { up() }
            compose.waitForIdle()

            assertStill("released $dy")
            assertEquals(listOf("both end"), fired)
        }
    }

    @Test
    fun aSecondFingerTakesTheSwipeOverWhenTheFirstLifts() {
        show()

        compose.onNodeWithTag("both").performTouchInput {
            down(0, Offset(width * 0.9f, centerY))
            creep(distance(-0.2f))
            down(1, Offset(width * 0.9f, centerY))
            up(0)
            creep(distance(-0.6f), pointer = 1)
        }
        compose.waitForIdle()
        assertStill("handed over")
        compose.onRoot().performTouchInput { up(1) }
        compose.waitForIdle()

        assertStill("released")
        assertEquals(listOf("both end"), fired)
    }

    @Test
    fun aSecondFingerOnAHeldRowDoesNotMoveThePage() {
        show()

        compose.onNodeWithTag("both").performTouchInput {
            down(0, Offset(width * 0.9f, centerY))
            creep(distance(-0.2f))
            down(1, Offset(width * 0.9f, centerY))
            creep(distance(-0.6f), pointer = 1)
        }
        compose.waitForIdle()
        assertStill("second finger")
        compose.onRoot().performTouchInput {
            up(1)
            up(0)
        }
        compose.waitForIdle()

        assertStill("released")
        assertEquals(emptyList<String>(), fired)
    }

    @Test
    fun aVerticalDragOnARowStillScrollsTheList() {
        show()

        compose.onNodeWithTag("both").performTouchInput {
            down(center)
            creep(Offset(0f, -1000f))
        }
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()

        assertTrue("the list did not scroll", list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)
        assertEquals(START_PAGE, pager.settledPage)
        assertEquals(emptyList<String>(), fired)
    }

    // The list takes the touch that stops it: the pager must not get what is left.
    @Test
    fun aHorizontalDragOnAListStillFlingingKeepsThePageStill() {
        show()
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { swipe(center, center.copy(y = center.y - 600f), 100) }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        assertTrue("the list is not flinging", list.isScrollInProgress)

        compose.onRoot().performTouchInput {
            down(Offset(width * 0.9f, height * 0.3f))
            creep(distance(-0.8f), millis = 1)
            up()
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertStill("after the drag")
        assertEquals(emptyList<String>(), fired)
    }

    @Test
    fun aTapOnARowStillClicks() {
        show()

        compose.onNodeWithTag("both").performTouchInput { click() }
        compose.waitForIdle()

        assertEquals(1, taps)
        assertEquals(emptyList<String>(), fired)
    }
}
