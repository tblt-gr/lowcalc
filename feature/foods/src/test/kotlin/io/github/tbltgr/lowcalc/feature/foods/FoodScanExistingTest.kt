package io.github.tbltgr.lowcalc.feature.foods

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val OTHER = "4000000000000"

/** On the form of a stored food, the scan only attaches the code. */
class FoodScanExistingTest : FoodScanSupport() {
    private fun form(repository: FakeFormRepository) =
        FoodFormViewModel(repository, catalog, SavedStateHandle(mapOf("id" to 1L)))

    @Test
    fun theCodeIsAttachedWithNoLookupAndStoredAtTheSave() {
        val repository = FakeFormRepository(stored())
        val viewModel = form(repository)
        val typed = viewModel.form.input

        viewModel.read()

        assertEquals(SCANNED, viewModel.form.barcode)
        assertEquals(typed, viewModel.form.input)
        assertEquals(emptyList<String>(), catalog.asked)
        assertEquals(emptyList<String>(), repository.writes)

        viewModel.save()

        assertEquals(SCANNED, repository.rows.getValue(1).barcode)
        assertEquals(FoodOrigin.MANUAL, repository.rows.getValue(1).origin)
    }

    @Test
    fun aCodeOfAnotherFoodIsSaidAtTheSave() {
        val repository = FakeFormRepository(stored(), stored(id = 2, name = "Pain", barcode = SCANNED))
        val viewModel = form(repository)
        viewModel.read()

        viewModel.save()

        assertEquals("Pain", viewModel.form.barcodeTaken?.name)
        assertNull(repository.rows.getValue(1).barcode)
        assertNull(viewModel.form.opens)

        viewModel.read(OTHER)

        assertNull(viewModel.form.barcodeTaken)
    }

    @Test
    fun aShopLabelIsNotAttached() {
        listOf("0200000000000", "2000000000000", "2900000000000").forEach { code ->
            val repository = FakeFormRepository(stored(barcode = OTHER))
            val viewModel = form(repository)

            viewModel.read(code)
            viewModel.save()

            assertEquals(code, ScanMessage.SHOP_LABEL, viewModel.form.scanMessage)
            assertEquals(code, OTHER, repository.rows.getValue(1).barcode)
        }
        assertEquals(emptyList<String>(), catalog.asked)
    }

    @Test
    fun leavingWithAnAttachedCodeAsks() {
        val viewModel = form(FakeFormRepository(stored()))
        viewModel.read()

        viewModel.leave()

        assertTrue(viewModel.form.asksLeave)
    }

    @Test
    fun scanningTheCodeItAlreadyHasLeavesNothingToLose() {
        val viewModel = form(FakeFormRepository(stored(barcode = SCANNED)))
        viewModel.read()

        viewModel.leave()

        assertEquals(FormDone.Left, viewModel.form.done)
    }

    @Test
    fun aCopyStartsWithoutTheMessageOfTheScan() {
        val viewModel = form(FakeFormRepository(stored()))
        viewModel.read("2000000000000")

        viewModel.copy("Riz (copie)")

        assertNull(viewModel.form.scanMessage)
        assertNull(viewModel.form.barcode)
    }
}
