package io.github.tbltgr.lowcalc.navigation

import android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import io.github.tbltgr.lowcalc.feature.foods.ArchivedFood
import io.github.tbltgr.lowcalc.feature.foods.FoodFormRoute
import io.github.tbltgr.lowcalc.feature.foods.FoodsRoute

private const val NEW_FOOD = "foods/new"

// What a form leaves on the entry of the tabs when it archives its food.
private const val ARCHIVED_ID = "foods.archivedId"
private const val ARCHIVED_NAME = "foods.archivedName"

/** The page of the Aliments tab. */
@Composable
internal fun FoodsTab(navController: NavHostController) {
    val current by navController.currentBackStackEntryAsState()
    val tabs = remember(current) { navController.getBackStackEntry(TABS) }.savedStateHandle
    val archivedId by tabs.getStateFlow<Long?>(ARCHIVED_ID, null).collectAsStateWithLifecycle()
    FoodsRoute(
        onAdd = { navController.open(NEW_FOOD) },
        onOpen = { navController.open("foods/$it") },
        archived = archivedId?.let { ArchivedFood(it, tabs.get<String>(ARCHIVED_NAME).orEmpty()) },
        // Taken: it is offered once.
        onArchivedReceive = { tabs[ARCHIVED_ID] = null },
    )
}

/** The sub-screens of Aliments, whose routes start with `foods/`. */
internal fun NavGraphBuilder.foodsGraph(navController: NavHostController) {
    val barcode =
        navArgument("barcode") {
            type = NavType.StringType
            nullable = true
        }
    screen(navController, "$NEW_FOOD?barcode={barcode}", listOf(barcode)) { FoodForm(navController, it) }
    screen(navController, "foods/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
        FoodForm(navController, it)
    }
}

@Composable
private fun FoodForm(
    navController: NavHostController,
    entry: NavBackStackEntry,
) {
    ResizeForKeyboard()
    FoodFormRoute(
        onClose = { navController.close(entry) },
        onOpen = { navController.open("foods/$it") },
        onArchive = { food ->
            // To the list, over whatever forms are under this one.
            if (navController.currentBackStackEntry?.id == entry.id) {
                val tabs = navController.getBackStackEntry(TABS).savedStateHandle
                tabs[ARCHIVED_NAME] = food.name
                tabs[ARCHIVED_ID] = food.id
                navController.popBackStack(TABS, inclusive = false)
            }
        },
    )
}

/**
 * Has the window resized for the keyboard rather than panned: the app is then told the height of the keyboard,
 * and keeps the typed field and the button above it. It stays so, which suits every screen.
 */
@Composable
private fun ResizeForKeyboard() {
    val window = LocalActivity.current?.window
    LaunchedEffect(window) {
        // Deprecated as a way to lay out, which the app does with insets: still what asks for those of the keyboard.
        @Suppress("DEPRECATION")
        window?.setSoftInputMode(SOFT_INPUT_ADJUST_RESIZE)
    }
}
