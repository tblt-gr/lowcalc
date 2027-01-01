package io.github.tbltgr.lowcalc

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import io.github.tbltgr.lowcalc.core.designsystem.component.onRowPressed
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.navigation.DayTab
import io.github.tbltgr.lowcalc.navigation.FoodsTab
import io.github.tbltgr.lowcalc.navigation.MealsTab
import io.github.tbltgr.lowcalc.navigation.SettingsTab
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The whole app, inside [LowCalcTheme]. */
@Composable
fun LowCalcApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    AppNavHost(navController, modifier) { tab -> TabPage(tab, navController) }
}

/**
 * The pager and its bottom bar, whatever the pages hold. While a keyboard is up, the bar waits under it and the
 * page ends above it: both would leave a short window no room for what is typed.
 */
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

    val slide = tween<Float>(motion.mediumMillis, easing = motion.easing)
    val overscroll = rememberOverscrollEffect()
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    var hold by remember { mutableStateOf<Job?>(null) }
    var fingersDown by remember { mutableStateOf(false) }
    // Whether the gesture under way has landed on a row.
    var onARow by remember { mutableStateOf(false) }

    // Compose gives a new touch to a pager still on its way before the row under the finger, and a
    // drag from there would change tab. The settle is carried on where no drag can take it.
    fun keepSettling() {
        val moving = pagerState.isScrollInProgress || overscroll?.isInProgress == true
        if (!moving || dragged || hold?.isActive == true) return
        // At once: the pager asks for the drag right after this.
        hold = scope.launch(start = CoroutineStart.UNDISPATCHED) { pagerState.settleOn(pagerState.targetPage, slide) }
    }

    // A row that goes from under a finger no longer keeps its drag, which the pager would take up. A row
    // of an earlier gesture, cancelled by the system, may say the same when it goes.
    fun holdStill() {
        if (!onARow || pagerState.isScrollInProgress) return
        hold =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                pagerState.scroll(MutatePriority.PreventUserInput) { snapshotFlow { fingersDown }.first { !it } }
            }
    }

    // Only a neighbour is reached by sliding: going further would run the pages in between past the eye.
    fun show(tab: Tab) {
        scope.launch {
            // Not even a tap may interrupt it, so it is ended first.
            hold?.cancelAndJoin()
            if (abs(tab.ordinal - pagerState.currentPage) == 1) {
                pagerState.animateScrollToPage(
                    page = tab.ordinal,
                    animationSpec = slide,
                )
            } else {
                pagerState.scrollToPage(tab.ordinal)
            }
        }
    }

    val density = LocalDensity.current
    val keyboard = WindowInsets.ime
    val typing by remember(density, keyboard) { derivedStateOf { keyboard.getBottom(density) > 0 } }

    // Disabled on the first tab, so that the system handles Back and can animate leaving the app.
    BackHandler(enabled = pagerState.targetPage != Tab.DAY.ordinal) { show(Tab.DAY) }

    Column(modifier.fillMaxSize().background(LowCalcTheme.colors.background)) {
        HorizontalPager(
            state = pagerState,
            modifier =
                Modifier
                    .weight(1f)
                    .onFingers {
                        fingersDown = it
                        if (!it) onARow = false
                    }.onRowPressed(onRowGone = ::holdStill) {
                        onARow = true
                        keepSettling()
                    },
            overscrollEffect = overscroll,
        ) { index ->
            val sides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            val insets =
                WindowInsets.safeDrawing.only(if (typing) sides + WindowInsetsSides.Bottom else sides)
            Box(Modifier.fillMaxSize().windowInsetsPadding(insets)) {
                page(Tab.entries[index])
            }
        }
        if (!typing) {
            BottomBar(
                selected = Tab.entries[pagerState.targetPage],
                position = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                onSelect = ::show,
            )
        }
    }
}

/** Tells [onChange] whether a finger is down, before anything below acts on it. */
private fun Modifier.onFingers(onChange: (Boolean) -> Unit) =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                onChange(awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed })
            }
        }
    }

/** Slides on to [page] at a priority that no drag can take over. */
private suspend fun PagerState.settleOn(
    page: Int,
    spec: AnimationSpec<Float>,
) = scroll(MutatePriority.PreventUserInput) {
    updateTargetPage(page)
    val distance = getOffsetDistanceInPages(page) * (layoutInfo.pageSize + layoutInfo.pageSpacing)
    var travelled = 0f
    animate(0f, distance, animationSpec = spec) { value, _ -> travelled += scrollBy(value - travelled) }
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
