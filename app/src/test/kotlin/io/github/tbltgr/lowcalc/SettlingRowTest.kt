package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

private const val LEFT = -1f
private const val RIGHT = 1f
private const val STEPS = 10

/** A finger that lands while the pager is still settling, on a row or beside it, with real touches. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class SettlingRowTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fired = mutableListOf<String>()

    private fun show(overscroll: OverscrollFactory? = null) {
        compose.setContent {
            val factory = overscroll ?: LocalOverscrollFactory.current
            CompositionLocalProvider(LocalOverscrollFactory provides factory) {
                RowsApp(onAction = { fired += it })
            }
        }
    }

    private val width: Float
        get() =
            compose
                .onRoot()
                .fetchSemanticsNode()
                .size.width
                .toFloat()

    private fun pageLeft(tab: Tab) =
        compose
            .onNodeWithText("Page $tab")
            .fetchSemanticsNode()
            .positionInRoot.x

    private fun centreOf(tag: String) =
        compose
            .onNodeWithTag(tag)
            .fetchSemanticsNode()
            .boundsInRoot.center

    /** A drag of a whole width, in [direction], from [from]. */
    private fun drag(
        from: Offset,
        direction: Float,
    ) {
        val step = Offset(direction * width / STEPS, 0f)
        compose.onRoot().performTouchInput {
            down(from)
            repeat(STEPS) { moveBy(step) }
            up()
        }
    }

    /** Sends the pager to Repas and stops the clock while it is on the way. */
    private fun settleOnMeals(from: Tab) {
        val direction = if (from.ordinal < Tab.MEALS.ordinal) LEFT else RIGHT
        compose.mainClock.autoAdvance = false
        val start = centreOf("outside $from")
        compose.onRoot().performTouchInput {
            down(start)
            repeat(3) { moveBy(Offset(direction * width * 0.1f, 0f)) }
            up()
        }
        advanceUntilMealsIsNear()
    }

    private fun advanceUntilMealsIsNear() {
        var frames = 0
        while (compose.onAllNodesWithPage(Tab.MEALS).isEmpty() || abs(pageLeft(Tab.MEALS)) > width / 2) {
            compose.mainClock.advanceTimeByFrame()
            check(++frames < 60) { "Repas never came near" }
        }
        assertTrue("the pager is not on its way", abs(pageLeft(Tab.MEALS)) > 1f)
    }

    private fun settle() {
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    private fun assertOn(
        tab: Tab,
        label: String,
    ) {
        compose.tab(label).assertIsSelected()
        assertEquals(0f, pageLeft(tab), 0f)
    }

    private fun onARow(
        from: Tab,
        direction: Float,
    ) {
        show()
        if (from == Tab.FOODS) compose.tab("Aliments").performClick()
        settleOnMeals(from)

        drag(centreOf("row ${Tab.MEALS}"), direction)
        settle()

        assertOn(Tab.MEALS, "Repas")
        assertEquals(emptyList<String>(), fired)
    }

    /** The drag does what it asks: a tab further that way than Repas. */
    private fun outsideARow(
        from: Tab,
        direction: Float,
    ) {
        show()
        if (from == Tab.FOODS) compose.tab("Aliments").performClick()
        settleOnMeals(from)

        drag(centreOf("outside ${Tab.MEALS}"), direction)
        settle()

        val reached = Tab.entries.single { compose.onAllNodesWithPage(it).isNotEmpty() }
        assertEquals(0f, pageLeft(reached), 0f)
        assertEquals("reached $reached", if (direction == LEFT) 1 else -1, reached.ordinal.compareTo(Tab.MEALS.ordinal))
    }

    @Test
    fun fromTheDayADragLeftOnARowStaysOnMeals() = onARow(Tab.DAY, LEFT)

    @Test
    fun fromTheDayADragRightOnARowStaysOnMeals() = onARow(Tab.DAY, RIGHT)

    @Test
    fun fromTheFoodsADragLeftOnARowStaysOnMeals() = onARow(Tab.FOODS, LEFT)

    @Test
    fun fromTheFoodsADragRightOnARowStaysOnMeals() = onARow(Tab.FOODS, RIGHT)

    @Test
    fun fromTheDayADragLeftOutsideARowStillChangesTab() = outsideARow(Tab.DAY, LEFT)

    @Test
    fun fromTheDayADragRightOutsideARowStillChangesTab() = outsideARow(Tab.DAY, RIGHT)

    @Test
    fun fromTheFoodsADragLeftOutsideARowStillChangesTab() = outsideARow(Tab.FOODS, LEFT)

    @Test
    fun fromTheFoodsADragRightOutsideARowStillChangesTab() = outsideARow(Tab.FOODS, RIGHT)

    // A tap on the bar slides the pager too.
    @Test
    fun aDragOnARowWhileATappedTabSlidesInStaysThere() {
        show()
        compose.mainClock.autoAdvance = false
        compose.tab("Repas").performClick()
        advanceUntilMealsIsNear()

        drag(centreOf("row ${Tab.MEALS}"), LEFT)
        settle()

        assertOn(Tab.MEALS, "Repas")
    }

    // Pulled past the first tab, the page springs back and takes the next touch all the same.
    @Test
    fun aDragOnARowWhileTheFirstPageSpringsBackStaysThere() {
        show(SpringingBack)

        drag(centreOf("row ${Tab.DAY}"), LEFT)
        compose.waitForIdle()

        assertOn(Tab.DAY, "Journée")
    }

    @Test
    fun aDragOutsideARowWhileTheFirstPageSpringsBackStillChangesTab() {
        show(SpringingBack)

        drag(centreOf("outside ${Tab.DAY}"), LEFT)
        compose.waitForIdle()

        assertOn(Tab.MEALS, "Repas")
    }

    @Test
    fun aTabTappedJustAfterATouchOnARowIsStillReached() {
        show()
        settleOnMeals(Tab.DAY)
        val row = centreOf("row ${Tab.MEALS}")
        compose.onRoot().performTouchInput {
            down(row)
            up()
        }

        compose.tab("Réglages").performClick()
        settle()

        assertOn(Tab.SETTINGS, "Réglages")
    }

    // A second finger finds the pager moving, but moved by the first one: it is not settling.
    @Test
    fun aSecondFingerOnARowLeavesThePageToTheFirst() {
        show()
        val outside = centreOf("outside ${Tab.DAY}")
        compose.onRoot().performTouchInput {
            down(0, outside)
            repeat(4) { updatePointerBy(0, Offset(-width * 0.1f, 0f)).also { move() } }
        }
        compose.waitForIdle()
        val held = pageLeft(Tab.DAY)
        val row = centreOf("row ${Tab.MEALS}")

        compose.onRoot().performTouchInput { down(1, row) }
        compose.waitForIdle()
        assertEquals(held, pageLeft(Tab.DAY), 0f)
        compose.onRoot().performTouchInput {
            updatePointerBy(0, Offset(-width * 0.1f, 0f))
            move()
        }
        compose.waitForIdle()

        assertTrue("the page no longer follows the first finger", pageLeft(Tab.DAY) < held - 1f)
        compose.onRoot().performTouchInput {
            up(1)
            up(0)
        }
    }

    private fun ComposeTestRule.onAllNodesWithPage(tab: Tab) = onAllNodes(hasText("Page $tab")).fetchSemanticsNodes()
}
