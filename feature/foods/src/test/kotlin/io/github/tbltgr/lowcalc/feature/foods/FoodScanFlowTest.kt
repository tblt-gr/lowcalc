package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The whole scan, which starts at the camera and ends on a food or on nothing. */
class FoodScanFlowTest : FoodScanSupport() {
    @Test
    fun itStartsAtTheCamera() {
        val viewModel = scanFlow(FakeFormRepository())

        assertEquals(ScanStep.Camera, viewModel.form.scanStep)
    }

    @Test
    fun aCancelledFirstScanLeaves() {
        val viewModel = scanFlow(FakeFormRepository())

        viewModel.scan.scanned(ScanResult.Cancelled)

        assertEquals(FormDone.Left, viewModel.form.done)
    }

    @Test
    fun aKnownCompleteFoodIsGivenBackAtOnce() {
        val repository = FakeFormRepository(stored(id = 7, barcode = SCANNED))
        val viewModel = scanFlow(repository)

        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        assertEquals(FormDone.Known(7), viewModel.form.done)
        assertNull(viewModel.form.opens)
        assertEquals(emptyList<String>(), repository.writes)
        assertEquals(emptyList<String>(), catalog.asked)
    }

    @Test
    fun aKnownIncompleteFoodOpensItsFormAndIsGivenBackOnceSaved() {
        val repository =
            FakeFormRepository(stored(id = 7, barcode = SCANNED, values = arrayOf(Nutrient.ENERGY to 100.0)))
        val viewModel = scanFlow(repository)

        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        assertEquals(7L, viewModel.form.id)
        assertEquals("Riz", viewModel.form.input.name)
        assertNull(viewModel.form.done)
        assertNull(viewModel.form.scanStep)
        viewModel.number(Nutrient.PROTEIN, "1")
        viewModel.number(Nutrient.CARBS, "2")
        viewModel.number(Nutrient.FAT, "3")

        viewModel.save()

        assertEquals(FormDone.Saved(7), viewModel.form.done)
    }

    @Test
    fun anArchivedFoodIsGivenBackOnceRestored() {
        val repository = FakeFormRepository(stored(id = 7, barcode = SCANNED, archivedAt = Instant.EPOCH))
        val viewModel = scanFlow(repository)
        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        viewModel.scan.restore()

        assertEquals(FormDone.Known(7), viewModel.form.done)
        assertNull(repository.rows.getValue(7).archivedAt)
    }

    @Test
    fun anArchivedIncompleteFoodOpensItsFormOnceRestored() {
        val repository =
            FakeFormRepository(
                stored(id = 7, barcode = SCANNED, archivedAt = Instant.EPOCH, values = arrayOf(Nutrient.FAT to 1.0)),
            )
        val viewModel = scanFlow(repository)
        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        viewModel.scan.restore()

        assertEquals(7L, viewModel.form.id)
        assertTrue(viewModel.form.archivable)
        assertNull(viewModel.form.done)
    }

    @Test
    fun cancellingTheRestorationLeaves() {
        val repository = FakeFormRepository(stored(barcode = SCANNED, archivedAt = Instant.EPOCH))
        val viewModel = scanFlow(repository)
        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        viewModel.scan.cancel()

        assertEquals(FormDone.Left, viewModel.form.done)
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun cancellingTheLookupLeaves() {
        catalog.gate = CompletableDeferred()
        val viewModel = scanFlow(FakeFormRepository())
        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        viewModel.scan.cancel()

        assertEquals(FormDone.Left, viewModel.form.done)
        assertEquals(1, catalog.cancelled)
    }

    @Test
    fun aNewFoodIsGivenBackOnceSaved() {
        catalog.answer = found()
        val repository = FakeFormRepository(stored(id = 3))
        val viewModel = scanFlow(repository)
        viewModel.scan.scanned(ScanResult.Code(SCANNED))
        assertNull(viewModel.form.done)

        viewModel.save()

        assertEquals(FormDone.Saved(4), viewModel.form.done)
    }

    @Test
    fun everyEndWithoutAFoodShowsTheForm() {
        val answers =
            listOf(
                ScanResult.Refused,
                ScanResult.Unavailable,
                ScanResult.Code("2000000000000"),
                ScanResult.Code(SCANNED),
            )
        answers.forEach { answer ->
            catalog.answer = ProductLookup.Offline
            val viewModel = scanFlow(FakeFormRepository())

            viewModel.scan.scanned(answer)

            assertNull("$answer", viewModel.form.done)
            assertNull("$answer", viewModel.form.scanStep)
        }
    }

    @Test
    fun aLaterScanCancelledKeepsTheForm() {
        val viewModel = scanFlow(FakeFormRepository())
        viewModel.scan.scanned(ScanResult.Refused)
        viewModel.name("Riz")

        viewModel.answer(ScanResult.Cancelled)

        assertNull(viewModel.form.done)
        assertEquals("Riz", viewModel.form.input.name)
    }

    // Found once, the scan has led somewhere: a later one cancelled keeps the form.
    @Test
    fun aScanCancelledAfterAFoundProductKeepsTheForm() {
        catalog.answer = found()
        val viewModel = scanFlow(FakeFormRepository())
        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        viewModel.answer(ScanResult.Cancelled)

        assertNull(viewModel.form.done)
        assertEquals("Muesli", viewModel.form.input.name)
    }

    @Test
    fun aScanCancelledAfterAnUnexpectedFailureKeepsTheForm() {
        catalog.failure = IllegalStateException("broken catalog")
        val viewModel = scanFlow(FakeFormRepository())
        viewModel.scan.scanned(ScanResult.Code(SCANNED))

        viewModel.answer(ScanResult.Cancelled)

        assertNull(viewModel.form.done)
    }
}
