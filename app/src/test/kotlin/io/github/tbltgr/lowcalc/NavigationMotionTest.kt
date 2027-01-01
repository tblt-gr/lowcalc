package io.github.tbltgr.lowcalc

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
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

// Frames go by between the request and the start of the fade. Then, past the medium duration of the
// theme but short of the long one, and past the long one.
private const val FRAMES_BEFORE_THE_FADE = 3
private const val BEFORE_THE_END = 215L
private const val AFTER_THE_END = 48L

private fun backEvent(progress: Float) = BackEventCompat(progress * 100, 500f, progress, BackEventCompat.EDGE_LEFT)

private typealias ActivityRule = AndroidComposeTestRule<*, ComponentActivity>

private fun ActivityRule.startGesture() {
    runOnUiThread { activity.onBackPressedDispatcher.dispatchOnBackStarted(backEvent(0f)) }
    waitForIdle()
    runOnUiThread { activity.onBackPressedDispatcher.dispatchOnBackProgressed(backEvent(0.5f)) }
    waitForIdle()
}

private fun ActivityRule.cancelGesture() {
    runOnUiThread { activity.onBackPressedDispatcher.dispatchOnBackCancelled() }
    waitForIdle()
}

/** Only the sub-screen, or only the tabs. */
private fun ActivityRule.assertShown(sub: Boolean) {
    onAllNodes(isTab).assertCountEquals(if (sub) 0 else Tab.entries.size)
    if (sub) onNodeWithText(SUB_TEXT).assertExists() else onNodeWithText(SUB_TEXT).assertDoesNotExist()
}

/** The sub-screen on its way in or out, and the predictive back gesture. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class NavigationMotionTest {
    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    private fun showFoods() {
        compose.setContent { NavigationApp { navController = it } }
        compose.leaveAMarkOnFoods()
    }

    private fun openFully() {
        compose.open(navController)
        compose.waitForIdle()
    }

    private fun assertBothShown() {
        compose.onNodeWithText(SUB_TEXT).assertExists()
        compose.onNodeWithText("Touché 1").assertExists()
    }

    private fun subScreenBounds() = compose.onNodeWithText(SUB_TEXT).fetchSemanticsNode().boundsInRoot

    private fun assertTakesTheLongDuration(sub: Boolean) {
        repeat(FRAMES_BEFORE_THE_FADE) { compose.mainClock.advanceTimeByFrame() }
        compose.mainClock.advanceTimeBy(BEFORE_THE_END)
        assertBothShown()
        compose.mainClock.advanceTimeBy(AFTER_THE_END)
        compose.assertShown(sub)
    }

    @Test
    fun openingAndClosingTakeTheLongDurationOfTheTheme() {
        showFoods()
        compose.mainClock.autoAdvance = false

        compose.open(navController)
        assertTakesTheLongDuration(sub = true)

        compose.pressBack(compose.activity)
        assertTakesTheLongDuration(sub = false)
    }

    @Test
    fun aBackGestureShowsTheTabsAndGivesThemUpWhenCancelled() {
        showFoods()
        openFully()
        val before = subScreenBounds()

        compose.startGesture()
        assertBothShown()
        // The same fade as the rest, not the shrinking of the library.
        assertEquals(before, subScreenBounds())

        compose.cancelGesture()
        compose.assertShown(sub = true)
    }

    @Test
    fun aBackGestureCarriedThroughClosesTheSubScreen() {
        showFoods()
        openFully()
        compose.startGesture()
        compose.mainClock.autoAdvance = false

        compose.pressBack(compose.activity)
        compose.mainClock.advanceTimeBy(BEFORE_THE_END + AFTER_THE_END)

        compose.assertShown(sub = false)
        compose.tab("Aliments").assertIsSelected()
    }
}

/** The same with system animations off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class NavigationWithoutMotionTest {
    private object AnimationsOff : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>(ComposeUiTestConfig(effectContext = AnimationsOff))

    private lateinit var navController: NavHostController

    private fun showFoods() {
        compose.setContent { NavigationApp { navController = it } }
        compose.leaveAMarkOnFoods()
    }

    private fun frames() = repeat(3) { compose.mainClock.advanceTimeByFrame() }

    @Test
    fun aSubScreenOpensAndClosesAtOnce() {
        showFoods()
        compose.mainClock.autoAdvance = false

        compose.open(navController)
        frames()
        compose.assertShown(sub = true)

        compose.pressBack(compose.activity)
        frames()
        compose.assertShown(sub = false)
    }

    @Test
    fun aCancelledBackGestureLeavesTheSubScreen() {
        showFoods()
        compose.open(navController)
        compose.waitForIdle()

        compose.startGesture()
        compose.cancelGesture()

        compose.assertShown(sub = true)
    }

    // Nothing fades: the second tap of a double one must still find the screen beneath closed to it.
    @Test
    fun twoTapsStillCloseOnlyOneOfTwoScreens() {
        compose.setContent { FoodFormsApp(onTap = {}) { navController = it } }
        listOf("foods/1", "foods/2").forEach {
            compose.open(navController, it)
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(SCREEN_AT_REST_MILLIS)
        }
        val close =
            compose
                .onNodeWithText("Retour")
                .fetchSemanticsNode()
                .boundsInRoot.center
        compose.mainClock.autoAdvance = false

        repeat(2) {
            compose.onRoot().performTouchInput {
                down(close)
                up()
            }
            repeat(5) { compose.mainClock.advanceTimeByFrame() }
        }

        compose.onNodeWithText("Fiche 1").assertExists()
    }
}

/** The same with animations slowed down, as a setting of the system allows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class NavigationSlowMotionTest {
    private object Slowed : MotionDurationScale {
        override val scaleFactor = 3f
    }

    @get:Rule(order = 0)
    val bareActivity = BareActivityRule()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>(ComposeUiTestConfig(effectContext = Slowed))

    private lateinit var navController: NavHostController

    // Past the time of a double tap, with the tabs still fading out under the sub-screen.
    @Test
    fun aSwipeLateInAFadeStillChangesNoTab() {
        compose.setContent { NavigationApp { navController = it } }
        compose.leaveAMarkOnFoods()
        compose.mainClock.autoAdvance = false
        compose.open(navController)
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Touché 1").assertExists()

        compose.onRoot().performTouchInput { swipeLeft(durationMillis = 48) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(SCREEN_AT_REST_MILLIS)
        compose.pressBack(compose.activity)
        compose.waitForIdle()

        compose.tab("Aliments").assertIsSelected()
        compose.onNodeWithText("Touché 1").assertExists()
    }

    // The new screen is the current one and on top: only the wait for the fade keeps this tap from it.
    @Test
    fun aTapLateInAFadeMissesTheScreenThatAppears() {
        val touches = mutableListOf<String>()
        compose.setContent { NavigationApp(onTouch = { touches += it }) { navController = it } }
        compose.leaveAMarkOnFoods()
        compose.mainClock.autoAdvance = false
        compose.open(navController, TOUCHED_SCREEN)
        compose.mainClock.advanceTimeBy(500)
        // Still fading out under it.
        compose.onNodeWithText("Touché 1").assertExists()

        compose.onRoot().performTouchInput { click() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(emptyList<String>(), touches)

        compose.mainClock.advanceTimeBy(SCREEN_AT_REST_MILLIS)
        compose.onRoot().performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(listOf("tap"), touches)
    }
}
