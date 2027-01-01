package io.github.tbltgr.lowcalc.feature.foods

import android.database.SQLException
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_QUALIFIERS
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

private const val REQUIRED = "Ce champ est obligatoire."
private const val NOT_A_NUMBER = "Entre un nombre positif."
private const val LOCKED =
    "Un repas utilise cet aliment\u00A0: sa base ne change plus, sinon «\u00A030\u00A0g\u00A0» deviendrait " +
        "«\u00A030\u00A0pièces\u00A0»."
private const val HELP = "Fruits entiers et lait nature\u00A0: aucun. Miel, sirop, jus, sucre ajouté\u00A0: tout."
private const val SAVE_FAILED = "L’aliment n’a pas pu être enregistré."
private const val CODE = "3000000000017"
private const val ASK = "Archiver «\u00A0Riz\u00A0»\u00A0?"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val calls = FormCalls()
    private var repository = FakeFormRepository(stored())

    private fun show(
        id: Long? = null,
        barcode: String? = null,
    ) {
        val viewModel =
            FoodFormViewModel(repository, SavedStateHandle(mapOf("id" to id, "barcode" to barcode)))
        compose.setContent(foodForm({ viewModel }, calls))
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun save() = compose.onNodeWithText(SAVE).performClick()

    /** What the form asked of the app, once the screen has followed its state. */
    private fun asked(): List<String> {
        compose.waitForIdle()
        return calls.all
    }

    private fun fillRequired() {
        compose.type(NAME, "Pain")
        compose.type(ENERGY, "265")
        compose.type(PROTEIN, "9")
        compose.type(CARBS, "49")
        compose.type(FAT, "3,2")
    }

    private fun said(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    private fun texts(label: String) =
        compose
            .field(label)
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .map { it.text }

    @Test
    fun aNewFoodHasItsTitleItsLabelsAndEveryNumberUnknown() {
        show()

        compose.onNodeWithText("Nouvel aliment").assertIsDisplayed()
        compose.onNodeWithText("Valeurs pour").assertExists()
        compose.onNodeWithText("100\u00A0g").assertIsSelected()
        compose.onNodeWithText("100\u00A0ml").assertExists()
        compose.onNodeWithText("1\u00A0pièce").assertExists()
        assertEquals(listOf(ENERGY, "kilocalories", "inconnu"), texts(ENERGY))
        listOf(PROTEIN, CARBS, FAT, "Fibres", "Sel", SUGAR).forEach {
            assertEquals(listOf(it, "grammes", "inconnu"), texts(it))
        }
        compose.onNodeWithText("Dont sucre libre").assertExists()
        listOf("Aucun", "Tout", "Valeur").forEach { compose.onNodeWithText(it).assertExists() }
        said(HELP)
        compose.onNodeWithText("Archiver").assertDoesNotExist()
        compose.onNode(hasText("Code-barres", substring = true)).assertDoesNotExist()
    }

    @Test
    fun aStoredFoodShowsItsValuesAndCanBeArchived() {
        show(id = 1)

        compose.onNodeWithText("Modifier un aliment").assertIsDisplayed()
        assertEquals("Riz", compose.field(NAME).editableText())
        assertEquals("362", compose.field(ENERGY).editableText())
        said("Archiver")
    }

    @Test
    fun closeLeavesTheForm() {
        show()

        compose.onNodeWithContentDescription("Fermer").assertHeightIsAtLeast(48).performClick()

        assertEquals(listOf("close"), asked())
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun savingClosesTheForm() {
        repository = FakeFormRepository()
        show()
        fillRequired()

        save()

        assertEquals(listOf("close"), asked())
        assertEquals(
            3.2,
            repository.rows
                .getValue(1)
                .nutrients[Nutrient.FAT],
        )
    }

    @Test
    fun theButtonIsOffWhileSaving() {
        repository = FakeFormRepository()
        val gate = CompletableDeferred<Unit>()
        repository.writeGate = gate
        show()
        fillRequired()

        save()
        compose.onNodeWithText(SAVE).assertIsNotEnabled()
        gate.complete(Unit)

        assertEquals(listOf("save null"), repository.writes)
        assertEquals(listOf("close"), asked())
    }

    @Test
    fun aFailedSaveIsSaidAndKeepsTheForm() {
        repository.writeFailure = SQLException("disk is full")
        show(id = 1)
        compose.type(NAME, "Riz long")

        save()

        compose.onNodeWithText(SAVE_FAILED).assertIsDisplayed()
        assertEquals("Riz long", compose.field(NAME).editableText())
        compose.onNodeWithText(SAVE).assertIsEnabled()
        assertEquals(emptyList<String>(), asked())
    }

    @Test
    fun theErrorsShowUnderTheirFieldsAfterASaveAndTheFirstOneHasTheFocus() {
        show()
        compose.onNodeWithText(REQUIRED).assertDoesNotExist()
        compose.type(NAME, "Pain")
        compose.type(CARBS, "abc")

        save()

        compose.field(ENERGY).assertIsFocused().assertHasError(REQUIRED)
        compose.field(PROTEIN).assertHasError(REQUIRED)
        compose.field(CARBS).assertHasError(NOT_A_NUMBER)
        compose.field(FAT).assertHasError(REQUIRED)
        compose.field(NAME).assert(noError)
        assertEquals(3, compose.onAllNodesWithText(REQUIRED).fetchSemanticsNodes().size)
        compose.onNodeWithText(NOT_A_NUMBER).assertExists()
        assertEquals(1, repository.rows.size)
    }

    @Test
    fun theLimitsAreSaidForTheChosenBase() {
        show(id = 1)
        compose.type(ENERGY, "901")
        compose.type(PROTEIN, "101")
        save()
        said("Au plus 900\u00A0kcal pour 100\u00A0g.")
        said("Au plus 100\u00A0g pour 100\u00A0g.")

        tap("100\u00A0ml")
        said("Au plus 900\u00A0kcal pour 100\u00A0ml.")
        said("Au plus 100\u00A0g pour 100\u00A0ml.")

        tap("1\u00A0pièce")
        compose.type(ENERGY, "100001")
        compose.type(PROTEIN, "100001")
        said("Au plus 100\u202F000\u00A0kcal pour 1\u00A0pièce.")
        said("Au plus 100\u202F000\u00A0g pour 1\u00A0pièce.")
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun theFreeSugarErrorsShowUnderTheChoiceAndTheValue() {
        show(id = 1)
        tap("Tout")
        save()
        said("Indique le sucre total pour choisir «\u00A0Tout\u00A0».")

        compose.type(SUGAR, "4")
        compose.onNode(hasText("Indique", substring = true)).assertDoesNotExist()
        tap("Valeur")
        compose.type("Dont sucre libre, Valeur", "5")

        said("Le sucre libre ne peut pas dépasser le sucre total.")
        save()
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun theValueFieldShowsWithItsChoiceOnlyAndTheChoiceCanBeCleared() {
        show()
        compose.onNodeWithText("Valeur").performScrollTo()
        compose.field("Dont sucre libre, Valeur").assertDoesNotExist()

        tap("Valeur")
        compose.field("Dont sucre libre, Valeur").assertExists()
        tap("Valeur")

        compose.field("Dont sucre libre, Valeur").assertDoesNotExist()
    }

    @Test
    fun anEnergyFarFromTheMacrosIsWarnedAndTheFoodStillSaved() {
        show(id = 1)
        compose.type(ENERGY, "100")

        said("L’énergie ne correspond pas aux macros (environ 355\u00A0kcal). L’alcool peut l’expliquer.")
        save()

        assertEquals(listOf("close"), asked())
    }

    @Test
    fun aFoodThatIsGoneSaysSo() {
        repository = FakeFormRepository()
        show(id = 1)

        compose.onNodeWithText("Cet aliment n’existe plus.").assertIsDisplayed()
        compose.onNodeWithText(SAVE).assertDoesNotExist()
        compose.onNodeWithContentDescription("Fermer").assertExists()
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
        tap("Valeur")
        compose.field(SUGAR).performScrollTo().performClick()

        compose.field(SUGAR).performImeAction()

        compose.field("Dont sucre libre, Valeur").assertIsFocused()
    }
}
