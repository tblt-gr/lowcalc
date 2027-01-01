package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

private const val ARCHIVED = "«\u00A0Riz\u00A0» est archivé"

/** One test for each row of what a code read leads to. */
class FoodScanRowsTest : FoodScanScreenSupport() {
    private val repository = FakeFormRepository()

    /** The message is said and has the focus, the code is kept, and the form can be saved with it. */
    private fun assertSaidAndSaved(
        message: String,
        code: String?,
    ) {
        compose.onNodeWithText(message).assertIsFocused()
        if (code != null) assertShown("Code-barres $code")
        compose.type(NAME, "Riz")
        listOf(ENERGY, PROTEIN, CARBS, FAT).forEach { compose.type(it, "1") }
        compose.onNodeWithText(SAVE).performClick()
        compose.waitForIdle()
        val saved = repository.rows.getValue(1)
        assertEquals(code, saved.barcode)
        assertEquals(FoodOrigin.MANUAL, saved.origin)
        assertEquals(listOf("close"), calls.all)
    }

    private fun lookUp(
        answer: ProductLookup,
        message: String,
    ) {
        catalog.answer = answer
        show(repository)
        compose.type(NAME, "Biscuit")

        scan()

        assertEquals("Biscuit", compose.field(NAME).editableText())
        assertSaidAndSaved(message, SCANNED)
    }

    @Test
    fun aKnownFoodOpens() {
        repository.rows[7] = stored(id = 7, barcode = SCANNED)
        show(repository)

        scan()

        assertEquals(listOf("open 7"), calls.all)
        assertEquals(emptyList<String>(), catalog.asked)
    }

    @Test
    fun anArchivedFoodAsksToBeRestored() {
        repository.rows[1] = stored(barcode = SCANNED, archivedAt = Instant.EPOCH)
        show(repository)

        scan()

        compose
            .onNode(
                inSheet and
                    androidx.compose.ui.test
                        .hasText(ARCHIVED),
            ).assertExists()
        assertShown("Le restaurer\u00A0?")
        assertShown("Annuler")
        assertEquals(emptyList<String>(), repository.writes)

        compose.onNodeWithText("Restaurer").performClick()
        compose.waitForIdle()

        compose.onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals(listOf("restore 1"), repository.writes)
        assertEquals(listOf("open 1"), calls.all)
    }

    @Test
    fun anArchivedFoodStaysSoAfterAnnuler() {
        repository.rows[1] = stored(barcode = SCANNED, archivedAt = Instant.EPOCH)
        show(repository)
        scan()

        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        compose.onAllNodes(isDialog()).assertCountEquals(0)
        assertEquals(emptyList<String>(), repository.writes)
        assertEquals(emptyList<String>(), calls.all)
    }

    @Test
    fun aShopLabelIsSaidAndNotKept() {
        show(repository)

        scan("2012345000007")

        assertEquals(emptyList<String>(), catalog.asked)
        compose.onAllNodesWithText("Code-barres 2012345000007").assertCountEquals(0)
        assertSaidAndSaved(
            "Étiquette de magasin\u00A0: son numéro peut changer à chaque pesée. Cherche l’aliment par son " +
                "nom, ou remplis la fiche à la main.",
            code = null,
        )
    }

    @Test
    fun anUnknownCodeIsSearchedAndCanBeCancelled() {
        catalog.gate = CompletableDeferred()
        show(repository)
        compose.type(NAME, "Biscuit")

        scan()

        assertShown(SEARCHING)
        compose.onAllNodesWithText(NAME).assertCountEquals(0)
        compose.onNodeWithText("Annuler").performClick()
        compose.waitForIdle()

        assertEquals(1, catalog.cancelled)
        assertEquals("Biscuit", compose.field(NAME).editableText())
        compose.onAllNodesWithText(SEARCHING).assertCountEquals(0)
        compose.onAllNodesWithText("Code-barres $SCANNED").assertCountEquals(0)
        assertEquals(emptyList<String>(), calls.all)
    }

    @Test
    fun aFoundProductFillsTheForm() {
        catalog.answer = found()
        show(repository)

        scan()

        assertEquals("Muesli", compose.field(NAME).editableText())
        assertEquals("370", compose.field(ENERGY).editableText())
        assertEquals("10,5", compose.field(PROTEIN).editableText())
        assertShown("Code-barres $SCANNED")
        assertEquals(emptyList<String>(), repository.writes)
        compose.onNodeWithText(SAVE).performClick()
        compose.waitForIdle()
        assertEquals(FoodOrigin.OFF, repository.rows.getValue(1).origin)
        assertNull(
            repository.rows.getValue(1).nutrients[io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient.FREE_SUGAR],
        )
    }

    @Test
    fun aProductNotInOpenFoodFactsIsTypedByHand() =
        lookUp(
            ProductLookup.NotFound,
            "Ce produit n’est pas dans Open Food Facts. Remplis la fiche à la main.",
        )

    @Test
    fun withoutNetworkTheFoodIsTypedByHand() =
        lookUp(ProductLookup.Offline, "Pas de réseau. Remplis la fiche à la main.")

    @Test
    fun aLateAnswerIsSaid() =
        lookUp(ProductLookup.TimedOut, "Open Food Facts n’a pas répondu à temps. Remplis la fiche à la main.")

    @Test
    fun anUnavailableServiceIsSaid() =
        lookUp(
            ProductLookup.Unavailable,
            "Open Food Facts est indisponible pour le moment. Remplis la fiche à la main.",
        )

    @Test
    fun anUnreadableAnswerIsSaid() =
        lookUp(
            ProductLookup.InvalidResponse,
            "La réponse d’Open Food Facts est illisible. Remplis la fiche à la main.",
        )

    @Test
    fun aRefusedPermissionIsSaid() {
        show(repository)
        openCamera()

        answer(ScanResult.Refused)

        assertSaidAndSaved("Autorise l’appareil photo pour scanner, ou remplis la fiche à la main.", code = null)
    }

    @Test
    fun aMissingScannerIsSaid() {
        show(repository)
        openCamera()

        answer(ScanResult.Unavailable)

        assertSaidAndSaved(
            "Le scanner n’est pas disponible sur ce téléphone. Remplis la fiche à la main.",
            code = null,
        )
    }
}
