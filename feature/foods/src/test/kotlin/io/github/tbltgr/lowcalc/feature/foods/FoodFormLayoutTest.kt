package io.github.tbltgr.lowcalc.feature.foods

import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LANDSCAPE = "w800dp-h360dp-land-xhdpi"

// 300 dp, 280 dp and 200 dp at the density of the tests.
private const val TALL_KEYBOARD = 600
private const val KEYBOARD = 560
private const val LANDSCAPE_KEYBOARD = 400

/** What is typed in stays in sight, whatever appears above it and however short the window is. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var view: View

    private fun show(
        fontScale: Float = 1f,
        qualifiers: String? = null,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        qualifiers?.let(RuntimeEnvironment::setQualifiers)
        val viewModel = FoodFormViewModel(FakeFormRepository(), FakeCatalog(), SavedStateHandle())
        val form = foodForm({ viewModel }, FormCalls())
        compose.setContent {
            view = LocalView.current
            form()
        }
    }

    private fun typeBeforeTheWarning() {
        compose.type(NAME, "Fromage")
        compose.type(ENERGY, "400")
        compose.type(PROTEIN, "25")
        compose.type(CARBS, "1")
        compose.field(FAT).performScrollTo().performClick()
    }

    private fun typeUnderTheWarning(
        fontScale: Float,
        qualifiers: String?,
        keyboard: Int,
    ) {
        show(fontScale, qualifiers)
        typeBeforeTheWarning()
        compose.raiseKeyboard(view, keyboard)

        // The warning appears above the field with the first digit, and goes with the second.
        compose.field(FAT).performTextInput("3")
        compose.waitForIdle()
        compose.onNodeWithText("correspond pas", substring = true).assertExists()
        compose.assertInSight(compose.field(FAT), FAT, keyboard)

        compose.field(FAT).performTextInput("3")
        compose.waitForIdle()
        compose.onNodeWithText("correspond pas", substring = true).assertDoesNotExist()
        compose.assertInSight(compose.field(FAT), FAT, keyboard)
    }

    @Test
    fun theWarningDoesNotPushTheTypedFieldOutOfSight() = typeUnderTheWarning(1f, "+h640dp", KEYBOARD)

    @Test
    fun noMoreAtTwiceTheTextSize() = typeUnderTheWarning(2f, null, TALL_KEYBOARD)

    private fun everyFieldInSightInLandscape(fontScale: Float) {
        show(fontScale, LANDSCAPE)
        val labels = listOf(NAME, ENERGY, PROTEIN, CARBS, FAT, "Fibres", "Sel", SUGAR)
        labels.drop(1).forEach { compose.type(it, "100001") }
        compose.field(ENERGY).performScrollTo().performClick()
        compose.raiseKeyboard(view, LANDSCAPE_KEYBOARD)
        compose.field(ENERGY).assertIsFocused()

        compose.onNodeWithText(SAVE).performScrollTo().performClick()
        compose.waitForIdle()

        labels.forEach { label ->
            compose.field(label).performSemanticsAction(SemanticsActions.RequestFocus)
            compose.waitForIdle()

            compose.field(label).assertIsFocused()
            // The whole field, its error under it included.
            compose.assertInSight(compose.field(label), label, LANDSCAPE_KEYBOARD)
        }
    }

    @Test
    fun inLandscapeEveryFieldAndItsErrorShowAboveTheKeyboard() = everyFieldInSightInLandscape(1f)

    @Test
    fun noLessWithALargerText() = everyFieldInSightInLandscape(1.3f)

    @Test
    fun aSecondSaveBringsTheFirstErrorBackIntoViewThoughItHasTheFocus() {
        show(qualifiers = "+h640dp")
        compose.onNodeWithText(SAVE).performClick()
        compose.onNodeWithText("Fruits", substring = true).performScrollTo()

        compose.onNodeWithText(SAVE).performClick()
        compose.waitForIdle()

        compose.field(NAME).assertIsFocused()
        compose.assertInSight(compose.field(NAME), NAME)
    }
}
