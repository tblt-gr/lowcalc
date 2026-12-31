package io.github.tbltgr.lowcalc.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import io.github.tbltgr.lowcalc.feature.day.DayScreen

/** The page of the Journée tab. */
@Composable
internal fun DayTab(navController: NavHostController) {
    DayScreen()
}

/** The sub-screens of Journée, whose routes start with `day/`. */
internal fun NavGraphBuilder.dayGraph(navController: NavHostController) {
}
