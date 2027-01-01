package io.github.tbltgr.lowcalc.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import io.github.tbltgr.lowcalc.feature.settings.DataRoute
import io.github.tbltgr.lowcalc.feature.settings.SettingsRoute

/** The page of the Réglages tab. */
@Composable
internal fun SettingsTab(
    navController: NavHostController,
    versionName: String,
) {
    SettingsRoute(versionName = versionName, data = { DataRoute(onOpenArchives = {}) })
}

/** The sub-screens of Réglages, whose routes start with `settings/`. */
internal fun NavGraphBuilder.settingsGraph(navController: NavHostController) {
}
