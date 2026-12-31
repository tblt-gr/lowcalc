package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class RowPressTest {
    @get:Rule
    val compose = createComposeRule()

    private var presses = 0

    private fun show() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                Column(Modifier.onRowPressed { presses++ }) {
                    Box(Modifier.fillMaxWidth().height(100.dp).testTag("outside"))
                    SwipeableRow(Modifier.testTag("row")) { Text("Ligne") }
                }
            }
        }
    }

    @Test
    fun aFingerLandingOnARowIsHeardOnce() {
        show()

        compose.onNodeWithTag("row").performTouchInput {
            down(center)
            moveBy(Offset(width * 0.3f, 0f))
            moveBy(Offset(0f, height * 2f))
            up()
        }
        compose.waitForIdle()

        assertEquals(1, presses)
    }

    @Test
    fun aFingerLandingBesideTheRowsIsNotHeard() {
        show()

        compose.onNodeWithTag("outside").performTouchInput { click() }
        compose.waitForIdle()

        assertEquals(0, presses)
    }
}
