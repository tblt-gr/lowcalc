package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.navigation.NavHostController
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class NavigationTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    private fun show() {
        compose.setContent { NavigationApp { navController = it } }
    }

    private fun open() {
        compose.open(navController)
        compose.waitForIdle()
    }

    private fun back() {
        compose.waitForIdle()
        compose.pressBack(compose.activity)
        compose.waitForIdle()
    }

    private fun assertOnSubScreen() {
        compose.onNodeWithText(SUB_TEXT).assertIsDisplayed()
        compose.onAllNodes(isTab).assertCountEquals(0)
    }

    private fun assertBackOnFoods() {
        compose.onNodeWithText(SUB_TEXT).assertDoesNotExist()
        compose.tab("Aliments").assertIsSelected()
        compose.onNodeWithText("Touché 1").assertIsDisplayed()
    }

    @Test
    fun aSubScreenHidesTheBottomBarAndBackReturnsToTheTabAsItWas() {
        show()
        compose.leaveAMarkOnFoods()

        open()
        assertOnSubScreen()

        back()
        assertBackOnFoods()
    }

    @Test
    fun aSwipeOnASubScreenChangesNoTab() {
        show()
        compose.leaveAMarkOnFoods()
        open()

        compose.onRoot().performTouchInput { swipeLeft() }
        compose.onRoot().performTouchInput { swipeRight() }

        assertOnSubScreen()
        back()
        assertBackOnFoods()
    }

    @Test
    fun aRecreationKeepsTheSubScreenAndTheTabBehindIt() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { NavigationApp { navController = it } }
        compose.leaveAMarkOnFoods()
        open()

        restoration.emulateSavedInstanceStateRestore()

        assertOnSubScreen()
        back()
        assertBackOnFoods()
    }

    @Test
    fun backOnTheTabsStillReturnsToTheDayThenLeaves() {
        show()
        compose.runOnUiThread { assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks()) }
        compose.tab("Aliments").performClick()
        open()
        back()

        back()
        compose.tab("Journée").assertIsSelected()
        assertFalse(compose.activity.isFinishing)
        compose.runOnUiThread { assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks()) }

        back()
        assertTrue(compose.activity.isFinishing)
    }

    @Test
    fun theSameDestinationOpenedTwiceIsStackedOnce() {
        show()
        compose.leaveAMarkOnFoods()

        open()
        open()
        back()

        assertBackOnFoods()
    }

    // The tabs are still composed under a sub-screen that is fading in.
    @Test
    fun backWhileASubScreenAppearsClosesItAndKeepsTheTab() {
        show()
        compose.leaveAMarkOnFoods()
        compose.mainClock.autoAdvance = false
        compose.open(navController)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("Touché 1").assertExists()

        compose.pressBack(compose.activity)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertBackOnFoods()
    }

    @Test
    fun aSwipeWhileASubScreenAppearsChangesNoTab() {
        show()
        compose.leaveAMarkOnFoods()
        compose.mainClock.autoAdvance = false
        compose.open(navController)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("Touché 1").assertExists()

        compose.onRoot().performTouchInput { swipeLeft(durationMillis = 48) }
        compose.mainClock.autoAdvance = true
        back()

        assertBackOnFoods()
    }

    @Test
    fun aTapOnTheBarWhileASubScreenAppearsChangesNoTab() {
        show()
        compose.leaveAMarkOnFoods()
        val meals =
            compose
                .tab("Repas")
                .fetchSemanticsNode()
                .boundsInRoot.center
        compose.mainClock.autoAdvance = false
        compose.open(navController)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("Touché 1").assertExists()

        compose.onRoot().performTouchInput {
            down(meals)
            up()
        }
        compose.mainClock.autoAdvance = true
        back()

        assertBackOnFoods()
    }
}
