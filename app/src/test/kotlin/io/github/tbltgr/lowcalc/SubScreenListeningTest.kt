package io.github.tbltgr.lowcalc

import androidx.activity.BackEventCompat
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Test

// Changes of screen that overlap or are undone, none of which may leave the app deaf.
class SubScreenListeningTest : SubScreens() {
    @Test
    fun touchesComeBackOnceAScreenIsGone() {
        show()
        open(1)

        back()

        assertTakesTouches()
    }

    @Test
    fun aScreenClosedInTheFrameItIsOpenedLeavesTheAppListening() {
        show()

        compose.runOnUiThread {
            navController.navigate("foods/1")
            navController.popBackStack()
        }
        rest()

        assertOnTabs()
        assertTakesTouches()
    }

    @Test
    fun aScreenReplacedInOneGoLeavesTheAppListening() {
        show()
        open(1)

        compose.runOnUiThread {
            navController.popBackStack()
            navController.navigate("foods/2")
        }
        rest()
        assertOnFood(2)
        tapTwice("Retour")

        assertOnTabs()
        assertTakesTouches()
    }

    @Test
    fun aScreenClosedWhileItAppearsLeavesTheAppListening() {
        show()
        compose.mainClock.autoAdvance = false
        compose.open(navController, "foods/1")
        repeat(3) { compose.mainClock.advanceTimeByFrame() }

        compose.pressBack(compose.activity)
        compose.mainClock.autoAdvance = true
        rest()

        assertOnTabs()
        assertTakesTouches()
    }

    @Test
    fun aRecreationWhileAScreenAppearsLeavesItListening() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { FoodFormsApp(onTap = {}) { navController = it } }
        compose.tab("Aliments").performClick()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.open(navController, "foods/1")
        repeat(3) { compose.mainClock.advanceTimeByFrame() }

        compose.mainClock.autoAdvance = true
        restoration.emulateSavedInstanceStateRestore()
        rest()
        tapTwice("Retour")

        assertOnTabs()
        assertTakesTouches()
    }

    @Test
    fun aCancelledBackGestureLeavesTheSubScreenListening() {
        show()
        open(1)
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread {
            dispatcher.dispatchOnBackStarted(
                BackEventCompat(0f, 0f, 0f, BackEventCompat.EDGE_LEFT),
            )
        }
        compose.waitForIdle()
        compose.runOnUiThread {
            dispatcher.dispatchOnBackProgressed(
                BackEventCompat(99f, 0f, 0.5f, BackEventCompat.EDGE_LEFT),
            )
        }
        compose.waitForIdle()
        compose.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
        rest()

        compose.onNodeWithText("Enregistrer").performClick()
        rest()

        assertEquals(listOf("save"), taps)
        assertOnTabs()
    }
}
