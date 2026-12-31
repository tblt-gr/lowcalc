package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class SwipeInPagerTest : PagerOfRows() {
    @Test
    fun aRowWithBothActionsKeepsThePageStill() = assertPageNeverMoves("both", hasStart = true, hasEnd = true)

    @Test
    fun aRowWithoutActionKeepsThePageStill() = assertPageNeverMoves("none", hasStart = false, hasEnd = false)

    @Test
    fun aRowWithAStartActionOnlyKeepsThePageStill() = assertPageNeverMoves("start", hasStart = true, hasEnd = false)

    @Test
    fun aRowWithAnEndActionOnlyKeepsThePageStill() = assertPageNeverMoves("end", hasStart = false, hasEnd = true)

    // Proves that the drags above would have moved the pager, had the rows let them through.
    @Test
    fun theSameDragsOutsideARowMoveThePager() {
        show()

        (Short + Long + Flung).forEach { drag ->
            goBackToStart()
            compose.onNodeWithTag("outside").performTouchInput {
                down(start(drag.fraction))
                creep(distance(drag.fraction), drag.millis)
            }
            compose.waitForIdle()
            assertNotEquals("$drag is ignored", 0f, pager.currentPageOffsetFraction + pager.currentPage - START_PAGE)
            // A long drag has taken the node away: the root lifts the finger.
            compose.onRoot().performTouchInput { up() }
        }
        (Long + Flung).forEach { drag ->
            goBackToStart()
            compose.onNodeWithTag("outside").performTouchInput {
                down(start(drag.fraction))
                creep(distance(drag.fraction), drag.millis)
            }
            compose.onRoot().performTouchInput { up() }
            compose.waitForIdle()
            val expected = if (drag.fraction > 0) START_PAGE - 1 else START_PAGE + 1
            assertEquals("$drag", expected, pager.settledPage)
        }
    }

    private fun assertPageNeverMoves(
        row: String,
        hasStart: Boolean,
        hasEnd: Boolean,
    ) {
        show()

        (Short + Long + Flung).forEach { drag ->
            listOf(false, true).forEach { hesitant -> assertStillThrough(row, drag, hesitant) }
            val past = abs(drag.fraction) >= 0.8f
            val side = if (drag.fraction > 0) "start".takeIf { hasStart } else "end".takeIf { hasEnd }
            val once = listOfNotNull(side?.takeIf { past }?.let { "$row $it" })
            assertEquals("$drag", once + once, fired)
            fired.clear()
        }
        assertEquals("velocity or scroll reached a parent", 0f, leaked)
        assertEquals(0, taps)
    }

    private fun assertStillThrough(
        row: String,
        drag: Drag,
        hesitant: Boolean,
    ) {
        val half = drag.fraction / 2
        compose.onNodeWithTag(row).performTouchInput {
            down(start(drag.fraction))
            creep(distance(half), drag.millis)
            if (hesitant) hesitate()
        }
        compose.waitForIdle()
        assertStill("$drag $hesitant half way")
        compose.onNodeWithTag(row).performTouchInput {
            creep(distance(half), drag.millis)
            if (hesitant) hesitate()
        }
        compose.waitForIdle()
        assertStill("$drag $hesitant before release")
        compose.onNodeWithTag(row).performTouchInput { up() }
        compose.waitForIdle()
        assertStill("$drag $hesitant after release")
    }
}
