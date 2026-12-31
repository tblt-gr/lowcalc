package io.github.tbltgr.lowcalc.navigation

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import io.github.tbltgr.lowcalc.AppShell
import io.github.tbltgr.lowcalc.Tab
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

/** The destination of the tabs: a tab finds on its entry what a sub-screen leaves for it. */
internal const val TABS = "tabs"

private const val OPENED_AS = "openedAs"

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
        modifier = modifier.ignoringTouches(navController, changingScreens(navController, fade)),
        enterTransition = { fadeIn(fade) },
        exitTransition = { fadeOut(fade) },
        predictivePopEnterTransition = { fadeIn(fade) },
        predictivePopExitTransition = { fadeOut(fade) },
    ) {
        screen(navController, TABS) { AppShell(page = page) }
        graphs()
    }
}

/**
 * A destination of the app: the tabs, or a sub-screen above them. Its screen fills the window and
 * takes a touch only while it is the current one: a back gesture, held or given up, draws the screen
 * behind, and none of the touches that the one in front leaves may reach it.
 */
internal fun NavGraphBuilder.screen(
    navController: NavHostController,
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(route, arguments) { entry ->
        // Taking the pointer over the whole window also keeps it from what is drawn behind.
        val behind = { navController.currentBackStackEntry?.id != entry.id }
        Box(Modifier.fillMaxSize().ignoringTouches(entry.id, behind)) { content(entry) }
    }
}

/**
 * Opens a sub-screen above the current one, unless the current one was opened by this very [route]:
 * asked twice in a row, it is stacked once. The same screen for another argument is another one.
 */
internal fun NavHostController.open(route: String) {
    if (currentBackStackEntry?.savedStateHandle?.get<String>(OPENED_AS) == route) return
    navigate(route)
    // Kept with the entry, through a recreation.
    currentBackStackEntry?.savedStateHandle?.set(OPENED_AS, route)
}

/** Closes the sub-screen of [entry] if it is the current one: asked again, it does nothing. */
internal fun NavHostController.close(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}

/**
 * Whether the screen has just changed, in any way. A screen on its way out is still drawn and would
 * act a second time, and the second tap of a double one would reach what comes under it: a touch is
 * meant for neither until both a double tap and the fade are over. Timed here, as the entries that
 * the library reports as visible can stay two once all is still.
 */
@Composable
private fun changingScreens(
    navController: NavHostController,
    fade: AnimationSpec<Float>,
): () -> Boolean {
    val current =
        navController
            .currentBackStackEntryAsState()
            .value
            ?.id
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    var settled by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(current) {
        if (settled != null) {
            settled = ""
            // The fade may be slowed down by the system, or be instant.
            joinAll(launch { delay(doubleTap) }, launch { animate(0f, 1f, animationSpec = fade) { _, _ -> } })
        }
        settled = current
    }
    // Empty while the screen changes. Before the first frame of that, [screen] closes the one left.
    return { settled == "" }
}

/** Consumes, before any child sees them, the touches that come while [ignored] says so. */
private fun Modifier.ignoringTouches(
    key: Any,
    ignored: () -> Boolean,
) = pointerInput(key) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (ignored()) event.changes.forEach { it.consume() }
        }
    }
}
