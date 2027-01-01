package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormLargeTextTest {
    @get:Rule
    val compose = createComposeRule()

    private val name = "Compote de pommes et de poires sans sucres ajoutés de la maison"

    @Test
    fun noTextIsCutAtTwiceTheTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        // Everything is laid out: what is scrolled away is measured too.
        RuntimeEnvironment.setQualifiers("+h4000dp")
        val repository = FakeFormRepository(stored(name = name, barcode = "3000000000017"))
        repository.used += 1
        val viewModel = FoodFormViewModel(repository, FakeCatalog(), SavedStateHandle(mapOf("id" to 1L)))
        compose.setContent(foodForm({ viewModel }, FormCalls()))
        compose.type(ENERGY, "")
        compose.type(PROTEIN, "101")
        compose.type(CARBS, "x")
        compose.onNodeWithText("Valeur").performClick()
        compose.type("Dont sucre libre, Valeur", "5")
        compose.type(SUGAR, "1")
        compose.onNodeWithText(SAVE).performClick()

        val texts =
            compose
                .onAllNodes(
                    SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes()

        assertTrue("${texts.size} texts", texts.size > 30)
        texts.forEach { it.assertWhole() }
        // The longest name wraps rather than be cut.
        assertTrue(layoutOfName().lineCount > 1)
    }

    @Test
    fun theFocusedFieldAndTheButtonAreBothOnScreenAtTwiceTheTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        val viewModel = FoodFormViewModel(FakeFormRepository(), FakeCatalog(), SavedStateHandle())
        compose.setContent(foodForm({ viewModel }, FormCalls()))
        compose.field(SUGAR).performScrollTo().performClick()

        compose.field(SUGAR).assertIsDisplayed()
        compose.onNodeWithText(SAVE).assertIsDisplayed()
    }

    private fun layoutOfName() =
        compose
            .field(name)
            .fetchSemanticsNode()
            .layouts()
            .first()

    private fun SemanticsNode.layouts(): List<TextLayoutResult> {
        val layouts = mutableListOf<TextLayoutResult>()
        check(config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        return layouts
    }

    // The height is the sign of a cut: a text that lacks room wraps, and overflows what it was given.
    private fun SemanticsNode.assertWhole() {
        val text = config.getOrNull(SemanticsProperties.Text)?.joinToString()
        layouts().forEach { layout ->
            assertEquals("$text is cut at the bottom", false, layout.didOverflowHeight)
            (0 until layout.lineCount).forEach {
                assertEquals("$text is shortened", false, layout.isLineEllipsized(it))
            }
        }
    }
}
