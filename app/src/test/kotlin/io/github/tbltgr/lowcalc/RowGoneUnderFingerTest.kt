package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val STEPS = 6

/** A row that goes while a finger is on it, the tabs at rest: the rest of the gesture is still the row's. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class RowGoneUnderFingerTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var hasRows by mutableStateOf(true)

    private fun show() = compose.setContent { RowsApp(onAction = {}, hasRows = { hasRows }) }

    private fun touch(gesture: TouchInjectionScope.() -> Unit) {
        compose.onRoot().performTouchInput(gesture)
        compose.waitForIdle()
    }

    private fun centreOf(tag: String) =
        compose
            .onNodeWithTag(tag)
            .fetchSemanticsNode()
            .boundsInRoot.center

    private fun downOn(tag: String) {
        val spot = centreOf(tag)
        touch { down(spot) }
    }

    /** A tenth of the width at a time, to the left. */
    private fun dragLeft(steps: Int = STEPS) = touch { repeat(steps) { moveBy(Offset(-width * 0.1f, 0f)) } }

    private fun rowsGo() {
        compose.runOnIdle { hasRows = false }
        compose.waitForIdle()
    }

    private fun assertOnTheDay() {
        compose.tab("Journée").assertIsSelected()
        assertEquals(
            0f,
            compose
                .onNodeWithText("Page ${Tab.DAY}")
                .fetchSemanticsNode()
                .positionInRoot.x,
            0f,
        )
    }

    @Test
    fun aRowGoneInTheMiddleOfItsDragChangesNoTab() {
        show()
        downOn("row ${Tab.DAY}")
        dragLeft(2)

        rowsGo()
        dragLeft()
        assertOnTheDay()
        touch { up() }

        assertOnTheDay()
    }

    @Test
    fun aRowGoneBeforeTheFingerMovedChangesNoTab() {
        show()
        downOn("row ${Tab.DAY}")

        rowsGo()
        dragLeft()
        assertOnTheDay()
        touch { up() }

        assertOnTheDay()
    }

    // Lifted while still fast: nothing is flung either.
    @Test
    fun aFlickAfterTheRowIsGoneChangesNoTab() {
        show()
        downOn("row ${Tab.DAY}")
        rowsGo()

        touch {
            repeat(3) { moveBy(Offset(-width * 0.2f, 0f), delayMillis = 10) }
            up()
        }

        assertOnTheDay()
    }

    // The tabs are held for that gesture only.
    @Test
    fun theNextDragChangesTabAgain() {
        show()
        downOn("row ${Tab.DAY}")
        rowsGo()
        dragLeft()
        touch { up() }

        downOn("outside ${Tab.DAY}")
        dragLeft()
        touch { up() }

        compose.tab("Repas").assertIsSelected()
    }

    // A finger stays down beside the row while another one taps it: once that one has left, the row that
    // goes holds nothing.
    @Test
    fun aRowGoneAfterItWasTouchedHoldsNothing() {
        show()
        downOn("outside ${Tab.DAY}")
        val row = centreOf("row ${Tab.DAY}")
        touch {
            down(1, row)
            up(1)
        }

        rowsGo()
        dragLeft()
        touch { up() }

        compose.tab("Repas").assertIsSelected()
    }

    // The system takes the gesture over, as for its back gesture: the row is not under a finger any more.
    @Test
    fun aRowGoneAfterACancelledGestureHoldsNothing() {
        show()
        downOn("row ${Tab.DAY}")
        touch { cancel() }

        downOn("outside ${Tab.DAY}")
        rowsGo()
        dragLeft()
        touch { up() }

        compose.tab("Repas").assertIsSelected()
    }
}
