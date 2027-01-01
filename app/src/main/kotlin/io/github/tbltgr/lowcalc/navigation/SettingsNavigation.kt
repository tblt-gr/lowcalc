package io.github.tbltgr.lowcalc.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import io.github.tbltgr.lowcalc.feature.settings.ArchivesRoute
import io.github.tbltgr.lowcalc.feature.settings.DataRoute
import io.github.tbltgr.lowcalc.feature.settings.IMPORT_DOCUMENT
import io.github.tbltgr.lowcalc.feature.settings.ImportRoute
import io.github.tbltgr.lowcalc.feature.settings.SettingsRoute

private const val ARCHIVES = "settings/archives"
private const val IMPORT = "settings/import"

/** The page of the Réglages tab. */
@Composable
internal fun SettingsTab(
    navController: NavHostController,
    versionName: String,
) {
    SettingsRoute(
        versionName = versionName,
        data = {
            DataRoute(
                onOpenArchives = { navController.open(ARCHIVES) },
                onImport = { navController.open("$IMPORT?$IMPORT_DOCUMENT=${Uri.encode(it.toString())}") },
            )
        },
    )
}

/** The sub-screens of Réglages, whose routes start with `settings/`. */
internal fun NavGraphBuilder.settingsGraph(navController: NavHostController) {
    screen(navController, ARCHIVES) { entry ->
        ArchivesRoute(onBack = { navController.close(entry) })
    }
    val document =
        navArgument(IMPORT_DOCUMENT) {
            type = NavType.StringType
            nullable = true
        }
    screen(navController, "$IMPORT?$IMPORT_DOCUMENT={$IMPORT_DOCUMENT}", listOf(document)) { entry ->
        ImportRoute(onClose = { navController.close(entry) })
    }
}
