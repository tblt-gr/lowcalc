package io.github.tbltgr.lowcalc

import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.tbltgr.lowcalc.navigation.close
import org.junit.Assert.assertEquals
import org.junit.Test

/** Opening and closing sub-screens, as the screens to come will do it. */
class SubScreenTest : SubScreens() {
    @Test
    fun anotherArgumentOpensAScreenAboveTheFirst() {
        show()

        open(1, 2)

        assertOnFood(2)
        back()
        assertOnFood(1)
        back()
        assertOnTabs()
    }

    @Test
    fun theSameRouteAskedTwiceInARowIsStackedOnce() {
        show()

        open(1, 2, 2)

        back()
        assertOnFood(1)
    }

    @Test
    fun theSameRouteIsStillStackedOnceAfterARecreation() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { FoodFormsApp(onTap = {}) { navController = it } }
        compose.tab("Aliments").performClick()
        open(1)

        restoration.emulateSavedInstanceStateRestore()
        open(1)

        assertOnFood(1)
        back()
        assertOnTabs()
    }

    @Test
    fun twoTapsOnSaveSaveOnce() {
        show()
        open(1)

        tapTwice("Enregistrer")

        assertEquals(listOf("save"), taps)
        assertOnTabs()
    }

    @Test
    fun twoTapsOnACloseThatGoesStraightToTheLibraryLeaveTheTabs() {
        show()
        open(1)

        tapTwice("Retour")

        assertEquals(listOf("pop"), taps)
        assertOnTabs()
    }

    @Test
    fun twoTapsOnTheUpperOfTwoScreensCloseOnlyIt() {
        show()
        open(1, 2)

        tapTwice("Retour")

        assertOnFood(1)
    }

    // Without any touch: a screen reader, or an effect that fires again.
    @Test
    fun closingTheSameScreenTwiceClosesOnlyIt() {
        show()
        open(1, 2)

        compose.runOnUiThread {
            val second = checkNotNull(navController.currentBackStackEntry)
            navController.close(second)
            navController.close(second)
        }
        compose.waitForIdle()

        assertOnFood(1)
    }

    @Test
    fun aScreenClosedByBackNoLongerSaves() {
        show()
        open(1)
        val save =
            compose
                .onNodeWithText("Enregistrer")
                .fetchSemanticsNode()
                .boundsInRoot.center
        compose.mainClock.autoAdvance = false
        compose.pressBack(compose.activity)
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("Fiche 1").assertExists()

        compose.onRoot().performTouchInput {
            down(save)
            up()
        }
        compose.mainClock.autoAdvance = true
        rest()

        assertEquals(emptyList<String>(), taps)
        assertOnTabs()
    }
}
