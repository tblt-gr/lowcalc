package io.github.tbltgr.lowcalc.feature.foods

import android.graphics.Insets
import android.view.View
import android.view.WindowInsets
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// 300 dp at the density of the tests.
private const val KEYBOARD_PIXELS = 600

/** The key that goes on, and the screen told that a keyboard takes the bottom of the window. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormKeyboardTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var view: View

    private fun show() {
        val viewModel = FoodFormViewModel(FakeFormRepository(), SavedStateHandle())
        val form = foodForm({ viewModel }, FormCalls())
        compose.setContent {
            view = LocalView.current
            form()
        }
    }

    private fun raiseTheKeyboard() {
        compose.runOnUiThread {
            val insets =
                WindowInsets
                    .Builder()
                    .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, KEYBOARD_PIXELS))
                    .setVisible(WindowInsets.Type.ime(), true)
                    .build()
            view.dispatchApplyWindowInsets(insets)
        }
        compose.waitForIdle()
    }

    private fun bounds(node: SemanticsNodeInteraction) = node.fetchSemanticsNode().boundsInRoot

    private fun assertAboveTheButtonAndTheKeyboard(label: String) {
        val top = bounds(compose.onRoot()).bottom - KEYBOARD_PIXELS
        val button = bounds(compose.onNodeWithText(SAVE))
        assertTrue("the button ends at ${button.bottom}, the keyboard starts at $top", button.bottom <= top)
        val field = compose.field(label).fetchSemanticsNode()
        // Its whole height, not the part left in sight.
        assertTrue("$label is cut", bounds(compose.field(label)).height == field.size.height.toFloat())
        assertTrue("$label is under the button", bounds(compose.field(label)).bottom <= button.top)
    }

    @Test
    fun theFocusedFieldAndTheButtonStayAboveTheKeyboard() {
        show()
        compose.field(SUGAR).performScrollTo().performClick()

        raiseTheKeyboard()

        compose.field(SUGAR).assertIsFocused()
        assertAboveTheButtonAndTheKeyboard(SUGAR)
    }

    @Test
    fun theErrorOfTheFocusedFieldStaysInSightToo() {
        RuntimeEnvironment.setFontScale(2f)
        show()
        compose.type(NAME, "Riz")
        compose.type(ENERGY, "901")
        compose.field(ENERGY).performClick()
        raiseTheKeyboard()

        compose.onNodeWithText(SAVE).performClick()

        compose.field(ENERGY).assertIsFocused()
        assertAboveTheButtonAndTheKeyboard(ENERGY)
        val error = compose.onNodeWithText("Au plus 900\u00A0kcal pour 100\u00A0g.").fetchSemanticsNode()
        assertTrue("the error is cut", error.boundsInRoot.height == error.size.height.toFloat())
        assertTrue(error.boundsInRoot.bottom <= bounds(compose.onNodeWithText(SAVE)).top)
    }

    @Test
    fun theKeyOfTheKeyboardGoesFromFieldToField() {
        show()
        compose.field(NAME).performClick()
        val order = listOf(NAME, ENERGY, PROTEIN, CARBS, FAT, "Fibres", "Sel", SUGAR)

        order.zipWithNext().forEach { (from, to) ->
            compose.field(from).performImeAction()
            compose.field(to).assertIsFocused().assertIsDisplayed()
        }
    }

    @Test
    fun theKeyOfTheKeyboardReachesTheValueOfTheFreeSugar() {
        show()
        compose.onNodeWithText("Valeur").performScrollTo().performClick()
        compose.field(SUGAR).performScrollTo().performClick()

        compose.field(SUGAR).performImeAction()

        compose.field("Dont sucre libre, Valeur").assertIsFocused()
    }
}
