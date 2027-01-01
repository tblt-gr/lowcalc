package io.github.tbltgr.lowcalc.feature.foods

import android.database.SQLException
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val CAPTION = "Valeurs pour 100\u00A0g, sauf mention"
private const val EMPTY = "Aucun aliment"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodsListTest {
    @get:Rule
    val compose = createComposeRule()

    private val isPolite = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private fun show(repository: FakeFoodRepository): FoodsViewModel {
        val viewModel = FoodsViewModel(repository, SavedStateHandle())
        compose.setContent(foodsTab(viewModel))
        return viewModel
    }

    private fun show(vararg foods: Food) = show(FakeFoodRepository(*foods))

    /** The texts drawn, one by one, whatever TalkBack reads instead. */
    private fun drawn(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true)

    @Test
    fun nothingButTheSearchShowsWhileLoading() {
        val repository = FakeFoodRepository()
        repository.gates[""] = CompletableDeferred()

        show(repository)

        compose.onNodeWithText("Aliments").assertIsDisplayed()
        compose.onNodeWithText("Chercher un aliment").assertIsDisplayed()
        listOf(CAPTION, EMPTY).forEach { compose.onNodeWithText(it).assertDoesNotExist() }
        compose.onNodeWithText("Aucun résultat", substring = true).assertDoesNotExist()
    }

    @Test
    fun anEmptyListSaysWhatToDo() {
        show()

        compose.onNodeWithText(EMPTY).assertIsDisplayed()
        compose.onNodeWithText("Ajoute ton premier aliment avec le bouton plus.").assertIsDisplayed()
        compose.onNodeWithText(CAPTION).assertDoesNotExist()
    }

    @Test
    fun aRowShowsTheFiguresRoundedByTheDomain() {
        show(food(1, "Flocons d’avoine", energy = 1234.5, protein = 12.5, carbs = 0.4, fat = 7.0))

        compose.onNodeWithText(CAPTION).assertIsDisplayed()
        drawn("Flocons d’avoine")[0].assertIsDisplayed()
        listOf("1\u202F235\u00A0kcal", "13\u00A0g", "0\u00A0g", "7\u00A0g").forEach { drawn(it)[0].assertExists() }
    }

    @Test
    fun aRowIsReadAsOneSentence() {
        show(food(1, "Flocons d’avoine", energy = 1.0, protein = 1.0, carbs = 60.0, fat = 0.0))

        compose
            .onNodeWithContentDescription(
                "Flocons d’avoine, 1 kilocalorie, 1 gramme de protéines, 60 grammes de glucides, " +
                    "0 gramme de lipides",
            ).assertExists()
    }

    @Test
    fun aMissingFatIsADashNeverAZeroAndTheFoodIsToComplete() {
        show(food(1, "Soupe importée", fat = null))

        drawn("–\u00A0g")[0].assertExists()
        drawn("0\u00A0g").assertCountEquals(0)
        drawn("À compléter")[0].assertExists()
        compose.onNodeWithContentDescription("lipides inconnus, À compléter", substring = true).assertExists()
    }

    @Test
    fun aFoodWithoutAnyValueSaysWhichOnesAreUnknown() {
        show(food(1, "Tarte", energy = null, protein = null, carbs = null, fat = null))

        drawn("–\u00A0kcal")[0].assertExists()
        compose
            .onNodeWithContentDescription(
                "Tarte, énergie inconnue, protéines inconnues, glucides inconnus, lipides inconnus, À compléter",
            ).assertExists()
    }

    @Test
    fun theBaseIsSaidWhenItIsNotAHundredGrams() {
        show(food(1, "Lait", base = FoodBase.ML100), food(2, "Œuf", base = FoodBase.PIECE), food(3, "Riz"))

        drawn("pour 100\u00A0ml")[0].assertExists()
        drawn("pour 1\u00A0pièce")[0].assertExists()
        compose.onNodeWithContentDescription("lipides, pour 100\u00A0ml", substring = true).assertExists()
    }

    @Test
    fun theSearchIgnoresAccentsAndCaseAndCanBeCleared() {
        show(food(1, "Crème fraîche"), food(2, "Riz"))

        compose.search("CREME")

        compose.row("Crème fraîche").assertIsDisplayed()
        compose.row("Riz").assertDoesNotExist()
        compose.onNodeWithContentDescription("Effacer la recherche").performClick()
        compose.row("Riz").assertIsDisplayed()
    }

    @Test
    fun aSearchWithoutResultNamesWhatWasSearched() {
        show(food(1, "Riz"))

        compose.search("quinoa")

        compose.onNodeWithText("Aucun résultat pour «\u00A0quinoa\u00A0»").assertIsDisplayed()
        compose.onNodeWithText(EMPTY).assertDoesNotExist()
        compose.onNodeWithText(CAPTION).assertDoesNotExist()
    }

    @Test
    fun aSlowSearchKeepsThePreviousListAndNeverSaysThereIsNoResult() {
        val repository = FakeFoodRepository(food(1, "Riz"))
        val gate = CompletableDeferred<Unit>()
        repository.gates["r"] = gate
        show(repository)

        compose.search("r")

        compose.row("Riz").assertIsDisplayed()
        compose.onNodeWithText("Aucun résultat", substring = true).assertDoesNotExist()
        compose.runOnIdle { gate.complete(Unit) }
        compose.row("Riz").assertIsDisplayed()
    }

    @Test
    fun theListIsBackAtTheTopOnceTheSearchIsCleared() {
        show(*(1L..30L).map { food(it, "Aliment ${it + 100}") }.toTypedArray())

        compose.search("130")
        compose.onNodeWithContentDescription("Effacer la recherche").performClick()

        compose.row("Aliment 101").assertIsDisplayed()
    }

    @Test
    fun theQuerySurvivesARotation() {
        val viewModel = FoodsViewModel(FakeFoodRepository(food(1, "Riz"), food(2, "Pain")), SavedStateHandle())
        val restoration = StateRestorationTester(compose)
        restoration.setContent(foodsTab(viewModel))
        compose.search("pa")

        restoration.emulateSavedInstanceStateRestore()

        compose.onNode(hasSetTextAction()).assertTextEquals("pa")
        compose.row("Pain").assertIsDisplayed()
        compose.row("Riz").assertDoesNotExist()
    }

    @Test
    fun aFailedReadIsSaid() {
        val repository = FakeFoodRepository()
        repository.readFailure = SQLException("damaged")

        show(repository)

        compose.onNodeWithText("Les aliments n’ont pas pu être lus.").assertIsDisplayed()
        compose.onNodeWithText(EMPTY).assertDoesNotExist()
    }

    @Test
    fun theSentenceInPlaceOfTheListIsAnnouncedAndNotAgainAtEachLetter() {
        val repository = FakeFoodRepository()
        repository.readFailure = SQLException("damaged")
        show(repository)
        val notice = compose.onNodeWithText("Les aliments n’ont pas pu être lus.")
        notice.assert(isPolite)
        val first = notice.fetchSemanticsNode().id

        compose.search("r")
        compose.search("i")

        assertEquals(first, notice.fetchSemanticsNode().id)
    }

    @Test
    fun aSearchWithoutResultIsAnnounced() {
        show(food(1, "Riz"))

        compose.search("quinoa")

        compose.onNodeWithText("Aucun résultat pour «\u00A0quinoa\u00A0»").assert(isPolite)
    }

    @Test
    fun nothingIsCutAtTwiceTheTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        val name = "Compote de pommes et de poires sans sucres ajoutés de la maison"
        show(food(1, name, energy = 90_000.0, fat = null, base = FoodBase.PIECE))

        compose.row(name).assertIsDisplayed()
        val texts =
            compose.onAllNodes(
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true,
            )
        repeat(texts.fetchSemanticsNodes().size) { index ->
            val layouts = mutableListOf<TextLayoutResult>()
            texts[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { check(it(layouts)) }
            val layout = layouts.single()
            val text = layout.layoutInput.text
            // Not hasVisualOverflow: the layout handed out keeps the widest width the text could have had.
            assertFalse("$text is cut at the bottom", layout.didOverflowHeight)
            repeat(layout.lineCount) { line ->
                assertFalse("$text is shortened", layout.isLineEllipsized(line))
                val width = layout.getLineRight(line) - layout.getLineLeft(line)
                // A pixel of rounding between the advance of a line and the width of its node.
                assertTrue("$text is cut at the side", width <= layout.size.width + 1)
            }
        }
    }
}
