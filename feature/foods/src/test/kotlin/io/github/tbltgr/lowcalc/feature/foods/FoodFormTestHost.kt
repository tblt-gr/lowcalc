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
        LowCalcTheme(dark) {
            FoodFormRoute(
                onClose = { calls.all += "close" },
                onOpen = { calls.all += "open $it" },
                onArchive = { calls.all += "archived ${it.id} ${it.name}" },
                // The route of the whole scan gives the food back, that of a form closes it.
                onFood = { calls.all += if (returnsFood) "food $it" else "close" },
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
