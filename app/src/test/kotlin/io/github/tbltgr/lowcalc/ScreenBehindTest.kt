package io.github.tbltgr.lowcalc

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Frames between a cancelled gesture and the touch, with the screen behind still drawn.
private const val FRAMES_AFTER_CANCEL = 3

private fun backEvent(progress: Float) = BackEventCompat(progress * 100, 500f, progress, BackEventCompat.EDGE_LEFT)

/**
 * A screen that is not the current one takes no touch. A back gesture draws the one behind without
 * changing the current one, for as long as it is held and a little after it is given up.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ScreenBehindTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    private val touches = mutableListOf<String>()

    private fun rest() {
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(SCREEN_AT_REST_MILLIS)
        compose.waitForIdle()
    }

    private fun open(route: String) {
        compose.open(navController, route)
        rest()
    }

    private fun show() {
        compose.setContent { NavigationApp(onTouch = { touches += it }) { navController = it } }
        compose.leaveAMarkOnFoods()
        rest()
    }

    private fun back() {
        compose.pressBack(compose.activity)
        rest()
    }

    private fun swipe() =
        compose.onRoot().performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(-width * 0.1f, 0f)) }
            up()
        }

    private fun tap(spot: Offset) =
        compose.onRoot().performTouchInput {
            down(spot)
            up()
        }

    private fun whereTheBarHasRepas() =
        compose
            .tab("Repas")
            .fetchSemanticsNode()
            .boundsInRoot.center

    private fun holdGesture() {
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread { dispatcher.dispatchOnBackStarted(backEvent(0f)) }
        compose.waitForIdle()
        compose.runOnUiThread { dispatcher.dispatchOnBackProgressed(backEvent(0.5f)) }
        rest()
    }

    private fun cancelGesture() =
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.dispatchOnBackCancelled() }

    private fun whileHeld(
        behindIsDrawn: () -> Unit,
        touch: () -> Unit,
    ) {
        holdGesture()
        behindIsDrawn()
        touch()
        cancelGesture()
        rest()
    }

    private fun justCancelled(
        behindIsDrawn: () -> Unit,
        touch: () -> Unit,
    ) {
        holdGesture()
        compose.mainClock.autoAdvance = false
        cancelGesture()
        repeat(FRAMES_AFTER_CANCEL) { compose.mainClock.advanceTimeByFrame() }
        behindIsDrawn()
        touch()
        rest()
    }

    private fun tabsDrawn() {
        compose.onAllNodes(isTab).assertCountEquals(Tab.entries.size)
    }

    private fun screenDrawn() {
        compose.onNodeWithText(TOUCHED_TEXT).assertExists()
    }

    /** Over the tabs: the touch leaves them on Aliments, found again by closing the sub-screen. */
    private fun assertTabsUntouched(
        gesture: (() -> Unit, () -> Unit) -> Unit,
        touch: (Offset) -> Unit,
    ) {
        show()
        val meals = whereTheBarHasRepas()
        open(SUB_SCREEN)

        gesture(::tabsDrawn) { touch(meals) }
        back()

        compose.tab("Aliments").assertIsSelected()
    }

    /** Over another sub-screen, which takes the same touch once it is back on top. */
    private fun assertScreenUntouched(
        gesture: (() -> Unit, () -> Unit) -> Unit,
        touch: () -> Unit,
        told: String,
    ) {
        show()
        open(TOUCHED_SCREEN)
        open(SUB_SCREEN)

        gesture(::screenDrawn, touch)
        assertEquals(emptyList<String>(), touches)

        back()
        touch()
        compose.waitForIdle()
        assertEquals(listOf(told), touches)
    }

    @Test
    fun aSwipeDuringAHeldGestureChangesNoTab() = assertTabsUntouched(::whileHeld) { swipe() }

    @Test
    fun aTapOnTheBarDuringAHeldGestureChangesNoTab() = assertTabsUntouched(::whileHeld, ::tap)

    @Test
    fun aSwipeAfterACancelledGestureChangesNoTab() = assertTabsUntouched(::justCancelled) { swipe() }

    @Test
    fun aTapOnTheBarAfterACancelledGestureChangesNoTab() = assertTabsUntouched(::justCancelled, ::tap)

    @Test
    fun aSwipeDuringAHeldGestureMissesTheSubScreenBehind() = assertScreenUntouched(::whileHeld, { swipe() }, "swipe")

    @Test
    fun aTapDuringAHeldGestureMissesTheSubScreenBehind() =
        assertScreenUntouched(::whileHeld, { tap(Offset(100f, 400f)) }, "tap")

    @Test
    fun aSwipeAfterACancelledGestureMissesTheSubScreenBehind() =
        assertScreenUntouched(::justCancelled, { swipe() }, "swipe")

    @Test
    fun aTapAfterACancelledGestureMissesTheSubScreenBehind() =
        assertScreenUntouched(::justCancelled, { tap(Offset(100f, 400f)) }, "tap")

    // Nothing is composed yet for the new screen: the finger is still on the one left.
    @Test
    fun aTouchBeforeTheFirstFrameOfAScreenMissesTheOneLeft() {
        show()
        val meals = whereTheBarHasRepas()
        compose.mainClock.autoAdvance = false
        compose.open(navController)

        tap(meals)
        rest()
        back()

        compose.tab("Aliments").assertIsSelected()
    }
}
