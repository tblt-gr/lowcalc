package io.github.tbltgr.lowcalc

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.navigation.DayTab
import io.github.tbltgr.lowcalc.navigation.FoodsTab
import io.github.tbltgr.lowcalc.navigation.MealsTab
import io.github.tbltgr.lowcalc.navigation.SettingsTab
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The whole app, inside [LowCalcTheme]. */
@Composable
fun LowCalcApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    AppNavHost(navController, modifier) { tab -> TabPage(tab, navController) }
}

/** The pager and its bottom bar, whatever the pages hold. */
@Composable
internal fun AppShell(
    modifier: Modifier = Modifier,
    initialTab: Tab = Tab.DAY,
    page: @Composable (Tab) -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = initialTab.ordinal) { Tab.entries.size }
    val scope = rememberCoroutineScope()
    val motion = LowCalcTheme.motion

    // A recreation can cut a swipe short, and the pager restores the position it was at.
    LaunchedEffect(pagerState) { pagerState.scrollToPage(pagerState.currentPage) }

    // Only a neighbour is reached by sliding: going further would run the pages in between past the eye.
    fun show(tab: Tab) {
        scope.launch {
            if (abs(tab.ordinal - pagerState.currentPage) == 1) {
                pagerState.animateScrollToPage(
                    page = tab.ordinal,
                    animationSpec = tween(motion.mediumMillis, easing = motion.easing),
                )
            } else {
                pagerState.scrollToPage(tab.ordinal)
            }
        }
    }

    // Disabled on the first tab, so that the system handles Back and can animate leaving the app.
    BackHandler(enabled = pagerState.targetPage != Tab.DAY.ordinal) { show(Tab.DAY) }

    Column(modifier.fillMaxSize().background(LowCalcTheme.colors.background)) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
            val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            Box(Modifier.fillMaxSize().windowInsetsPadding(insets)) {
                page(Tab.entries[index])
            }
        }
        BottomBar(
            selected = Tab.entries[pagerState.targetPage],
            position = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            onSelect = ::show,
        )
    }
}

/** The page of [tab]. Each tab has a slot, so that a test can replace any page. */
@Composable
internal fun TabPage(
    tab: Tab,
    navController: NavHostController,
    day: @Composable () -> Unit = { DayTab(navController) },
    meals: @Composable () -> Unit = { MealsTab(navController) },
    foods: @Composable () -> Unit = { FoodsTab(navController) },
    settings: @Composable () -> Unit = { SettingsTab(navController, BuildConfig.VERSION_NAME) },
) {
    when (tab) {
        Tab.DAY -> day()
        Tab.MEALS -> meals()
        Tab.FOODS -> foods()
        Tab.SETTINGS -> settings()
    }
}
