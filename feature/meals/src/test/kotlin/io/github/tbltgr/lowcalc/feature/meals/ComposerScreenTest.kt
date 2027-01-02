package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the composer shows: its totals, its lines and what keeps a meal from being saved. */
internal class ComposerScreenTest : ComposerRouteTest() {
    @Test
    fun aNewMealShowsItsTitleItsNameAndTotalsOfZero() {
        show()

        compose.onNodeWithText("Nouveau repas").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithContentDescription("Fermer").assertIsDisplayed()
        field(MEAL_NAME).assertIsDisplayed()
        assertTotals(
            "Énergie\u00A0: 0 kilocalorie",
            "Protéines\u00A0: 0 gramme",
            "Glucides\u00A0: 0 gramme",
            "Lipides\u00A0: 0 gramme",
            "Sel\u00A0: 0,0 gramme",
            "Sucre libre\u00A0: 0 gramme",
            "Fibres\u00A0: 0 gramme",
        )
        compose.onNodeWithText("Archiver").assertDoesNotExist()
    }

    @Test
    fun aStoredMealShowsItsLinesTheirUnitsAndTheirSteps() {
        show(id = 1)

        compose.onNodeWithText("Modifier un repas").assertIsDisplayed()
        assertEquals("Petit-déjeuner", typed(MEAL_NAME))
        assertEquals("60", typed(OATS_QUANTITY))
        field(OATS_QUANTITY).assert(hasUnit("grammes"))
        field(MILK_QUANTITY).assert(hasUnit("millilitres"))
        field(EGG_QUANTITY).assert(hasUnit("pièces"))
        line("Flocons d’avoine").assert(describedAs("Flocons d’avoine, 223 kilocalories"))
        line("Œuf").assert(describedAs("Œuf, 144 kilocalories"))
        listOf(
            "Moins 10\u00A0g, Flocons d’avoine",
            "Plus 10\u00A0g, Flocons d’avoine",
            "Moins 10\u00A0ml, Lait demi-écrémé",
            "Plus 10\u00A0ml, Lait demi-écrémé",
            "Moins 1\u00A0pièce, Œuf",
            "Plus 1\u00A0pièce, Œuf",
        ).forEach { compose.onNodeWithContentDescription(it).assertExists() }
        assertTotals(
            "Énergie\u00A0: 482 kilocalories",
            "Protéines\u00A0: 29 grammes",
            "Glucides\u00A0: 48 grammes",
            "Lipides\u00A0: 18 grammes",
            "Sel\u00A0: 0,6 gramme",
            "Sucre libre\u00A0: 1 gramme",
            "Fibres\u00A0: 6 grammes",
        )
    }

    // The calculation is that of the support: oats at 70 g, then milk at 200 ml, that is 496,4 kcal.
    @Test
    fun aQuantityChangedByButtonOrByFieldChangesEveryTotal() {
        show(id = 1)

        tapSaid("Plus 10\u00A0g, Flocons d’avoine")

        assertEquals("70", typed(OATS_QUANTITY))
        assertTotals(
            "Énergie\u00A0: 519 kilocalories",
            "Protéines\u00A0: 30 grammes",
            "Glucides\u00A0: 54 grammes",
            "Lipides\u00A0: 19 grammes",
            "Sel\u00A0: 0,6 gramme",
            "Sucre libre\u00A0: 1 gramme",
            "Fibres\u00A0: 7 grammes",
        )
        type(MILK_QUANTITY, "200")
        assertTotals("Énergie\u00A0: 496 kilocalories", "Protéines\u00A0: 28 grammes", "Glucides\u00A0: 51 grammes")
        line("Lait demi-écrémé").assert(describedAs("Lait demi-écrémé, 92 kilocalories"))
    }

    @Test
    fun anEmptyQuantityLeavesItsLineAndEveryTotalUnknownAndKeepsFromSaving() {
        show(id = 1)

        type(MILK_QUANTITY, "")

        line("Lait demi-écrémé").assert(describedAs("Lait demi-écrémé, énergie inconnue"))
        line("Flocons d’avoine").assert(describedAs("Flocons d’avoine, 223 kilocalories"))
        // On the line and on the total.
        compose.onAllNodesWithText("–\u00A0kcal", useUnmergedTree = true).assertCountEquals(2)
        assertTotals(
            "Énergie\u00A0: inconnu",
            "Protéines\u00A0: inconnu",
            "Glucides\u00A0: inconnu",
            "Lipides\u00A0: inconnu",
            "Sel\u00A0: inconnu",
            "Sucre libre\u00A0: inconnu",
            "Fibres\u00A0: inconnu",
        )
        compose.onNodeWithContentDescription("Plus 10\u00A0ml, Lait demi-écrémé").assertIsNotEnabled()

        compose.onNodeWithText(SAVE_MEAL).performClick()

        compose
            .onNodeWithContentDescription("$MILK_QUANTITY\u00A0: Entre une quantité supérieure à 0.")
            .assertExists()
        field(MILK_QUANTITY).assertIsFocused()
        assertEquals(emptyList<String>(), repository.writes)
        assertEquals(emptyList<String>(), calls)
    }

    // With no quantity there is nothing to know, which is not a value that the food lacks.
    @Test
    fun anUnfoldedLineWithAnInvalidQuantityShowsDashes() {
        show(id = 1)
        type(OATS_QUANTITY, "0")

        compose.onNodeWithText("Flocons d’avoine", useUnmergedTree = true).performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithContentDescription("Retirer, Flocons d’avoine").assertExists()
        // On the line, in its values and on the total.
        compose.onAllNodesWithText("–\u00A0kcal", useUnmergedTree = true).assertCountEquals(3)
        // The six other values, unfolded and in total.
        compose.onAllNodesWithText("–\u00A0g", useUnmergedTree = true).assertCountEquals(12)
        compose.onAllNodesWithText("inconnu", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun aQuantityAboveTheMaximumSaysSo() {
        show(id = 1)
        type(OATS_QUANTITY, "100001")

        compose.onNodeWithText(SAVE_MEAL).performClick()

        compose.onNodeWithText("Au plus 100\u202F000.").assertExists()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun aMealWithoutNameOrIngredientSaysWhatIsMissing() {
        show()

        compose.onNodeWithText(SAVE_MEAL).performClick()

        compose.onNodeWithText("Donne un nom au repas.").assertIsDisplayed()
        compose.onNodeWithText("Ajoute au moins un aliment.").assertExists()
        field(MEAL_NAME).assertIsFocused()

        type(MEAL_NAME, "Goûter")
        compose.onNodeWithText(SAVE_MEAL).performClick()

        compose.onNodeWithText("Ajoute au moins un aliment.").assertIsFocused().assertIsDisplayed()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun aNameOfMoreThan200CharactersSaysSo() {
        show(id = 1)
        type(MEAL_NAME, "a".repeat(201))

        compose.onNodeWithText(SAVE_MEAL).performClick()

        compose.onNodeWithText("Au plus 200 caractères.").assertExists()
    }

    @Test
    fun savingClosesTheComposer() {
        show(id = 1)

        compose.onNodeWithText(SAVE_MEAL).performClick()
        compose.waitForIdle()

        assertEquals(listOf("save 1"), repository.writes)
        assertEquals(listOf("close"), calls)
    }

    @Test
    fun aFailedSaveIsSaidAndTheComposerStays() {
        show(id = 1)
        repository.writeFailure = IllegalStateException("disk is full")

        compose.onNodeWithText(SAVE_MEAL).performClick()

        compose.onNodeWithText("Le repas n’a pas pu être enregistré.").assertIsDisplayed()
        compose.onNodeWithText(SAVE_MEAL).assertIsEnabled()
        assertEquals(emptyList<String>(), calls)
    }

    private fun describedAs(sentence: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(sentence))

    private fun hasUnit(spoken: String) =
        SemanticsMatcher("has the unit $spoken") { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text == spoken }
        }
}
