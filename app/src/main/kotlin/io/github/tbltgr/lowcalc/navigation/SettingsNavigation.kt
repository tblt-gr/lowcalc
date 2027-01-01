package io.github.tbltgr.lowcalc.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import io.github.tbltgr.lowcalc.feature.settings.ArchivesRoute
import io.github.tbltgr.lowcalc.feature.settings.DataRoute
import io.github.tbltgr.lowcalc.feature.settings.SettingsRoute

private const val ARCHIVES = "settings/archives"

/** The page of the Réglages tab. */
@Composable
internal fun SettingsTab(
    navController: NavHostController,
    versionName: String,
) {
    SettingsRoute(versionName = versionName, data = { DataRoute(onOpenArchives = { navController.open(ARCHIVES) }) })
}

/** The sub-screens of Réglages, whose routes start with `settings/`. */
internal fun NavGraphBuilder.settingsGraph(navController: NavHostController) {
    screen(navController, ARCHIVES) { entry ->
        ArchivesRoute(onBack = { navController.close(entry) })
    }
}
