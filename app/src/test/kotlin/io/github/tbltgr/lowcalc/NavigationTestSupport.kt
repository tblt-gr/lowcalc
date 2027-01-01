package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.navigation.open
import io.github.tbltgr.lowcalc.navigation.screen

internal const val SUB_SCREEN = "foods/test"
internal const val SUB_TEXT = "Au-dessus des onglets"

internal const val TOUCHED_SCREEN = "foods/touched"
internal const val TOUCHED_TEXT = "Sous un autre écran"

/**
 * Two sub-screens as a feature would add them: [SUB_SCREEN] has nothing that takes a touch, and
 * [TOUCHED_SCREEN] takes a tap or a swipe anywhere and tells it to [onTouch].
 */
private fun NavGraphBuilder.testScreens(
    navController: NavHostController,
    onTouch: (String) -> Unit,
) {
    screen(navController, SUB_SCREEN) { Box(Modifier.fillMaxSize()) { Text(SUB_TEXT) } }
    screen(navController, TOUCHED_SCREEN) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable { onTouch("tap") }
                .draggable(rememberDraggableState {}, Orientation.Horizontal, onDragStarted = { onTouch("swipe") }),
        ) { Text(TOUCHED_TEXT) }
    }
}

/** A page that remembers how often it was tapped, as a list remembers where it was scrolled. */
@Composable
private fun TappedPage() {
    var taps by rememberSaveable { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) { Text("Touché $taps", Modifier.clickable { taps++ }) }
}

/** The app with its real navigation, test sub-screens and a page that keeps a state on Aliments. */
@Composable
internal fun NavigationApp(
    onTouch: (String) -> Unit = {},
    onController: (NavHostController) -> Unit,
) {
    val navController = rememberNavController()
    onController(navController)
    LowCalcTheme(darkTheme = false) {
        AppNavHost(navController, graphs = { testScreens(navController, onTouch) }) { tab ->
            TabPage(tab, navController, meals = {}, foods = { TappedPage() }, settings = {})
        }
    }
}

/** To Aliments, with its page changed once. */
internal fun ComposeContentTestRule.leaveAMarkOnFoods() {
    tab("Aliments").performClick()
    onNodeWithText("Touché 0").performClick()
    waitForIdle()
}

internal fun ComposeContentTestRule.open(
    navController: NavHostController,
    route: String = SUB_SCREEN,
) {
    runOnUiThread { navController.open(route) }
}

internal fun ComposeContentTestRule.pressBack(activity: ComponentActivity) {
    runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
}
