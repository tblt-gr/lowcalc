package io.github.tbltgr.lowcalc

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.navigation.AppNavHost
import io.github.tbltgr.lowcalc.navigation.close
import io.github.tbltgr.lowcalc.navigation.screen

/** Reads its food once, as the form of one will. */
internal class FoodFormModel(
    handle: SavedStateHandle,
) : ViewModel() {
    val id: Int = checkNotNull(handle["id"])
}

@Composable
private fun Action(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(label, modifier.height(48.dp).clickable(onClick = onClick))
}

/**
 * The app with a sub-screen that takes an argument. It closes with the helper or straight through
 * the library, and each tap on it is told to [onTap].
 */
@Composable
internal fun FoodFormsApp(
    onTap: (String) -> Unit,
    onController: (NavHostController) -> Unit,
) {
    val navController = rememberNavController()
    onController(navController)
    LowCalcTheme(darkTheme = false) {
        AppNavHost(
            navController,
            graphs = {
                val id = navArgument("id") { type = NavType.IntType }
                screen(navController, "foods/{id}", listOf(id)) { entry ->
                    val model = viewModel { FoodFormModel(createSavedStateHandle()) }
                    Column(Modifier.fillMaxSize()) {
                        Text("Fiche ${model.id}")
                        Action("Enregistrer", {
                            onTap("save")
                            navController.close(entry)
                        })
                        Action("Retour", {
                            onTap("pop")
                            navController.popBackStack()
                        })
                    }
                }
            },
        ) { tab ->
            TabPage(tab, navController, meals = {}, foods = {}, settings = {})
        }
    }
}
