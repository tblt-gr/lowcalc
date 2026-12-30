package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

private const val START_PAGE = 1

/** A drag of [fraction] of the width in [millis], to the right when positive. */
private data class Drag(
    val fraction: Float,
    val millis: Long,
)

private val Short = listOf(Drag(0.15f, 600), Drag(-0.15f, 600))
private val Long = listOf(Drag(0.8f, 600), Drag(-0.8f, 600), Drag(3f, 600), Drag(-3f, 600))
private val Flung = listOf(Drag(0.2f, 40), Drag(-0.2f, 40), Drag(0.8f, 60), Drag(-0.8f, 60))

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class SwipeInPagerTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var pager: PagerState
    private lateinit var scope: CoroutineScope
    private val list = LazyListState()
    private val fired = mutableListOf<String>()
    private var taps = 0
    private var leaked = 0f

    private val spy =
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                leaked += abs(available.x) + abs(consumed.x)
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                leaked += abs(available.x)
                return Velocity.Zero
            }
        }

    @Test
    fun aRowWithBothActionsKeepsThePageStill() = assertPageNeverMoves("both")

    @Test
    fun aRowWithoutActionKeepsThePageStill() = assertPageNeverMoves("none")

    @Test
    fun aRowWithAStartActionOnlyKeepsThePageStill() = assertPageNeverMoves("start")

    @Test
    fun aRowWithAnEndActionOnlyKeepsThePageStill() = assertPageNeverMoves("end")

    // Proves that the drags above would have moved the pager, had the rows let them through.
    @Test
    fun theSameDragsOutsideARowMoveThePager() {
        show()

        (Short + Long + Flung).forEach { drag ->
            goBackToStart()
            compose.onNodeWithTag("outside").performTouchInput { down(start(drag.fraction)) }
            compose.onNodeWithTag("outside").performTouchInput { moveBy(distance(drag.fraction), drag.millis) }
            compose.waitForIdle()
            assertNotEquals("$drag is ignored", 0f, pager.currentPageOffsetFraction + pager.currentPage - START_PAGE)
            // A long drag has taken the node away: the root lifts the finger.
            compose.onRoot().performTouchInput { up() }
        }
        (Long + Flung).forEach { drag ->
            goBackToStart()
            gesture("outside", drag)
            val expected = if (drag.fraction > 0) START_PAGE - 1 else START_PAGE + 1
            assertEquals("$drag", expected, pager.settledPage)
        }
    }

    @Test
    fun aVerticalDragOnARowStillScrollsTheList() {
        show()

        compose.onNodeWithTag("both").performTouchInput {
            swipe(center, center.copy(y = center.y - 1000f), 300)
        }
        compose.waitForIdle()

        assertTrue("the list did not scroll", list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)
        assertEquals(START_PAGE, pager.settledPage)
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

    private fun assertPageNeverMoves(row: String) {
        show()

        (Short + Long + Flung).forEach { drag ->
            compose.onNodeWithTag(row).performTouchInput { down(start(drag.fraction)) }
            compose.onNodeWithTag(row).performTouchInput { moveBy(distance(drag.fraction), drag.millis) }
            compose.waitForIdle()
            assertStill("$drag before release")
            compose.onNodeWithTag(row).performTouchInput { up() }
            compose.waitForIdle()
            assertStill("$drag after release")

            gesture(row, drag)
            assertStill("$drag")
        }
        assertEquals("velocity or scroll reached a parent", 0f, leaked)
        assertEquals(0, taps)
    }

    private fun assertStill(step: String) {
        assertEquals(step, START_PAGE, pager.currentPage)
        assertEquals(step, START_PAGE, pager.settledPage)
        assertEquals(step, 0f, pager.currentPageOffsetFraction)
    }

    private fun gesture(
        tag: String,
        drag: Drag,
    ) {
        compose.onNodeWithTag(tag).performTouchInput {
            val from = start(drag.fraction)
            swipe(from, from + distance(drag.fraction), drag.millis)
        }
        compose.waitForIdle()
    }

    // A fifth in from the edge the drag leaves, so that a long one ends outside the screen.
    private fun TouchInjectionScope.start(fraction: Float) =
        Offset(if (fraction > 0) width * 0.1f else width * 0.9f, centerY)

    private fun TouchInjectionScope.distance(fraction: Float) = Offset(width * fraction, 0f)

    private fun goBackToStart() {
        compose.runOnIdle { scope.launch { pager.scrollToPage(START_PAGE) } }
        compose.waitForIdle()
    }

    private fun show() {
        compose.setContent {
            scope = rememberCoroutineScope()
            pager = rememberPagerState(initialPage = START_PAGE) { 3 }
            LowCalcTheme(darkTheme = false) {
                Box(Modifier.nestedScroll(spy)) {
                    HorizontalPager(state = pager, beyondViewportPageCount = 0) { page ->
                        if (page == START_PAGE) Rows() else Box(Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    @Composable
    private fun Rows() {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            item("outside") { Box(Modifier.fillMaxWidth().height(100.dp).testTag("outside")) }
            items(ROWS.size, key = { ROWS[it] }) { index ->
                val name = ROWS[index]
                SwipeableRow(
                    modifier = Modifier.testTag(name),
                    onClick = { taps++ },
                    startAction = action("$name start").takeIf { name == "both" || name == "start" },
                    endAction = action("$name end").takeIf { name == "both" || name == "end" },
                ) {
                    Text(name)
                }
            }
        }
    }

    private fun action(name: String) = RowAction(name, R.drawable.ic_pencil) { fired += name }

    private companion object {
        val ROWS = listOf("both", "none", "start", "end") + List(30) { "filler $it" }
    }
}
