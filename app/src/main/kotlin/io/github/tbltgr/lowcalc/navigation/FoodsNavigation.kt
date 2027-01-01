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
import io.github.tbltgr.lowcalc.feature.foods.ArchivedFood
import io.github.tbltgr.lowcalc.feature.foods.BarcodeScanner
import io.github.tbltgr.lowcalc.feature.foods.CameraBarcodeScanner
import io.github.tbltgr.lowcalc.feature.foods.FoodFormRoute
import io.github.tbltgr.lowcalc.feature.foods.FoodsRoute

private const val NEW_FOOD = "foods/new"

/**
 * The whole scan, for a screen that needs a food. When it ends on one, it leaves its id on the entry it was
 * opened from, under [SCANNED_FOOD_ID_KEY], and closes. Given up, it closes and leaves nothing.
 */
internal const val SCAN_FOOD_ROUTE = "foods/scan"

internal const val SCANNED_FOOD_ID_KEY = "scannedFoodId"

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
internal fun NavGraphBuilder.foodsGraph(
    navController: NavHostController,
    scanner: BarcodeScanner = CameraBarcodeScanner,
) {
    val barcode =
        navArgument("barcode") {
            type = NavType.StringType
            nullable = true
        }
    // What tells the form that it is that of the scan, and starts with the camera.
    val scan =
        navArgument("scan") {
            type = NavType.BoolType
            defaultValue = true
        }
    screen(navController, "$NEW_FOOD?barcode={barcode}", listOf(barcode)) { FoodForm(navController, it, scanner) }
    screen(navController, SCAN_FOOD_ROUTE, listOf(scan)) { FoodForm(navController, it, scanner) }
    screen(navController, "foods/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
        FoodForm(navController, it, scanner)
    }
}

@Composable
private fun FoodForm(
    navController: NavHostController,
    entry: NavBackStackEntry,
    scanner: BarcodeScanner,
) {
    FoodFormRoute(
        onClose = { navController.close(entry) },
        onOpen = { navController.open("foods/$it") },
        onArchive = { food ->
            // For the list to offer, if it is what shows next. Under another form it would be offered long
            // after, or for a food restored from that form.
            val below = navController.previousBackStackEntry
            if (below?.destination?.route == TABS) {
                below.savedStateHandle[ARCHIVED_NAME] = food.name
                below.savedStateHandle[ARCHIVED_ID] = food.id
            }
            navController.close(entry)
        },
        onFood = { id ->
            // The answer of the whole scan: any other form only closes.
            val scan = entry.destination.route == SCAN_FOOD_ROUTE
            if (scan && navController.currentBackStackEntry?.id == entry.id) {
                navController.previousBackStackEntry?.savedStateHandle?.set(SCANNED_FOOD_ID_KEY, id)
            }
            navController.close(entry)
        },
        scanner = scanner,
    )
}
