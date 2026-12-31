package io.github.tbltgr.lowcalc.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import io.github.tbltgr.lowcalc.feature.foods.FoodsScreen

/** The page of the Aliments tab. */
@Composable
internal fun FoodsTab(navController: NavHostController) {
    FoodsScreen()
}

/** The sub-screens of Aliments, whose routes start with `foods/`. */
internal fun NavGraphBuilder.foodsGraph(navController: NavHostController) {
}
