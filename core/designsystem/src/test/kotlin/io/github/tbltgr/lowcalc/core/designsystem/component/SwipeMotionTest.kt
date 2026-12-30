package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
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

private object AnimationsOff : MotionDurationScale {
    override val scaleFactor = 0f
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class SwipeMotionTest {
    @get:Rule
    val compose = createComposeRule(ComposeUiTestConfig(effectContext = AnimationsOff))

    @Test
    fun withAnimationsOffAReleasedRowIsBackAtOnce() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                SwipeableRow(Modifier.testTag("row"), endAction = RowAction("Retirer", R.drawable.ic_x) {}) {
                    Text("Pain complet")
                }
            }
        }
        compose.mainClock.autoAdvance = false
        val row = compose.onNodeWithTag("row")
        row.performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.2f, 0f))
        }
        compose.mainClock.advanceTimeByFrame()
        assertTrue(right() < width())

        row.performTouchInput { up() }
        compose.mainClock.advanceTimeByFrame()

        assertEquals(width(), right(), 0.5f)
    }

    private fun right() =
        compose
            .onNodeWithText("Pain complet")
            .fetchSemanticsNode()
            .boundsInRoot.right

    private fun width() =
        compose
            .onNodeWithTag("row")
            .fetchSemanticsNode()
            .boundsInRoot.width
}
