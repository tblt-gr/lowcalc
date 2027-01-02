package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

private const val LANDSCAPE = "w800dp-h360dp-land-xhdpi"

// 300 dp, 280 dp and 200 dp at the density of the tests.
private const val TALL_KEYBOARD = 600
private const val KEYBOARD = 560
private const val LANDSCAPE_KEYBOARD = 400

/** A quantity stays in sight as it is typed, whatever changes height around it; nothing is cut at 200 %. */
internal class ComposerLayoutTest : ComposerRouteTest() {
    private fun typeAboveTheKeyboard(
        fontScale: Float,
        qualifiers: String,
        keyboard: Int,
        inPlace: Boolean = false,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        RuntimeEnvironment.setQualifiers(qualifiers)
        show(id = 1)
        field(EGG_QUANTITY).performScrollTo().performClick()
        compose.raiseKeyboard(view, keyboard)
        // With the buttons in place, less room is left to the field.
        if (inPlace) compose.assertInPlace(SAVE_MEAL)
        compose.assertInSight(field(EGG_QUANTITY), EGG_QUANTITY, keyboard)

        // The energy of the line and of the totals, then their dashes, then an error under the field above.
        listOf("100000", "", "3").forEach { typed ->
            field(EGG_QUANTITY).performTextClearance()
            field(EGG_QUANTITY).performTextInput(typed)
            compose.waitForIdle()
            compose.assertInSight(field(EGG_QUANTITY), "$EGG_QUANTITY after $typed", keyboard)
        }
    }

    @Test
    fun theTypedQuantityStaysAboveTheKeyboard() = typeAboveTheKeyboard(1f, "+h640dp", KEYBOARD)

    @Test
    fun noLessAtTwiceTheTextSize() = typeAboveTheKeyboard(2f, "+h800dp", TALL_KEYBOARD, inPlace = true)

    // Completed, renamed at length, unfolded: what is above the field grows while it has the focus.
    @Test
    fun whatGrowsAboveDoesNotPushTheTypedQuantityOutOfSight() {
        RuntimeEnvironment.setQualifiers("+h640dp")
        show(id = 1)
        field(EGG_QUANTITY).performScrollTo().performClick()
        compose.raiseKeyboard(view, KEYBOARD)

        foods.put(Oats.copy(name = "Flocons d’avoine complets, grillés au miel et aux noisettes du jardin"))
        compose.waitForIdle()
        compose.assertInSight(field(EGG_QUANTITY), "$EGG_QUANTITY after a long name", KEYBOARD)

        onViewModel {
            toggle(
                state.value.lines
                    .first()
                    .key,
            )
        }
        compose.assertInSight(field(EGG_QUANTITY), "$EGG_QUANTITY after a line unfolds", KEYBOARD)
        field(EGG_QUANTITY).assertIsFocused()
    }

    private fun everyFieldInSightInLandscape(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        RuntimeEnvironment.setQualifiers(LANDSCAPE)
        show(id = 1)
        compose.raiseKeyboard(view, LANDSCAPE_KEYBOARD)

        listOf(MEAL_NAME, OATS_QUANTITY, MILK_QUANTITY, EGG_QUANTITY).forEach { label ->
            field(label).performSemanticsAction(SemanticsActions.RequestFocus)
            compose.waitForIdle()

            compose.assertInSight(field(label), label, LANDSCAPE_KEYBOARD)
        }
    }

    @Test
    fun inLandscapeEveryFieldShowsAboveTheKeyboard() = everyFieldInSightInLandscape(1f)

    @Test
    fun noLessWithALargerText() = everyFieldInSightInLandscape(1.3f)

    @Test
    fun noTextIsCutAtTwiceTheTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        // Everything is laid out: what is scrolled away is measured too.
        RuntimeEnvironment.setQualifiers("+h6000dp")
        val long = "Compote de pommes et de poires sans sucres ajoutés de la maison"
        foods.put(food(3, long, *macros(100_000.0, 100_000.0, 100_000.0, 100_000.0), Nutrient.SALT to 100_000.0))
        show(id = 1)
        onViewModel {
            toggle(state.value.lines[0].key)
            toggle(state.value.lines[2].key)
        }
        type(OATS_QUANTITY, "100001")
        type(MILK_QUANTITY, "100000")
        compose.raiseKeyboard(view, 0)
        onViewModel { save() }
        assertNothingIsCut(atLeast = 40)
        // The quantity mended, every total is a figure again, and a large one.
        type(OATS_QUANTITY, "100000")
        compose.waitForIdle()

        assertNothingIsCut(atLeast = 40)
    }

    private fun assertNothingIsCut(atLeast: Int) {
        val texts =
            compose
                .onAllNodes(
                    SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes()
        assertTrue("${texts.size} texts", texts.size >= atLeast)
        texts.forEach { it.assertWhole() }
    }

    // The height is the sign of a cut: a text that lacks room wraps, and overflows what it was given.
    private fun SemanticsNode.assertWhole() {
        val text = config.getOrNull(SemanticsProperties.Text)?.joinToString()
        val layouts = mutableListOf<TextLayoutResult>()
        check(config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        layouts.forEach { layout ->
            assertEquals("$text is cut at the bottom", false, layout.didOverflowHeight)
            (0 until layout.lineCount).forEach {
                assertEquals("$text is shortened", false, layout.isLineEllipsized(it))
            }
        }
    }
}
