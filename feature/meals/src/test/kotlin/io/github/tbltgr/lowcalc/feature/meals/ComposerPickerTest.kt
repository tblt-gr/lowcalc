package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Test

private const val ADD = "Aliment"
private const val TITLE = "Choisir un aliment"
private const val SEARCH_FOOD = "Chercher un aliment"
private const val NONE = "Aucun aliment"

private const val OATS_SAID =
    "Flocons d’avoine, 372 kilocalories, 7 grammes de lipides, 59 grammes de glucides, " +
        "14 grammes de protéines"
private const val MILK_SAID =
    "Lait demi-écrémé, 46 kilocalories, 2 grammes de lipides, 5 grammes de glucides, " +
        "3 grammes de protéines, pour 100\u00A0ml"
private const val EGG_SAID =
    "Œuf, 72 kilocalories, 5 grammes de lipides, 0 gramme de glucides, 6 grammes de protéines, " +
        "pour 1\u00A0pièce"
private const val SOUP_SAID =
    "Soupe, 40 kilocalories, lipides inconnus, glucides inconnus, protéines inconnues, " +
        "À compléter dans Aliments avant de l’ajouter."

/** The picker that the composer opens to add a food. */
internal class ComposerPickerTest : ComposerRouteTest() {
    private fun openPicker() {
        compose.onNodeWithText(ADD).performScrollTo().performClick()
        rest()
    }

    private fun food(said: String) = compose.onNode(hasContentDescription(said) and hasClickAction())

    private fun pick(said: String) {
        food(said).performClick()
        rest()
    }

    private fun search(text: String) {
        compose.onNode(hasSetTextAction()).performTextReplacement(text)
        compose.waitForIdle()
    }

    @Test
    fun thePickerListsTheFoodsNotArchivedWithTheirValues() {
        foods.put(food(9, "Soupe", Nutrient.ENERGY to 40.0))
        foods.put(food(10, "Ancien pain", archived = true))
        show()

        openPicker()

        compose.onNodeWithText(TITLE).assertIsDisplayed()
        compose.onNodeWithText("Valeurs pour 100\u00A0g, sauf mention").assertIsDisplayed()
        food(OATS_SAID).assertIsDisplayed()
        food(EGG_SAID).assertIsDisplayed()
        compose.onNodeWithContentDescription("Ancien pain", substring = true).assertDoesNotExist()
        food(SOUP_SAID).assertIsNotEnabled()
    }

    @Test
    fun aFoodChosenGoesLastAtItsDefaultQuantity() {
        show(id = 1)
        openPicker()

        pick(EGG_SAID)

        compose.onNodeWithText(TITLE).assertDoesNotExist()
        val quantities = compose.onAllNodes(hasText(EGG_QUANTITY))
        assertEquals(2, quantities.fetchSemanticsNodes().size)
        quantities[1].assertIsDisplayed()
        assertTotals("Énergie\u00A0: 554 kilocalories")
    }

    @Test
    fun anIncompleteFoodCannotBeChosen() {
        foods.put(food(9, "Soupe", Nutrient.ENERGY to 40.0))
        show()
        openPicker()

        pick(SOUP_SAID)

        compose.onNodeWithText(TITLE).assertIsDisplayed()
    }

    @Test
    fun theSearchFindsAFoodAndSaysWhenThereIsNone() {
        show()
        openPicker()

        search("lait")
        food(EGG_SAID).assertDoesNotExist()
        compose.onNodeWithContentDescription("Lait demi-écrémé", substring = true).assertIsDisplayed()

        search("zzz")
        compose.onNodeWithText(NONE).assertIsDisplayed()
    }

    @Test
    fun withNoFoodThePickerSaysSo() {
        foods.clear()
        show()

        openPicker()

        compose.onNodeWithText(NONE).assertIsDisplayed()
    }

    @Test
    fun foodsThatCannotBeReadAreSaid() {
        show()
        foods.readFailure = IllegalStateException("damaged database")

        openPicker()

        compose.onNodeWithText("Les aliments n’ont pas pu être lus.").assertIsDisplayed()
    }

    @Test
    fun theCrossAndBackCloseThePickerAndKeepTheMeal() {
        show()
        type(MEAL_NAME, "Goûter")
        openPicker()
        search("lait")

        compose.onNodeWithContentDescription("Fermer").performClick()
        rest()

        assertEquals("Goûter", typed(MEAL_NAME))
        openPicker()
        // The search starts over.
        food(EGG_SAID).assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        rest()

        compose.onNodeWithText(TITLE).assertDoesNotExist()
        assertEquals("Goûter", typed(MEAL_NAME))
        assertEquals(emptyList<String>(), calls)
    }

    // The second tap of a double one would reach what comes under it.
    @Test
    fun aTapThatComesAtOnceAfterThePickerClosesDoesNothing() {
        show(id = 1)
        openPicker()
        compose.mainClock.autoAdvance = false
        food(EGG_SAID).performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText(SAVE_MEAL).performClick()
        compose.mainClock.advanceTimeByFrame()

        assertEquals(emptyList<String>(), repository.writes)
        compose.mainClock.autoAdvance = true
        rest()
        compose.onNodeWithText(SAVE_MEAL).performClick()
        compose.waitForIdle()
        assertEquals(listOf("save 1"), repository.writes)
    }

    @Test
    fun thePickerAndItsSearchSurviveTheDeathOfTheProcess() {
        show()
        type(MEAL_NAME, "Goûter")
        openPicker()
        compose.onNodeWithText(SEARCH_FOOD).assertExists()
        search("lait")

        killTheProcess()
        rest()

        compose.onNodeWithText(TITLE).assertIsDisplayed()
        compose.onNodeWithText("lait").assertIsDisplayed()
        food(EGG_SAID).assertDoesNotExist()
        pick(MILK_SAID)
        assertEquals("Goûter", typed(MEAL_NAME))
        assertEquals("100", typed(MILK_QUANTITY))
    }

    // Its base changed while the process was dead: what was typed in grams is not kept as pieces.
    @Test
    fun aFoodGivenAnotherBaseStartsItsQuantityOver() {
        show()
        openPicker()
        pick(OATS_SAID)
        type(OATS_QUANTITY, "30")

        foods.put(food(1, Oats.name, base = FoodBase.PIECE))
        compose.waitForIdle()

        assertEquals("1", typed(OATS_QUANTITY))
    }
}
