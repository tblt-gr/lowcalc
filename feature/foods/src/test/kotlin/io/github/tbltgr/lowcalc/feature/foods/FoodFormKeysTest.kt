package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** With a keyboard of its own, Tab and Enter move through the form rather than write in it. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormKeysTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var input: InputModeManager

    private fun show() {
        val viewModel = FoodFormViewModel(FakeFormRepository(), SavedStateHandle())
        val form = foodForm({ viewModel }, FormCalls())
        compose.setContent {
            input = LocalInputModeManager.current
            form()
        }
        // As after a first key: buttons and choices take the focus too.
        compose.runOnUiThread { check(input.requestInputMode(InputMode.Keyboard)) }
        compose.field(NAME).performClick()
        compose.field(NAME).performTextInput("Riz")
    }

    private fun assertNameIs(text: String) = assertEquals(text, compose.field(NAME).editableText())

    @Test
    fun tabInTheNameGoesToWhatComesNext() {
        show()

        compose.field(NAME).performKeyInput { pressKey(Key.Tab) }

        assertNameIs("Riz")
        compose.onNodeWithText("100\u00A0g").assertIsFocused()
    }

    @Test
    fun shiftAndTabInTheNameGoBack() {
        show()

        compose.field(NAME).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }

        assertNameIs("Riz")
        compose.onNodeWithContentDescription("Fermer").assertIsFocused()
    }

    @Test
    fun enterInTheNameGoesOnAsTheKeyNextDoes() {
        show()

        compose.field(NAME).performKeyInput { pressKey(Key.Enter) }

        assertNameIs("Riz")
        compose.field(ENERGY).assertIsFocused()
    }

    @Test
    fun theKeyOfTheNumericPadDoesTheSame() {
        show()

        compose.field(NAME).performKeyInput { pressKey(Key.NumPadEnter) }

        assertNameIs("Riz")
        compose.field(ENERGY).assertIsFocused()
    }

    @Test
    fun tabFromTheTotalSugarStopsAtTheChoiceBeforeTheValue() {
        show()
        compose.onNodeWithText("Valeur").performScrollTo().performClick()
        compose.field(SUGAR).performScrollTo().performClick()

        compose.field(SUGAR).performKeyInput { pressKey(Key.Tab) }

        compose.onNodeWithText("Aucun").assertIsFocused()
    }

    @Test
    fun aHugePasteIsCutFarAboveTheLimitWhichIsStillSaid() {
        show()

        compose.field(NAME).performTextInput("a".repeat(100_000))
        compose.field(ENERGY).performTextInput("9".repeat(100_000))
        compose.onNodeWithText(SAVE).performClick()

        assertEquals(1_000, compose.field(NAME).editableText().length)
        assertEquals(1_000, compose.field(ENERGY).editableText().length)
        compose.field(NAME).assertHasError("Au plus 200 caractères.")
    }
}
