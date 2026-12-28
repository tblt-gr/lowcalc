package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class ComponentSemanticsTest {
    @get:Rule
    val compose = createComposeRule()

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test
    fun screenTitleAndSectionLabelAreHeadings() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ScreenHeader(title = "Réglages")
                SectionLabel(text = "Thème")
            }
        }

        compose.onNodeWithText("Réglages").assert(isHeading)
        compose.onNodeWithText("Thème").assert(isHeading)
    }

    @Test
    fun anEmptyStateIsAnnouncedInOnePiece() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                EmptyState(title = "Aucun aliment", message = "Ajoute ton premier aliment.")
            }
        }

        compose.onNodeWithText("Aucun aliment").assert(
            SemanticsMatcher("also holds the message") { node ->
                node.config[SemanticsProperties.Text].map { it.text } ==
                    listOf("Aucun aliment", "Ajoute ton premier aliment.")
            },
        )
    }
}
