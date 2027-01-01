package io.github.tbltgr.lowcalc.feature.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val SWITCH = "Importer aussi les doublons"
private const val CHANGED = "Tes aliments ont changé depuis l’aperçu. Vérifie-le, puis importe à nouveau."

private const val FILE =
    "nom;base;energie_kcal;proteines_g;glucides_g;lipides_g\n" +
        "Faux;100g;100;10;50;10\n" +
        "Juste;100g;330;10;50;10\n" +
        "Vide;piece;;;;\n" +
        "juste;100g;;;;\n"

/** The preview as the user reads it. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fr-rFR-w360dp-h800dp")
class ImportRouteTest {
    @get:Rule
    val compose = createComposeRule()

    private val documents = FakeDocuments()
    private val foods = FakeFoodStore(storedFood("Biscotte", "12345678"))
    private val importer = FakeImporter(foods)
    private val backups = FakeBackupRepository()
    private lateinit var operations: DataOperations
    private var closed = 0

    private fun show(file: String = FILE) {
        documents.put(file)
        operations =
            DataOperations(
                backups,
                documents,
                CoroutineScope(Dispatchers.Unconfined),
                Dispatchers.Unconfined,
            )
        val viewModel =
            ImportViewModel(
                FoodImports(documents, foods, importer, Dispatchers.Unconfined),
                operations,
                SavedStateHandle(mapOf(IMPORT_DOCUMENT to PICKED_DOCUMENT.toString())),
            )
        compose.setContent {
            LowCalcTheme(darkTheme = false) {
                ImportRoute(onClose = { closed++ }, viewModel = viewModel)
            }
        }
    }

    private val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun scrollTo(text: String) = compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))

    private fun says(text: String) {
        scrollTo(text)
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    // A row of a count is read as one: its label then its figure.
    private fun counts(
        label: String,
        count: String,
    ) = compose.onNode(hasText(label) and hasText(count)).assertExists()

    private fun button(text: String) = compose.onNodeWithText(text)

    @Test
    fun thePreviewShowsTheCountsAndTheLinesOfEachKind() {
        show()

        compose.onNode(hasText("Importer des aliments") and isHeading).assertIsDisplayed()
        counts("Nouveaux", "3")
        counts("Doublons", "1")
        counts("Énergie incohérente", "1")
        counts("À compléter", "1")
        counts("Lignes refusées", "0")
        scrollTo("Ligne 5\u00A0: juste")
        compose.onNode(hasText("Doublons") and isHeading).assertExists()
        scrollTo("Ligne 2\u00A0: Faux")
        scrollTo("Ligne 4\u00A0: Vide")
        scrollTo("Ligne 3\u00A0: Juste")
        compose.onNode(hasText("Lignes refusées") and isHeading).assertDoesNotExist()
        button("Importer 3\u00A0aliments").assertIsEnabled()
        assertTrue(importer.imports.isEmpty())
    }

    @Test
    fun theSwitchIsOffAndAddsTheDuplicatesToWhatTheButtonSays() {
        show()
        compose.onNode(isToggleable()).assertIsOff()

        compose.onNodeWithText(SWITCH).performClick()

        compose.onNode(isToggleable()).assertIsOn()
        button("Importer 4\u00A0aliments").assertIsEnabled()
        counts("À compléter", "2")
    }

    @Test
    fun withoutADuplicateThereIsNoSwitch() {
        show("nom;base\nPain;100g\n")

        compose.onNodeWithText(SWITCH).assertDoesNotExist()
        button("Importer 1\u00A0aliment").assertIsEnabled()
    }

    @Test
    fun nothingToImportDisablesTheButton() {
        show("nom;base\n")

        button("Importer 0\u00A0aliment").assertIsNotEnabled()
    }

    @Test
    fun whileAnotherOperationRunsTheButtonIsDisabled() {
        backups.exportGate = CompletableDeferred()
        show()

        compose.runOnIdle { operations.export(PICKED_DOCUMENT) }

        button("Importer 3\u00A0aliments").assertIsNotEnabled()
        compose.runOnIdle { backups.exportGate?.complete(Unit) }
        button("Importer 3\u00A0aliments").assertIsEnabled()
    }

    // The lines can be thousands: what answers the preview is not under them.
    @Test
    @Config(qualifiers = "+w800dp-h360dp-land")
    fun onAShortScreenTheButtonsComeBeforeTheLines() {
        // A food with all its values, which is in one list alone.
        show("nom;base;energie_kcal;proteines_g;glucides_g;lipides_g\nPain;100g;330;10;50;10\n")

        scrollTo("Ligne 2\u00A0: Pain")

        val line = compose.onNodeWithText("Ligne 2\u00A0: Pain").getUnclippedBoundsInRoot()
        assertTrue(button("Annuler").getUnclippedBoundsInRoot().bottom <= line.top)
    }

    private fun announced(text: String) =
        compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, text))

    @Test
    fun thePreviewIsAnnouncedOnceWithItsNumberOfNewFoods() {
        show()
        announced("Aperçu prêt\u00A0: 3\u00A0nouveaux aliments").assertCountEquals(1)

        compose.onNodeWithText(SWITCH).performClick()
        scrollTo("Ligne 3\u00A0: Juste")

        announced("Aperçu prêt\u00A0: 3\u00A0nouveaux aliments").assertCountEquals(1)
    }

    @Test
    fun oneNewFoodIsAnnouncedInTheSingular() {
        show("nom;base\nPain;100g\n")

        announced("Aperçu prêt\u00A0: 1\u00A0nouvel aliment").assertCountEquals(1)
    }

    @Test
    fun importingClosesTheScreen() {
        show()

        button("Importer 3\u00A0aliments").performClick()
        compose.waitForIdle()

        assertEquals(3, importer.imports.single().size)
        assertEquals(1, closed)
    }

    @Test
    fun whileTheFoodsAreAddedItIsSaidAndNothingCanBeTappedAgain() {
        importer.gate = CompletableDeferred()
        show()

        button("Importer 3\u00A0aliments").performClick()

        compose.onNodeWithText("Import en cours…").assertIsDisplayed()
        button("Importer 3\u00A0aliments").assertDoesNotExist()
        assertEquals(0, closed)
    }

    @Test
    fun cancellingClosesTheScreenAndAddsNothing() {
        show()

        button("Annuler").performClick()
        compose.onNodeWithContentDescription("Retour").performClick()

        assertEquals(2, closed)
        assertTrue(importer.imports.isEmpty())
    }

    @Test
    fun foodsThatChangedAreSaidAndThePreviewIsRedone() {
        show()
        foods.unseen = listOf(storedFood("Vide"))

        button("Importer 3\u00A0aliments").performClick()
        compose.waitForIdle()

        compose.onNodeWithText(CHANGED).assertIsDisplayed()
        button("Importer 2\u00A0aliments").assertIsEnabled()
        assertTrue(importer.imports.isEmpty())
    }

    @Test
    fun everyReasonIsSaidInFrenchWithTheNumberOfItsLine() {
        val header = "nom;energie_kcal;lipides_g;sucre_g;sucre_libre_g;code_barres;base\n"
        val lines =
            listOf(
                "Pain;;;;;100g" to
                    "nombre de cases différent de la première ligne\u00A0; " +
                    "vérifie les virgules et termine par une colonne toujours remplie, comme «\u00A0base\u00A0»",
                "Pain;;;;;;sac" to "la colonne «\u00A0base\u00A0» doit dire 100g, 100ml ou pièce",
                "Pain;;;-;;;100g" to "nombre illisible ou négatif (sucre total)",
                "Pain;;;;;3,01E+12;100g" to
                    "code-barres changé en nombre par le tableur (comme 3,01E+12)\u00A0: " +
                    "mets la colonne au format texte",
                "Pain;;;;;123;100g" to "code-barres\u00A0: de 8 à 14 chiffres attendus",
                "Pain;;;;;12345678;100g" to "code-barres déjà utilisé par «\u00A0Biscotte\u00A0»",
                ";;;;;;100g" to "nom vide",
                "x".repeat(201) + ";;;;;;100g" to "nom de plus de 200 caractères",
                "Pain;901;;;;;100g" to "valeur trop grande (énergie, au plus 900\u00A0kcal)",
                "Pain;;100001;;;;piece" to "valeur trop grande (lipides, au plus 100\u202F000\u00A0g)",
                "Pain;;;1;2;;100g" to "le sucre libre dépasse le sucre total",
                "Riz;;;;;87654321;100g" to null,
                "Riz bis;;;;;87654321;100g" to "code-barres déjà utilisé à la ligne 13",
            )
        show(header + lines.joinToString("") { it.first + "\n" })

        counts("Lignes refusées", "12")
        lines.forEachIndexed { index, (_, reason) ->
            if (reason != null) says("Ligne ${index + 2}\u00A0: $reason")
        }
    }

    @Test
    fun aFileThatCannotBeTakenSaysWhy() {
        show("nom;base;kcal\n")

        compose.onNodeWithText("La colonne «\u00A0kcal\u00A0» n’est pas reconnue.").assertIsDisplayed()
        compose.onNodeWithText("Annuler").assertDoesNotExist()
    }

    @Test
    fun theLastOfFiveThousandLinesIsReached() {
        show("nom;base\n" + (1..5_000).joinToString("") { "Aliment $it;100g\n" })

        button("Importer 5\u202F000\u00A0aliments").assertIsEnabled()
        says("Ligne 5001\u00A0: Aliment 5000")
    }
}
