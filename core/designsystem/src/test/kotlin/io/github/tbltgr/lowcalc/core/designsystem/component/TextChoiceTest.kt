package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val LABELS = listOf("Aucun", "Tout", "Valeur")

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class TextChoiceTest {
    @get:Rule
    val compose = createComposeRule()

    private var selected by mutableStateOf<String?>(null)
    private var error by mutableStateOf<String?>(null)
    private var disabled by mutableStateOf(emptySet<String>())
    private var clearLabel: String? = null
    private val calls = mutableListOf<String>()

    private fun show() =
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                TextChoice(
                    label = "Dont sucre libre",
                    options = LABELS.map { TextOption(it, it, enabled = it !in disabled) },
                    selected = selected,
                    onSelect = { calls += it },
                    error = error,
                    clearLabel = clearLabel,
                )
            }
        }

    @Test
    fun theLabelIsShownAndEachOptionIsARadioButtonOfOneGroup() {
        show()

        compose.onNodeWithText("Dont sucre libre").assertExists()
        LABELS.forEach { label ->
            val option = compose.onNodeWithText(label)
            option.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            option.assertIsNotSelected()
            option.assertHeightIsAtLeast(48.dp)
            val parent = checkNotNull(option.fetchSemanticsNode().parent)
            assertEquals(true, SemanticsProperties.SelectableGroup in parent.config)
        }
    }

    @Test
    fun aTapIsReportedEvenOnTheChosenOption() {
        selected = "Tout"
        show()

        compose.onNodeWithText("Tout").assertIsSelected().performClick()
        compose.onNodeWithText("Aucun").assertIsNotSelected().performClick()

        assertEquals(listOf("Tout", "Aucun"), calls)
    }

    @Test
    fun anOptionThatIsOffCannotBeChosen() {
        selected = "Tout"
        disabled = setOf("Tout", "Aucun")
        show()

        compose.onNodeWithText("Aucun").assertIsNotEnabled().performClick()
        compose.onNodeWithText("Tout").assertIsNotEnabled().assertIsSelected()
        compose.onNodeWithText("Valeur").assertIsEnabled()

        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun theErrorIsSaid() {
        show()

        error = "Indique le sucre total."

        compose
            .onNodeWithText("Indique le sucre total.")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun theChosenOptionOffersToClearTheChoiceWhenItCanBeCleared() {
        selected = "Tout"
        clearLabel = "Effacer le choix"
        show()

        val actions = compose.onNodeWithText("Tout").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { check(actions.single { it.label == "Effacer le choix" }.action()) }

        assertEquals(listOf("Tout"), calls)
        compose.onNodeWithText("Aucun").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
    }

    @Test
    fun aChoiceThatCannotStayEmptyOffersNoSuchThing() {
        selected = "Tout"
        show()

        compose.onNodeWithText("Tout").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.CustomActions))
    }
}
