package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun top(text: String) =
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .positionInRoot.y

    @Test
    fun theDataIsBelowTheThemeAndTheCreditAboveTheVersion() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                SettingsScreen(
                    state = SettingsUiState.Ready(ThemeMode.SYSTEM),
                    versionName = "9.9.9",
                    onSelectTheme = {},
                    data = { Text("Les données") },
                )
            }
        }

        val credit =
            "Les produits scannés viennent d’Open Food Facts (openfoodfacts.org), base sous licence ODbL."
        val order = listOf("Thème", "Les données", credit, "Version 9.9.9").map(::top)

        assertTrue(order.toString(), order == order.sorted() && order.distinct().size == order.size)
    }
}
