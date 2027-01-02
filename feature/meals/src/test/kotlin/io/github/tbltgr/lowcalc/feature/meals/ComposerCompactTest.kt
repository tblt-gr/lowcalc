package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import io.github.tbltgr.lowcalc.core.designsystem.component.FIGURE_INPUT_TAG
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

// The density of the tests, xhdpi.
private const val PIXELS_PER_DP = 2f

// 280 dp at the density of the tests.
private const val KEYBOARD = 560

private val GRAMS = listOf("Moins 10\u00A0g", "Moins 1\u00A0g", "Plus 1\u00A0g", "Plus 10\u00A0g")

/** An ingredient takes two lines, and the buttons that add one stay in sight. */
internal class ComposerCompactTest : ComposerRouteTest() {
    private fun bounds(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    private fun button(said: String) = compose.onNodeWithContentDescription(said)

    private fun controls(
        steps: List<String>,
        food: String,
        quantity: String,
    ): List<SemanticsNodeInteraction> {
        val buttons = steps.map { button("$it, $food") }
        return buttons.take(buttons.size / 2) + field(quantity) + buttons.drop(buttons.size / 2)
    }

    private fun assertOnOneLine(controls: List<SemanticsNodeInteraction>) {
        controls.first().performScrollTo()
        val places = controls.map { bounds(it) }
        places.forEach {
            assertEquals("one line: $places", places.first().center.y, it.center.y, 1f)
            assertTrue("44 dp at least: $it", it.width >= 44 * PIXELS_PER_DP && it.height >= 44 * PIXELS_PER_DP)
        }
        places.zipWithNext().forEach { (left, right) -> assertTrue("$places", left.right <= right.left) }
    }

    @Test
    fun aClosedIngredientTakesItsNameAndOneLineOfControls() {
        show(id = 1)

        assertOnOneLine(controls(GRAMS, "Flocons d’avoine", OATS_QUANTITY))
        assertOnOneLine(controls(GRAMS.map { it.replace("\u00A0g", "\u00A0ml") }, "Lait demi-écrémé", MILK_QUANTITY))
        assertOnOneLine(controls(listOf("Moins 1\u00A0pièce", "Plus 1\u00A0pièce"), "Œuf", EGG_QUANTITY))
        compose.onNodeWithText("Quantité", useUnmergedTree = true).assertDoesNotExist()

        val name = compose.onNodeWithText("Flocons d’avoine", useUnmergedTree = true).performScrollTo()
        val energy = compose.onNodeWithText("223\u00A0kcal", useUnmergedTree = true)
        assertTrue(bounds(energy).left >= bounds(name).right)
        assertTrue(bounds(energy).top < bounds(name).bottom)
    }

    @Test
    fun theButtonsAreWrittenWithTheSignAndTheFigureOnly() {
        show(id = 1)

        GRAMS.zip(listOf("−10", "−1", "+1", "+10")).forEach { (said, written) ->
            button("$said, Flocons d’avoine").assert(hasText(written))
        }
    }

    private fun tap(said: String): String {
        type(OATS_QUANTITY, "70.1")
        tapSaid("$said, Flocons d’avoine")
        return typed(OATS_QUANTITY)
    }

    @Test
    fun eachStepMovesTheQuantityByItsAmount() {
        show(id = 1)

        assertEquals(listOf("60,1", "69,1", "71,1", "80,1"), GRAMS.map { tap(it) })
    }

    @Test
    fun aBoundStopsOnlyTheStepsThatWouldPassIt() {
        show(id = 1)

        type(OATS_QUANTITY, "5")

        button("Moins 10\u00A0g, Flocons d’avoine").assertIsNotEnabled()
        GRAMS.drop(1).forEach { button("$it, Flocons d’avoine").assertIsEnabled() }

        type(OATS_QUANTITY, "99995")

        button("Plus 10\u00A0g, Flocons d’avoine").assertIsNotEnabled()
        GRAMS.dropLast(1).forEach { button("$it, Flocons d’avoine").assertIsEnabled() }
    }

    private fun addButtonsInSight() =
        listOf("Aliment", "Scanner", SAVE_MEAL).forEach { compose.onNodeWithText(it).assertIsDisplayed() }

    @Test
    fun theButtonsThatAddStayInSightWhateverTheLengthOfTheList() {
        show(id = 1)
        repeat(7) { onViewModel { scanned(Oats.id) } }
        compose.onNodeWithText("Modifier un repas").assertIsDisplayed()
        field(MEAL_NAME).performScrollTo()
        compose.waitForIdle()

        addButtonsInSight()
        compose.onNodeWithText("Archiver").performScrollTo()
        compose.waitForIdle()
        addButtonsInSight()
    }

    @Test
    fun theTwoWaysToAddAFoodStaySideBySideAtTwiceTheTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        show(id = 1)

        val add = bounds(compose.onNodeWithText("Aliment"))
        val scan = bounds(compose.onNodeWithText("Scanner"))

        assertEquals(add.center.y, scan.center.y, 1f)
        assertTrue(add.right <= scan.left)
    }

    private fun readWholeAboveTheKeyboard(
        fontScale: Float,
        keyboard: Int = KEYBOARD,
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        RuntimeEnvironment.setQualifiers("+h640dp")
        show(id = 1)
        field(MILK_QUANTITY).performScrollTo().performClick()
        compose.raiseKeyboard(view, keyboard)

        type(MILK_QUANTITY, "1250,5")
        compose.assertInSight(field(MILK_QUANTITY), MILK_QUANTITY, keyboard)
        assertWhole("1250,5")

        type(MILK_QUANTITY, "0")
        compose.onNodeWithText(SAVE_MEAL).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        val error = compose.onNodeWithText("Entre une quantité supérieure à 0.", useUnmergedTree = true)
        compose.assertInSight(field(MILK_QUANTITY), MILK_QUANTITY, keyboard)
        compose.assertInSight(error, "the error", keyboard)
        val step = button("Plus 10\u00A0ml, Lait demi-écrémé")
        assertTrue("${bounds(error)} under ${bounds(step)}", bounds(error).top >= bounds(step).bottom)
    }

    // The room of the field holds the text on one line, which a single line field would scroll otherwise.
    private fun assertWhole(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = field(MILK_QUANTITY).fetchSemanticsNode()
        compose.runOnUiThread { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
        val layout = layouts.single()
        // Where the text is drawn, which the unit and the sides of the box are not part of.
        val room =
            compose.onNode(
                hasTestTag(FIGURE_INPUT_TAG) and
                    hasAnyAncestor(hasSetTextAction() and hasAnyDescendant(hasText(MILK_QUANTITY))),
                useUnmergedTree = true,
            )
        assertEquals(text, layout.layoutInput.text.text)
        val width = room.fetchSemanticsNode().size.width
        // How far the text goes: the layout itself is as wide as its room at least.
        val needed = layout.getLineRight(0)
        assertTrue("$text needs $needed of $width", needed < width)
    }

    @Test
    fun theTypedQuantityAndItsErrorShowAboveTheKeyboard() = readWholeAboveTheKeyboard(1f)

    @Test
    fun noLessAtTwiceTheTextSize() = readWholeAboveTheKeyboard(2f)

    // 180 dp: a keyboard low enough to leave the buttons in place, under the field.
    @Test
    fun noLessAtTwiceTheTextSizeWithTheButtonsKeptInPlace() {
        readWholeAboveTheKeyboard(2f, keyboard = 360)

        compose.assertInPlace(SAVE_MEAL)
    }

    @Test
    fun whenTheLineDoesNotFitTheQuantityTakesALineAndTheStepsGoUnderIt() {
        RuntimeEnvironment.setFontScale(2f)
        show(id = 1)

        button("Plus 10\u00A0g, Flocons d’avoine").performScrollTo()

        val quantity = bounds(field(OATS_QUANTITY))
        val steps = GRAMS.map { bounds(button("$it, Flocons d’avoine")) }
        steps.forEach {
            assertTrue("$it under $quantity", it.top >= quantity.bottom)
            assertEquals(steps.first().center.y, it.center.y, 1f)
        }
    }
}
