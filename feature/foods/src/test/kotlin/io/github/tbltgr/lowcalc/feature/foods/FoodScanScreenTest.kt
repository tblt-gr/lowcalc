package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The camera, the search and the way back from each. */
class FoodScanScreenTest : FoodScanScreenSupport() {
    private fun top(text: String) =
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test
    fun theNewFormShowsTheScanFirstAboveTheName() {
        show()

        compose.onNodeWithText(SCAN).assertHasClickAction().assertHeightIsAtLeast(44)
        assertTrue(top(SCAN) < top(NAME))
    }

    @Test
    fun theFormOfAStoredFoodOffersItToo() {
        show(FakeFormRepository(stored()), mapOf("id" to 1L))

        scan()

        assertShown("Code-barres $SCANNED")
        assertEquals(emptyList<String>(), catalog.asked)
    }

    @Test
    fun theCameraReplacesTheFormAndIsClosedAfterItsAnswer() {
        show()

        openCamera()

        assertShown(FAKE_CAMERA)
        compose.onAllNodesWithText(NAME).assertCountEquals(0)
        answer(ScanResult.Cancelled)
        compose.onAllNodesWithText(FAKE_CAMERA).assertCountEquals(0)
        assertEquals(1, scanner.opened)
        assertEquals(1, scanner.closed)
        assertShown(NAME)
    }

    @Test
    fun backOnTheCameraComesBackToTheForm() {
        show()
        compose.type(NAME, "Riz")
        openCamera()

        back()

        assertEquals("Riz", compose.field(NAME).editableText())
        assertEquals(emptyList<String>(), calls.all)
        compose.onAllNodesWithText("Abandonner les changements\u00A0?").assertCountEquals(0)
    }

    @Test
    fun backDuringTheSearchStopsIt() {
        catalog.gate = CompletableDeferred()
        show()
        scan()

        back()

        assertEquals(1, catalog.cancelled)
        assertShown(NAME)
        assertEquals(emptyList<String>(), calls.all)
    }

    @Test
    fun theCrossDuringTheSearchLeaves() {
        catalog.gate = CompletableDeferred()
        show()
        scan()

        compose.onNodeWithContentDescription("Fermer").performClick()
        compose.waitForIdle()

        assertEquals(listOf("close"), calls.all)
        assertEquals(1, catalog.cancelled)
    }

    @Test
    fun aTapJustAfterTheCameraLeftIsNotForTheForm() {
        show(FakeFormRepository(stored()), mapOf("id" to 1L))
        val save =
            compose
                .onNodeWithText(SAVE)
                .fetchSemanticsNode()
                .boundsInRoot.center
        openCamera()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { scanner.answer(ScanResult.Cancelled) }
        repeat(2) { compose.mainClock.advanceTimeByFrame() }

        compose.onRoot().performTouchInput {
            down(save)
            up()
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertEquals(emptyList<String>(), calls.all)

        // Once it has settled, the form takes the touch.
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().performTouchInput {
            down(save)
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf("close"), calls.all)
    }

    @Test
    fun theWholeScanShowsTheCameraAndLeavesWhenCancelled() {
        show(arguments = mapOf("scan" to true))

        assertShown(FAKE_CAMERA)
        answer(ScanResult.Cancelled)

        assertEquals(listOf("close"), calls.all)
    }

    @Test
    fun theWholeScanGivesBackAKnownFood() {
        show(FakeFormRepository(stored(id = 7, barcode = SCANNED)), mapOf("scan" to true))

        answer(ScanResult.Code(SCANNED))

        assertEquals(listOf("food 7"), calls.all)
        assertEquals(1, scanner.opened)
    }

    @Test
    fun theWholeScanGivesBackAnIncompleteFoodOnceSaved() {
        val repository = FakeFormRepository(stored(barcode = SCANNED, values = arrayOf(Nutrient.ENERGY to 1.0)))
        show(repository, mapOf("scan" to true))
        answer(ScanResult.Code(SCANNED))
        assertShown("Modifier un aliment")
        listOf(PROTEIN, CARBS, FAT).forEach { compose.type(it, "1") }

        compose.onNodeWithText(SAVE).performClick()
        compose.waitForIdle()

        assertEquals(listOf("food 1"), calls.all)
    }
}
