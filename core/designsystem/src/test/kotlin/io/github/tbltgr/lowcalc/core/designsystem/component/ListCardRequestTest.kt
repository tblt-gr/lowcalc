package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performScrollToIndex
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

/** A request to show a row, when the move to it cannot be made at once. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ListCardRequestTest {
    @get:Rule
    val compose = createComposeRule()

    private var items by mutableStateOf(List(40) { it })
    private var reveal by mutableStateOf<Int?>(null)
    private var revealed = 0

    @Composable
    private fun Card() {
        LowCalcTheme(darkTheme = false) {
            ListCard(
                items = items,
                key = { it },
                scrollKey = Unit,
                modifier = Modifier.height(400.dp),
                revealKey = reveal,
                onReveal = { revealed++ },
            ) { item ->
                Text("Ligne $item", Modifier.fillMaxWidth().height(60.dp))
            }
        }
    }

    private fun list() = compose.onNode(hasScrollToIndexAction())

    private fun change(block: () -> Unit) {
        compose.runOnIdle(block)
        compose.waitForIdle()
    }

    // The drag holds the list, so that the move to the restored row is refused.
    @Test
    fun aRequestThatComesWhileAFingerDragsTheListIsAnsweredAllTheSame() {
        compose.setContent { Card() }
        list().performScrollToIndex(10)
        change { items = items - 0 }
        list().performTouchInput {
            down(center)
            moveBy(Offset(0f, -100f))
            moveBy(Offset(0f, -100f))
        }
        compose.waitForIdle()

        change {
            reveal = 0
            items = listOf(0) + items
        }
        list().performTouchInput { up() }
        compose.waitForIdle()

        assertEquals(1, revealed)
    }

    // The effect ends while the move waits for the list to be laid out: that is no answer.
    @Test
    fun aRequestWithdrawnWhileTheMoveWaitsIsNotAnswered() {
        var laidOut = false
        compose.setContent {
            Layout(content = { Card() }) { measurables, constraints ->
                if (!laidOut) {
                    layout(constraints.maxWidth, 0) {}
                } else {
                    val card = measurables.first().measure(constraints)
                    layout(card.width, card.height) { card.place(0, 0) }
                }
            }
        }
        change { reveal = 20 }

        change { reveal = null }

        assertEquals(0, revealed)
    }
}
