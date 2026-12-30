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
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

internal const val START_PAGE = 1

/** Rows in a list, on the middle page of a pager, with a spy on what reaches the pager. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
abstract class PagerOfRows {
    @get:Rule
    val compose = createComposeRule()

    protected lateinit var pager: PagerState
    protected lateinit var scope: CoroutineScope
    protected val list = LazyListState()
    protected val fired = mutableListOf<String>()
    protected var taps = 0
    protected var leaked = 0f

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

    protected fun goBackToStart() {
        compose.runOnIdle { scope.launch { pager.scrollToPage(START_PAGE) } }
        compose.waitForIdle()
    }

    protected fun show() {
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

    protected fun assertStill(step: String) {
        assertEquals(step, START_PAGE, pager.currentPage)
        assertEquals(step, START_PAGE, pager.settledPage)
        assertEquals(step, 0f, pager.currentPageOffsetFraction)
    }
}
