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

/** The lock, the barcode and the archiving, as the user meets them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [SCREENSHOT_SDK], qualifiers = SCREENSHOT_QUALIFIERS)
class FoodFormScreenChoicesTest {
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
    fun aFoodUsedByAMealKeepsItsBaseAndCanBeCopied() {
        repository.used += 1
        show(id = 1)

        said(LOCKED)
        listOf("100\u00A0g", "100\u00A0ml", "1\u00A0pièce").forEach { compose.onNodeWithText(it).assertIsNotEnabled() }
        tap("Créer une copie")

        compose.onNodeWithText("Nouvel aliment").assertIsDisplayed()
        assertEquals("Riz (copie)", compose.field(NAME).editableText())
        compose.field(NAME).assertIsDisplayed()
        compose.onNodeWithText(LOCKED).assertDoesNotExist()
        compose.onNodeWithText("Archiver").assertDoesNotExist()
        tap("1\u00A0pièce")
        save()
        assertEquals(FoodBase.PIECE, repository.rows.getValue(2).base)
        assertEquals(stored(), repository.rows.getValue(1))
    }

    // The user did not type this name: it must not open on an error.
    @Test
    fun theCopyOfAFoodWithALongNameCanBeSavedAsItIs() {
        repository = FakeFormRepository(stored(name = "a".repeat(200)))
        repository.used += 1
        show(id = 1)

        tap("Créer une copie")
        assertEquals("a".repeat(192) + " (copie)", compose.field(NAME).editableText())
        save()

        assertEquals(
            "a".repeat(192) + " (copie)",
            repository.rows.getValue(2).name,
        )
    }

    @Test
    fun aBaseLockedAtTheSaveSaysTheSameAsTheLock() {
        show(id = 1)
        tap("1\u00A0pièce")
        repository.used += 1

        save()

        compose.onNodeWithText(LOCKED).assertIsDisplayed()
        compose.onNodeWithText("Créer une copie").assertExists()
        assertEquals(emptyList<String>(), asked())
    }

    @Test
    fun aTakenBarcodeOffersToOpenItsFood() {
        repository = FakeFormRepository(stored(name = "Pain", barcode = CODE))
        show(barcode = CODE)
        said("Code-barres $CODE")
        fillRequired()

        save()

        compose.onNodeWithText("Ce code-barres est déjà celui de «\u00A0Pain\u00A0».").assertIsDisplayed()
        compose.onNodeWithText("Restaurer").assertDoesNotExist()
        tap("Ouvrir")
        assertEquals(listOf("open 1"), asked())
    }

    @Test
    fun aTakenBarcodeOfAnArchivedFoodOffersToRestoreIt() {
        repository = FakeFormRepository(stored(name = "Pain", barcode = CODE, archivedAt = Instant.EPOCH))
        show(barcode = CODE)
        fillRequired()
        save()
        compose.onNodeWithText("Ouvrir").assertDoesNotExist()

        tap("Restaurer")

        assertEquals(null, repository.rows.getValue(1).archivedAt)
        assertEquals(listOf("open 1"), asked())
    }

    @Test
    fun archivingAsksFirstThenEndsTheForm() {
        show(id = 1)
        tap("Archiver")
        compose.onNodeWithText(ASK).assertIsDisplayed()
        compose.onNodeWithText("Annuler").performClick()
        compose.onNodeWithText(ASK).assertDoesNotExist()
        assertEquals(emptyList<String>(), repository.writes)

        tap("Archiver")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        repeat(2) { compose.onNode(hasText("Archiver") and inSheet).performClick() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals(listOf("archive 1"), repository.writes)
        assertEquals(listOf("archived 1 Riz"), asked())
    }

    @Test
    fun aFailedArchiveIsSaid() {
        repository.writeFailure = SQLException("disk is full")
        show(id = 1)

        tap("Archiver")
        compose.onNode(hasText("Archiver") and inSheet).performClick()

        compose.onNodeWithText("L’opération n’a pas abouti. Réessaie.").assertIsDisplayed()
        assertEquals(emptyList<String>(), asked())
    }

    @Test
    fun everythingThatTakesATouchIsTallEnough() {
        repository.used += 1
        show(id = 1)

        listOf(NAME, ENERGY, PROTEIN, "Sel", SUGAR).forEach { compose.field(it).assertHeightIsAtLeast(48) }
        listOf("100\u00A0g", "Tout", SAVE, "Archiver", "Créer une copie").forEach {
            compose.onNodeWithText(it).assertHeightIsAtLeast(48)
        }
        compose.onNode(hasContentDescription("Fermer")).assertHeightIsAtLeast(48)
    }
}
