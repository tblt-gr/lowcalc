package io.github.tbltgr.lowcalc.feature.foods

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

private const val UNKNOWN = "4000000000006"

/** In the whole scan, a known food read over a changed form: the changes are not dropped unasked. */
class FoodScanDropTest : FoodScanSupport() {
    private fun changed(
        repository: FakeFormRepository,
        handle: SavedStateHandle = SavedStateHandle(mapOf("scan" to true)),
    ) = scanFlow(repository, handle).also {
        it.scan.scanned(ScanResult.Code(UNKNOWN))
        it.name("Riz maison")
        it.read()
    }

    private fun asked(viewModel: FoodFormViewModel) = (viewModel.form.scanStep as? ScanStep.Dropping)?.food?.id

    @Test
    fun aKnownFoodOverAChangedFormAsksFirst() {
        val viewModel = changed(FakeFormRepository(stored(id = 7, barcode = SCANNED)))

        assertEquals(7L, asked(viewModel))
        assertNull(viewModel.form.done)
        assertEquals("Riz maison", viewModel.form.input.name)
    }

    @Test
    fun stayingKeepsTheForm() {
        val viewModel = changed(FakeFormRepository(stored(id = 7, barcode = SCANNED)))

        viewModel.scan.cancel()

        assertNull(viewModel.form.scanStep)
        assertNull(viewModel.form.done)
        assertEquals("Riz maison", viewModel.form.input.name)
        assertEquals(UNKNOWN, viewModel.form.barcode)
    }

    @Test
    fun droppingGoesOnWithTheKnownFood() {
        val viewModel = changed(FakeFormRepository(stored(id = 7, barcode = SCANNED)))

        viewModel.scan.drop()

        assertEquals(FormDone.Known(7), viewModel.form.done)
    }

    @Test
    fun droppingOpensTheFormOfAnIncompleteFood() {
        val food = stored(id = 7, barcode = SCANNED, values = arrayOf(Nutrient.ENERGY to 100.0))
        val viewModel = changed(FakeFormRepository(food))

        viewModel.scan.drop()

        assertEquals(7L, viewModel.form.id)
        assertEquals("Riz", viewModel.form.input.name)
        assertNull(viewModel.form.done)
        assertNull(viewModel.form.scanStep)
    }

    // Nothing is written until both questions are answered.
    @Test
    fun anArchivedFoodIsThenAskedToBeRestored() {
        val repository = FakeFormRepository(stored(id = 7, barcode = SCANNED, archivedAt = Instant.EPOCH))
        val viewModel = changed(repository)
        assertEquals(7L, asked(viewModel))

        viewModel.scan.drop()

        assertEquals(7L, (viewModel.form.scanStep as ScanStep.Archived).food.id)
        assertEquals(emptyList<String>(), repository.writes)
        viewModel.scan.restore()
        assertEquals(FormDone.Known(7), viewModel.form.done)
    }

    @Test
    fun aFoundProductIsAChangeToo() {
        catalog.answer = found(product(code = UNKNOWN))
        val viewModel = scanFlow(FakeFormRepository(stored(id = 7, barcode = SCANNED)))
        viewModel.scan.scanned(ScanResult.Code(UNKNOWN))

        viewModel.read()

        assertEquals(7L, asked(viewModel))
    }

    @Test
    fun anUnchangedFormGoesOnAtOnce() {
        val viewModel = scanFlow(FakeFormRepository(stored(id = 7, barcode = SCANNED)))
        viewModel.scan.scanned(ScanResult.Refused)

        viewModel.read()

        assertEquals(FormDone.Known(7), viewModel.form.done)
    }

    @Test
    fun theQuestionComesBackAfterTheDeathOfTheProcess() {
        val repository = FakeFormRepository(stored(id = 7, barcode = SCANNED))
        val handle = SavedStateHandle(mapOf("scan" to true))
        changed(repository, handle)

        val back = scanFlow(repository, handle.copied())

        assertEquals(7L, asked(back))
        assertEquals("Riz maison", back.form.input.name)
    }
}
