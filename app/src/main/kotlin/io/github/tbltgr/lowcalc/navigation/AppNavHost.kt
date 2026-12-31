package io.github.tbltgr.lowcalc.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import io.github.tbltgr.lowcalc.AppShell
import io.github.tbltgr.lowcalc.Tab
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

private const val TABS = "tabs"

/**
 * The tabs, with their bottom bar, and above them the sub-screens of [graphs], which crossfade in and
 * out. A back gesture runs the same fade under the finger.
 */
@Composable
internal fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    graphs: NavGraphBuilder.() -> Unit = {
        dayGraph(navController)
        mealsGraph(navController)
        foodsGraph(navController)
        settingsGraph(navController)
    },
    page: @Composable (Tab) -> Unit,
) {
    val motion = LowCalcTheme.motion
    val fade = tween<Float>(motion.longMillis, easing = motion.easing)
    NavHost(
        navController = navController,
        startDestination = TABS,
        modifier = modifier,
        enterTransition = { fadeIn(fade) },
        exitTransition = { fadeOut(fade) },
        predictivePopEnterTransition = { fadeIn(fade) },
        predictivePopExitTransition = { fadeOut(fade) },
    ) {
        composable(TABS) {
            val current by navController.currentBackStackEntryAsState()
            // Still seen under a sub-screen that comes or goes, where a touch is not meant for them.
            val covered = current?.destination?.route.let { it != null && it != TABS }
            AppShell(if (covered) Modifier.ignoringTouches() else Modifier, page = page)
        }
        graphs()
    }
}

/** Opens a sub-screen, once however many times it is asked for in a row. */
internal fun NavHostController.open(route: String) {
    navigate(route) { launchSingleTop = true }
}

private fun Modifier.ignoringTouches() =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
