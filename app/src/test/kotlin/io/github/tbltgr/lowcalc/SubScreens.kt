package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.navigation.NavHostController
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Longer than a double tap: what a touch waits for after a change of screen.
internal const val SCREEN_AT_REST_MILLIS = 400L

/** The food forms of a test, over the Aliments tab, and a finger on them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
abstract class SubScreens {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected lateinit var navController: NavHostController

    protected val taps = mutableListOf<String>()

    protected fun show() {
        compose.setContent { FoodFormsApp(onTap = { taps += it }) { navController = it } }
        compose.tab("Aliments").performClick()
        compose.waitForIdle()
    }

    /** As a finger finds it: a moment after the screen has changed. */
    protected fun rest() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(SCREEN_AT_REST_MILLIS)
        compose.waitForIdle()
    }

    protected fun open(vararg ids: Int) =
        ids.forEach {
            compose.open(navController, "foods/$it")
            rest()
        }

    protected fun back() {
        compose.pressBack(compose.activity)
        rest()
    }

    protected fun assertOnFood(id: Int) {
        compose.onNodeWithText("Fiche $id").assertIsDisplayed()
        compose.onAllNodes(isTab).assertCountEquals(0)
    }

    protected fun assertOnTabs() {
        compose.onAllNodes(isTab).assertCountEquals(Tab.entries.size)
        compose.tab("Aliments").assertIsSelected()
    }

    /** Two taps on the same spot, a few frames apart. */
    protected fun tapTwice(label: String) {
        val spot =
            compose
                .onNodeWithText(label)
                .fetchSemanticsNode()
                .boundsInRoot.center
        compose.mainClock.autoAdvance = false
        repeat(2) {
            compose.onRoot().performTouchInput {
                down(spot)
                up()
            }
            repeat(5) { compose.mainClock.advanceTimeByFrame() }
        }
        compose.mainClock.autoAdvance = true
        rest()
    }

    /** A tab answers to a finger. */
    protected fun assertTakesTouches() {
        val meals =
            compose
                .tab("Repas")
                .fetchSemanticsNode()
                .boundsInRoot.center
        compose.onRoot().performTouchInput {
            down(meals)
            up()
        }
        compose.waitForIdle()
        compose.tab("Repas").assertIsSelected()
    }
}
