package io.github.tbltgr.lowcalc.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import io.github.tbltgr.lowcalc.feature.meals.ArchivedMeal
import io.github.tbltgr.lowcalc.feature.meals.ComposerRoute
import io.github.tbltgr.lowcalc.feature.meals.MealsRoute

private const val NEW_MEAL = "meals/new"

// What the composer leaves on the entry of the tabs when it archives its meal.
private const val ARCHIVED_ID = "meals.archivedId"
private const val ARCHIVED_NAME = "meals.archivedName"

/** The page of the Repas tab. */
@Composable
internal fun MealsTab(navController: NavHostController) {
    val current by navController.currentBackStackEntryAsState()
    val tabs = remember(current) { navController.getBackStackEntry(TABS) }.savedStateHandle
    val archivedId by tabs.getStateFlow<Long?>(ARCHIVED_ID, null).collectAsStateWithLifecycle()
    MealsRoute(
        onAdd = { navController.open(NEW_MEAL) },
        onOpen = { navController.open("meals/$it") },
        archived = archivedId?.let { ArchivedMeal(it, tabs.get<String>(ARCHIVED_NAME).orEmpty()) },
        // Taken: it is offered once.
        onArchivedReceive = { tabs[ARCHIVED_ID] = null },
    )
}

/** The sub-screens of Repas, whose routes start with `meals/`. */
internal fun NavGraphBuilder.mealsGraph(navController: NavHostController) {
    screen(navController, NEW_MEAL) { MealComposer(navController, it) }
    screen(navController, "meals/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
        MealComposer(navController, it)
    }
}

@Composable
private fun MealComposer(
    navController: NavHostController,
    entry: NavBackStackEntry,
) {
    val scanned by
        entry.savedStateHandle.getStateFlow<Long?>(SCANNED_FOOD_ID_KEY, null).collectAsStateWithLifecycle()
    ComposerRoute(
        onClose = { navController.close(entry) },
        onArchive = { meal ->
            // The composer is only ever opened from the tabs, whose list offers to undo.
            val tabs = navController.getBackStackEntry(TABS).savedStateHandle
            tabs[ARCHIVED_NAME] = meal.name
            tabs[ARCHIVED_ID] = meal.id
            navController.close(entry)
        },
        scanned = scanned,
        // Taken: it adds one line.
        onScanTake = { entry.savedStateHandle[SCANNED_FOOD_ID_KEY] = null },
        onScan = { navController.open(SCAN_FOOD_ROUTE) },
    )
}
