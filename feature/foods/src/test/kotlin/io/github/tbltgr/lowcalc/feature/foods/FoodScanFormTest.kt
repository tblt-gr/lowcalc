package io.github.tbltgr.lowcalc.feature.foods

import android.database.SQLException
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Where a code read on the form of a new food leads. */
class FoodScanFormTest : FoodScanSupport() {
    @Test
    fun aKnownCodeOpensItsFoodWithNoLookup() {
        val repository = FakeFormRepository(stored(id = 7, barcode = SCANNED))
        val viewModel = newScanForm(repository)
        viewModel.name("Riz long")

        viewModel.read()

        assertEquals(7L, viewModel.form.opens)
        assertEquals(emptyList<String>(), catalog.asked)
        assertNull(viewModel.form.scanStep)
        assertNull(viewModel.form.barcode)
        assertEquals("Riz long", viewModel.form.input.name)
    }

    @Test
    fun anArchivedFoodIsRestoredOnlyOnceConfirmed() {
        val repository = FakeFormRepository(stored(id = 7, barcode = SCANNED, archivedAt = Instant.EPOCH))
        val viewModel = newScanForm(repository)

        viewModel.read()

        assertEquals(7L, (viewModel.form.scanStep as ScanStep.Archived).food.id)
        assertEquals(emptyList<String>(), repository.writes)
        assertNull(viewModel.form.opens)

        viewModel.scan.restore()

        assertEquals(listOf("restore 7"), repository.writes)
        assertEquals(7L, viewModel.form.opens)
        assertNull(viewModel.form.scanStep)
        assertEquals(emptyList<String>(), catalog.asked)
    }

    @Test
    fun cancellingTheRestorationWritesNothing() {
        val repository = FakeFormRepository(stored(barcode = SCANNED, archivedAt = Instant.EPOCH))
        val viewModel = newScanForm(repository)
        viewModel.read()

        viewModel.scan.cancel()

        assertNull(viewModel.form.scanStep)
        assertNull(viewModel.form.done)
        assertNull(viewModel.form.opens)
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun aRestorationAskedTwiceIsWrittenOnceAndCannotBeCancelled() {
        val repository = FakeFormRepository(stored(barcode = SCANNED, archivedAt = Instant.EPOCH))
        repository.writeGate = CompletableDeferred()
        val viewModel = newScanForm(repository)
        viewModel.read()

        viewModel.scan.restore()
        viewModel.scan.restore()
        viewModel.scan.cancel()
        repository.writeGate?.complete(Unit)

        assertEquals(listOf("restore 1"), repository.writes)
        assertEquals(1L, viewModel.form.opens)
    }

    @Test
    fun aFailedRestorationIsSaidAndNothingOpens() {
        val repository = FakeFormRepository(stored(barcode = SCANNED, archivedAt = Instant.EPOCH))
        repository.writeFailure = SQLException("full")
        val viewModel = newScanForm(repository)
        viewModel.read()

        viewModel.scan.restore()

        assertEquals(FormFailure.OPERATION, viewModel.form.failure)
        assertNull(viewModel.form.scanStep)
        assertNull(viewModel.form.opens)
        assertFalse(viewModel.form.busy)
    }

    @Test
    fun aShopLabelIsNeitherLookedUpNorKept() {
        listOf("0200000000000", "2000000000000", "2900000000000").forEach { code ->
            val repository = FakeFormRepository()
            val viewModel = newScanForm(repository)
            viewModel.name("Comté")

            viewModel.read(code)

            assertEquals(code, ScanMessage.SHOP_LABEL, viewModel.form.scanMessage)
            assertNull(code, viewModel.form.barcode)
            assertEquals("Comté", viewModel.form.input.name)
            assertEquals(emptyList<String>(), catalog.asked)
            assertEquals(emptyList<String>(), repository.codesRead)
            viewModel.typeRequired(name = "Comté")
            viewModel.save()
            assertNull(repository.rows.getValue(1).barcode)
        }
    }

    @Test
    fun theNumbersAroundTheShopLabelsAreLookedUp() {
        val codes = listOf("0300000000000", "1900000000000", "3000000000000", "20000004")

        codes.forEach { code ->
            val viewModel = newScanForm(FakeFormRepository())

            viewModel.read(code)

            assertEquals(code, viewModel.form.barcode)
            assertEquals(ScanMessage.NOT_FOUND, viewModel.form.scanMessage)
        }
        assertEquals(codes, catalog.asked)
    }

    @Test
    fun aShopLabelOfTheRouteIsLeftOut() {
        assertNull(newForm(FakeFormRepository(), barcode = "2000000000000").form.barcode)
    }

    @Test
    fun anUnknownCodeIsSearchedUntilCancelled() {
        catalog.gate = CompletableDeferred()
        val viewModel = newScanForm(FakeFormRepository())
        viewModel.name("Muesli maison")

        viewModel.read()

        assertEquals(ScanStep.Searching(SCANNED), viewModel.form.scanStep)
        val before = viewModel.form

        viewModel.scan.cancel()

        assertEquals(1, catalog.cancelled)
        assertEquals(before.copy(scanStep = null), viewModel.form)
        catalog.answer = found()
        catalog.gate?.complete(Unit)
        assertEquals(before.copy(scanStep = null), viewModel.form)
    }

    @Test
    fun aFormClosedDuringTheLookupIsNotFilled() {
        catalog.gate = CompletableDeferred()
        catalog.answer = found()
        val viewModel = newScanForm(FakeFormRepository())
        viewModel.read()

        viewModel.leave()
        catalog.gate?.complete(Unit)

        assertEquals(FormDone.Left, viewModel.form.done)
        assertEquals(1, catalog.cancelled)
        assertEquals("", viewModel.form.input.name)
        assertNull(viewModel.form.barcode)
    }

    @Test
    fun oneScanHasOneAnswer() {
        catalog.gate = CompletableDeferred()
        val viewModel = newScanForm(FakeFormRepository())
        viewModel.read()

        viewModel.scan.scanned(ScanResult.Code(SCANNED))
        viewModel.scan.scanned(ScanResult.Code("4000000000000"))
        viewModel.scan.scanned(ScanResult.Cancelled)

        assertEquals(listOf(SCANNED), catalog.asked)
        assertEquals(ScanStep.Searching(SCANNED), viewModel.form.scanStep)
    }

    @Test
    fun anAnswerWithoutACameraIsIgnored() {
        val viewModel = newScanForm(FakeFormRepository())

        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        assertEquals(emptyList<String>(), catalog.asked)
        assertNull(viewModel.form.barcode)
    }

    @Test
    fun anotherScanTakesTheMessageAway() {
        val viewModel = newScanForm(FakeFormRepository())
        viewModel.answer(ScanResult.Refused)

        viewModel.scan.start()

        assertNull(viewModel.form.scanMessage)
        assertEquals(ScanStep.Camera, viewModel.form.scanStep)
    }

    @Test
    fun anUnexpectedFailureIsSaidAndTheFormStays() {
        val repository = FakeFormRepository()
        repository.barcodeFailure = SQLException("broken")
        val viewModel = newScanForm(repository)

        viewModel.read()

        assertEquals(FormFailure.OPERATION, viewModel.form.failure)
        assertNull(viewModel.form.scanStep)
    }

    @Test
    fun aPrefilledOrCodedFormAsksBeforeItIsLeft() {
        val answers = listOf(found(), found(product(name = null, values = emptyArray())), ProductLookup.Offline)
        answers.forEach { lookup ->
            catalog.answer = lookup
            val viewModel = newScanForm(FakeFormRepository())
            viewModel.read()

            viewModel.leave()

            assertTrue("$lookup", viewModel.form.asksLeave)
            assertNull(viewModel.form.done)
        }
    }

    @Test
    fun aScanThatAddsNothingAsksNothing() {
        val viewModel = newScanForm(FakeFormRepository())
        viewModel.read("2000000000000")

        viewModel.leave()

        assertEquals(FormDone.Left, viewModel.form.done)
    }
}
