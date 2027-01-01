package io.github.tbltgr.lowcalc.feature.meals

import android.database.SQLException
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import org.junit.Test

/** What each state of the list shows. */
internal class MealsScreenTest : MealsRouteTest() {
    @Test
    fun theHeaderAndTheSearchFieldAreThere() {
        show()

        compose.onNodeWithText("Repas").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        compose.onNodeWithText(SEARCH).assertIsDisplayed()
    }

    @Test
    fun nothingIsSaidWhileTheMealsLoad() {
        compose.setContent {
            LowCalcTheme(darkTheme = false) { MealsScreen(MealsUiState(), {}, { _, _ -> }, {}, {}, {}, {}, {}) }
        }

        compose.onNodeWithText(EMPTY).assertDoesNotExist()
        compose.onNodeWithText("Aucun résultat", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Les repas n’ont pas pu être lus.").assertDoesNotExist()
    }

    @Test
    fun withNoMealTheScreenSaysWhatToDo() {
        show(FakeSavedMealRepository())

        compose.onNodeWithText(EMPTY, substring = true).assertIsDisplayed()
        compose
            .onNodeWithText("Compose ton premier repas avec le bouton plus.", substring = true)
            .assertIsDisplayed()
    }

    @Test
    fun aSearchWithoutResultNamesWhatWasSearched() {
        show()

        compose.onNodeWithText(SEARCH).performTextInput("pizza")

        compose.onNodeWithText("Aucun résultat pour «\u00A0pizza\u00A0»").assertIsDisplayed()
        compose.onNodeWithText(EMPTY).assertDoesNotExist()
        compose.onNodeWithContentDescription("Effacer la recherche").performClick()
        row("Porridge").assertIsDisplayed()
    }

    @Test
    fun aFailedReadIsSaid() {
        repository.readFailure = SQLException("damaged database")
        show()

        compose.onNodeWithText("Les repas n’ont pas pu être lus.").assertIsDisplayed()
        compose.onNodeWithText(EMPTY).assertDoesNotExist()
    }

    @Test
    fun aRowShowsItsTotals() {
        show(FakeSavedMealRepository(meal(1, "Porridge", ingredient(energy = 1362.4, carbs = null))))

        row("Porridge").assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ContentDescription,
                listOf(
                    "Porridge, 1\u202F362 kilocalories, 10 grammes de protéines, glucides inconnus, " +
                        "5 grammes de lipides",
                ),
            ),
        )
        compose.onNodeWithText("Porridge", useUnmergedTree = true).assertIsDisplayed()
        listOf("1\u202F362\u00A0kcal", "10\u00A0g", "–\u00A0g", "5\u00A0g").forEach {
            compose.onNodeWithText(it, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    // Per 100 g or 100 ml, and per piece: 250, then 500, then 3 times 100 kcal, 10, 20 and 5 g.
    @Test
    fun aRowCountsTheQuantityOfEachIngredient() {
        show(
            FakeSavedMealRepository(
                meal(1, "Flocons", ingredient(quantity = 250.0)),
                meal(2, "Lait", ingredient(quantity = 500.0, base = FoodBase.ML100)),
                meal(3, "Œufs", ingredient(quantity = 3.0, base = FoodBase.PIECE)),
            ),
        )

        listOf(
            "Flocons, 250 kilocalories, 25 grammes de protéines, 50 grammes de glucides, 13 grammes de lipides",
            "Lait, 500 kilocalories, 50 grammes de protéines, 100 grammes de glucides, 25 grammes de lipides",
            "Œufs, 300 kilocalories, 30 grammes de protéines, 60 grammes de glucides, 15 grammes de lipides",
        ).forEach { compose.onNodeWithContentDescription(it).assertIsDisplayed() }
    }

    // In French, zero and one are singular.
    @Test
    fun aTotalOfZeroOrOneIsReadInTheSingular() {
        val one = ingredient(energy = 1.0, protein = 0.0, carbs = 1.2, fat = 2.0)
        show(FakeSavedMealRepository(meal(1, "Porridge", one)))

        compose
            .onNodeWithContentDescription(
                "Porridge, 1 kilocalorie, 0 gramme de protéines, 1 gramme de glucides, 2 grammes de lipides",
            ).assertIsDisplayed()
    }

    @Test
    fun eachUnknownTotalIsReadAsUnknown() {
        val unknown = ingredient(energy = null, protein = null, carbs = null, fat = null)
        show(FakeSavedMealRepository(meal(1, "Porridge", unknown)))

        compose
            .onNodeWithContentDescription(
                "Porridge, énergie inconnue, protéines inconnues, glucides inconnus, lipides inconnus",
            ).assertIsDisplayed()
    }

    @Test
    fun aNewSearchStartsAtTheTop() {
        show(many())
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(15)

        compose.onNodeWithText(SEARCH).performTextInput("Repas")
        compose.waitForIdle()

        row("Repas 10").assertIsDisplayed()
    }
}
