package io.github.tbltgr.lowcalc.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import io.github.tbltgr.lowcalc.feature.meals.MealsScreen

/** The page of the Repas tab. */
@Composable
internal fun MealsTab(navController: NavHostController) {
    MealsScreen()
}

/** The sub-screens of Repas, whose routes start with `meals/`. */
internal fun NavGraphBuilder.mealsGraph(navController: NavHostController) {
}
