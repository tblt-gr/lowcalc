package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

internal const val NAME = "Nom de l’aliment"
internal const val ENERGY = "Énergie"
internal const val PROTEIN = "Protéines"
internal const val CARBS = "Glucides"
internal const val FAT = "Lipides"
internal const val SUGAR = "Sucre total"
internal const val SAVE = "Enregistrer"

/** What the form asks of the app. */
internal class FormCalls {
    val all = mutableListOf<String>()
}

internal fun foodForm(
    viewModel: () -> FoodFormViewModel,
    calls: FormCalls,
    dark: Boolean = false,
    scanner: BarcodeScanner = FakeScanner(),
    returnsFood: Boolean = false,
): @Composable () -> Unit =
    {
        val close = { calls.all += "close" }
        // As the app: only the route of the whole scan takes the food, any other form closes.
        val food: (Long) -> Unit = if (returnsFood) { id -> calls.all += "food $id" } else { _ -> close() }
        LowCalcTheme(dark) {
            FoodFormRoute(
                onClose = { close() },
                onOpen = { calls.all += "open $it" },
                onArchive = { calls.all += "archived ${it.id} ${it.name}" },
                onFood = food,
                scanner = scanner,
                viewModel = viewModel(),
            )
        }
    }

internal fun ComposeTestRule.field(label: String): SemanticsNodeInteraction =
    onNode(hasSetTextAction() and hasText(label))

/** As typed in an empty field, or over what it holds. */
internal fun ComposeTestRule.type(
    label: String,
    text: String,
) {
    field(label).performScrollTo().performTextClearance()
    field(label).performTextInput(text)
}
