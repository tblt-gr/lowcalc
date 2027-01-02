package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FigureFieldTest {
    @get:Rule
    val compose = createComposeRule()

    private var protein by mutableStateOf("")
    private var carbs by mutableStateOf("")
    private var name by mutableStateOf("")
    private var error by mutableStateOf<String?>(null)

    private fun field(label: String) = compose.onNode(hasSetTextAction() and hasText(label))

    private fun content() = compose.setContent { Fields() }

    @Composable
    private fun Fields() {
        LowCalcTheme(darkTheme = false) {
            Column {
                EntryField(name, { name = it }, "Nom")
                FigureField(protein, { protein = it }, "Protéines", FieldUnit("g", "grammes"), "inconnu", error = error)
                FigureField(
                    value = carbs,
                    onValueChange = { carbs = it },
                    label = "Glucides",
                    unit = FieldUnit("g", "grammes"),
                    placeholder = "inconnu",
                    imeAction = ImeAction.Done,
                )
            }
        }
    }

    private fun texts(label: String) =
        field(label)
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .map { it.text }

    @Test
    fun anEmptyFigureIsReadWithItsNameItsUnitAndAsUnknown() {
        content()

        assertEquals(listOf("Protéines", "grammes", "inconnu"), texts("Protéines"))
    }

    @Test
    fun whatIsTypedIsReportedAsTyped() {
        content()

        field("Protéines").performTextInput("1,")
        field("Protéines").performTextInput("50")

        assertEquals("1,50", protein)
        assertEquals(listOf("Protéines", "grammes"), texts("Protéines"))
    }

    @Test
    fun aValueSetByTheCallerShows() {
        content()

        protein = "12,5"

        field("Protéines").assert(
            SemanticsMatcher("shows 12,5") { it.config[SemanticsProperties.EditableText].text == "12,5" },
        )
    }

    @Test
    fun theErrorIsSaidUnderTheFieldAndReadWithIt() {
        content()
        compose.onNodeWithText("Ce champ est obligatoire.").assertDoesNotExist()

        error = "Ce champ est obligatoire."

        field("Protéines").assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Ce champ est obligatoire."))
        compose
            .onNodeWithText("Ce champ est obligatoire.")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun aFieldIsTallEnoughToTapAndItsLabelIsPartOfIt() {
        content()

        field("Protéines").assertHeightIsAtLeast(48.dp).performClick()

        field("Protéines").assertIsFocused()
    }

    @Test
    fun theKeyOfTheKeyboardGoesOnToTheNextField() {
        content()
        field("Nom").performClick()

        field("Nom").performImeAction()
        field("Protéines").assertIsFocused()
        field("Protéines").performImeAction()

        field("Glucides").assertIsFocused()
    }

    @Test
    fun aLineBreakInAnEntryIsASpace() {
        content()

        field("Nom").performTextInput("Riz\ncomplet")

        assertEquals("Riz complet", name)
    }

    // Cut, it would be another number.
    @Test
    fun aPasteTooLongForAFigureChangesNothing() {
        content()
        field("Protéines").performTextInput("125")
        field("Protéines").performSemanticsAction(SemanticsActions.SetSelection) { check(it(1, 1, false)) }

        field("Protéines").performTextInput("9".repeat(1_000))

        assertEquals("125", protein)
        assertEquals(
            TextRange(1),
            field("Protéines").fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange],
        )
        field("Protéines").performTextInput("0")
        assertEquals("1025", protein)
    }

    @Test
    fun theTextAndTheCursorSurviveARecreation() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { Fields() }
        field("Protéines").performTextInput("1234")
        field("Protéines").performSemanticsAction(SemanticsActions.SetSelection) { check(it(2, 2, false)) }

        restoration.emulateSavedInstanceStateRestore()

        assertEquals(
            TextRange(2),
            field("Protéines").fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange],
        )
        field("Protéines").performTextInput("0")
        assertEquals("12034", protein)
    }

    @Test
    fun aFieldWithoutVisibleLabelIsStillReadWithItsName() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                FigureField(
                    value = "60",
                    onValueChange = {},
                    label = "Quantité",
                    unit = FieldUnit("g", "grammes"),
                    placeholder = "–",
                    spokenLabel = "Quantité, Riz",
                    showLabel = false,
                    error = error,
                    frame = { input ->
                        Column {
                            input()
                            Text("sous le champ")
                        }
                    },
                )
            }
        }
        compose.onNodeWithText("Quantité", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(listOf("Quantité, Riz", "grammes"), texts("Quantité, Riz"))
        field("Quantité, Riz").assertHeightIsAtLeast(48.dp)

        error = "Trop."

        // Under the whole of the frame, not under the field alone.
        val framed = compose.onNodeWithText("sous le champ").fetchSemanticsNode().boundsInRoot
        val said = compose.onNodeWithText("Trop.").fetchSemanticsNode().boundsInRoot
        assertTrue("$said under $framed", said.top >= framed.bottom)
    }
}
