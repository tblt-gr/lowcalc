package io.github.tbltgr.lowcalc.feature.foods

import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the answer of Open Food Facts puts in the form, and what it leaves. */
class FoodScanFillTest : FoodScanSupport() {
    @Test
    fun aFoundProductFillsTheFormAndIsStoredOnlyOnceSaved() {
        catalog.answer = found()
        val repository = FakeFormRepository()
        val viewModel = newScanForm(repository)

        viewModel.read()

        val input = viewModel.form.input
        assertEquals("Muesli", input.name)
        assertEquals(FoodBase.G100, input.base)
        assertEquals(
            mapOf(
                Nutrient.ENERGY to "370",
                Nutrient.PROTEIN to "10,5",
                Nutrient.CARBS to "62",
                Nutrient.FAT to "7",
                Nutrient.SUGAR to "21",
            ),
            input.numbers,
        )
        assertNull(input.freeSugar)
        assertEquals(SCANNED, viewModel.form.barcode)
        assertNull(viewModel.form.scanMessage)
        assertEquals(emptyList<String>(), repository.writes)

        viewModel.save()

        val saved = repository.rows.getValue(1)
        assertEquals(FoodOrigin.OFF, saved.origin)
        assertEquals(SCANNED, saved.barcode)
        assertEquals(10.5, saved.nutrients[Nutrient.PROTEIN])
        assertNull(saved.nutrients[Nutrient.FIBER])
        assertNull(saved.nutrients[Nutrient.SALT])
        assertNull(saved.nutrients[Nutrient.FREE_SUGAR])
    }

    @Test
    fun aFoundProductLeavesNoValueTypedUnderAnotherBase() {
        catalog.answer = found(product(name = null, values = arrayOf(Nutrient.ENERGY to 370.0)))
        val viewModel = newScanForm(FakeFormRepository())
        viewModel.base(FoodBase.PIECE)
        viewModel.typeRequired(name = "Biscuit")
        Nutrient.entries.forEach { viewModel.number(it, "3") }
        viewModel.freeSugar(FreeSugarKind.VALUE)

        viewModel.read()

        val input = viewModel.form.input
        assertEquals("Biscuit", input.name)
        assertEquals(FoodBase.G100, input.base)
        assertEquals(mapOf(Nutrient.ENERGY to "370"), input.numbers)
        assertNull(input.freeSugar)
    }

    @Test
    fun aFailedLookupKeepsTheCodeAndEveryTypedValue() {
        val failures =
            mapOf(
                ProductLookup.NotFound to ScanMessage.NOT_FOUND,
                ProductLookup.Offline to ScanMessage.OFFLINE,
                ProductLookup.TimedOut to ScanMessage.TIMED_OUT,
                ProductLookup.Unavailable to ScanMessage.UNAVAILABLE,
                ProductLookup.InvalidResponse to ScanMessage.INVALID_RESPONSE,
            )
        failures.forEach { (lookup, message) ->
            catalog.answer = lookup
            val repository = FakeFormRepository()
            val viewModel = newScanForm(repository)
            viewModel.base(FoodBase.PIECE)
            viewModel.typeRequired(name = "Biscuit")
            viewModel.freeSugar(FreeSugarKind.NONE)
            val typed = viewModel.form.input

            viewModel.read()

            assertEquals(message, viewModel.form.scanMessage)
            assertEquals(FormTarget.SCAN, viewModel.form.attention)
            assertEquals(typed, viewModel.form.input)
            assertEquals(SCANNED, viewModel.form.barcode)
            viewModel.save()
            assertEquals(SCANNED, repository.rows.getValue(1).barcode)
            assertEquals(FoodOrigin.MANUAL, repository.rows.getValue(1).origin)
        }
    }

    @Test
    fun aRefusedOrMissingCameraLeavesTheFormUsable() {
        val answers =
            mapOf(
                ScanResult.Refused to ScanMessage.CAMERA_REFUSED,
                ScanResult.Unavailable to ScanMessage.NO_SCANNER,
            )
        answers.forEach { (result, message) ->
            val repository = FakeFormRepository()
            val viewModel = newScanForm(repository)

            viewModel.answer(result)

            assertEquals(message, viewModel.form.scanMessage)
            assertNull(viewModel.form.scanStep)
            assertNull(viewModel.form.barcode)
            viewModel.typeRequired()
            viewModel.save()
            assertEquals(1, repository.rows.size)
        }
    }

    @Test
    fun aCancelledScanChangesNothing() {
        val viewModel = newScanForm(FakeFormRepository())
        viewModel.typeRequired()
        val before = viewModel.form

        viewModel.answer(ScanResult.Cancelled)

        assertEquals(before, viewModel.form)
    }
}
