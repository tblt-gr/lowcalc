package io.github.tbltgr.lowcalc

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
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
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.navigation.open

internal const val SUB_SCREEN = "foods/test"
internal const val SUB_TEXT = "Au-dessus des onglets"

/** A sub-screen as a feature would add one, with nothing in it that takes a touch. */
internal fun NavGraphBuilder.testScreen() {
    composable(SUB_SCREEN) { Box(Modifier.fillMaxSize()) { Text(SUB_TEXT) } }
}

/** A page that remembers how often it was tapped, as a list remembers where it was scrolled. */
@Composable
private fun TappedPage() {
    var taps by rememberSaveable { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) { Text("Touché $taps", Modifier.clickable { taps++ }) }
}

/** The app with its real navigation, a test sub-screen and a page that keeps a state on Aliments. */
@Composable
internal fun NavigationApp(onController: (NavHostController) -> Unit) {
    val navController = rememberNavController()
    onController(navController)
    LowCalcTheme(darkTheme = false) {
        AppNavHost(navController, graphs = { testScreen() }) { tab ->
            TabPage(tab, navController, foods = { TappedPage() }, settings = {})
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
