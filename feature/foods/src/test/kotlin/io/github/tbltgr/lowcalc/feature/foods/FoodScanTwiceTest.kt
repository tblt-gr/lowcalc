package io.github.tbltgr.lowcalc.feature.foods

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.scan.ProductLookup
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val OTHER = "4000000000006"
private const val LABEL = "2000000000008"

private val Failures =
    listOf(
        ProductLookup.NotFound to ScanMessage.NOT_FOUND,
        ProductLookup.Offline to ScanMessage.OFFLINE,
        ProductLookup.TimedOut to ScanMessage.TIMED_OUT,
        ProductLookup.Unavailable to ScanMessage.UNAVAILABLE,
        ProductLookup.InvalidResponse to ScanMessage.INVALID_RESPONSE,
    )

/** A second scan on a new food: nothing of the first product stays under another code. */
class FoodScanTwiceTest : FoodScanSupport() {
    // Per 100 ml, so that a base that stays shows.
    private val drink =
        product(name = "Lait", base = FoodBase.ML100, values = arrayOf(Nutrient.ENERGY to 46.0, Nutrient.FAT to 1.5))

    private fun scannedOnce(handle: SavedStateHandle = SavedStateHandle()): FoodFormViewModel {
        catalog.answer = found(drink)
        return newScanForm(FakeFormRepository(), handle).also { it.read() }
    }

    private fun FoodFormViewModel.readOther(answer: ProductLookup) {
        catalog.answer = answer
        read(OTHER)
    }

    @Test
    fun aFailureTakesBackAllThatTheFirstProductPut() {
        Failures.forEach { (answer, message) ->
            val viewModel = scannedOnce()

            viewModel.readOther(answer)

            assertEquals("$answer", FoodInput(), viewModel.form.input)
            assertEquals("$answer", OTHER, viewModel.form.barcode)
            assertEquals("$answer", FoodOrigin.MANUAL, viewModel.form.origin)
            assertEquals("$answer", message, viewModel.form.scanMessage)
        }
    }

    @Test
    fun aFailureKeepsWhatWasTypedOrChangedUnderItsBase() {
        val viewModel = scannedOnce()
        viewModel.name("Lait d’avoine")
        viewModel.number(Nutrient.FAT, "2")
        viewModel.number(Nutrient.FIBER, "0,8")

        viewModel.readOther(ProductLookup.NotFound)

        assertEquals(
            FoodInput(
                name = "Lait d’avoine",
                base = FoodBase.ML100,
                numbers = mapOf(Nutrient.FAT to "2", Nutrient.FIBER to "0,8"),
            ),
            viewModel.form.input,
        )
        assertEquals(FoodOrigin.MANUAL, viewModel.form.origin)
    }

    @Test
    fun aBaseChosenByHandStays() {
        val viewModel = scannedOnce()
        viewModel.base(FoodBase.PIECE)

        viewModel.readOther(ProductLookup.NotFound)

        assertEquals(FoodInput(base = FoodBase.PIECE), viewModel.form.input)
    }

    @Test
    fun aSecondProductWithoutANameDoesNotTakeTheFirstName() {
        val viewModel = scannedOnce()

        viewModel.readOther(found(product(code = OTHER, name = null, values = arrayOf(Nutrient.SALT to 1.0))))

        assertEquals(FoodInput(numbers = mapOf(Nutrient.SALT to "1")), viewModel.form.input)
        assertEquals(FoodOrigin.OFF, viewModel.form.origin)
    }

    @Test
    fun aTypedNameStaysOverASecondProductWithoutOne() {
        val viewModel = scannedOnce()
        viewModel.name("Mon lait")

        viewModel.readOther(found(product(code = OTHER, name = null)))

        assertEquals("Mon lait", viewModel.form.input.name)
    }

    // The second product is then the one to take back.
    @Test
    fun aThirdFailureTakesBackTheSecondProductAndNotTheTypedName() {
        val viewModel = scannedOnce()
        viewModel.name("Mon lait")
        viewModel.readOther(found(product(code = OTHER, name = null)))

        catalog.answer = ProductLookup.NotFound
        viewModel.read("5000000000000")

        assertEquals("Mon lait", viewModel.form.input.name)
        assertEquals(emptyMap<Nutrient, String>(), viewModel.form.input.numbers)
    }

    @Test
    fun theSameCodeAgainTakesNothingBack() {
        val viewModel = scannedOnce()
        val before = viewModel.form.input
        catalog.answer = ProductLookup.Offline

        viewModel.read()

        assertEquals(before, viewModel.form.input)
        assertEquals(SCANNED, viewModel.form.barcode)
        assertEquals(FoodOrigin.OFF, viewModel.form.origin)
        assertEquals(ScanMessage.OFFLINE, viewModel.form.scanMessage)
    }

    @Test
    fun aCancelledSecondLookupChangesNothing() {
        val viewModel = scannedOnce()
        val before = viewModel.form
        catalog.gate = CompletableDeferred()
        viewModel.read(OTHER)

        viewModel.scan.cancel()

        assertEquals(before.input, viewModel.form.input)
        assertEquals(SCANNED, viewModel.form.barcode)
        assertEquals(FoodOrigin.OFF, viewModel.form.origin)
    }

    // The label is not that of the product scanned before it, which the user is no longer on.
    @Test
    fun aShopLabelTakesBackTheFirstProductAndItsCode() {
        val viewModel = scannedOnce()

        viewModel.read(LABEL)

        assertEquals(FoodInput(), viewModel.form.input)
        assertNull(viewModel.form.barcode)
        assertEquals(FoodOrigin.MANUAL, viewModel.form.origin)
        assertEquals(ScanMessage.SHOP_LABEL, viewModel.form.scanMessage)
    }

    @Test
    fun aFoodTypedAfterALabelKeepsNothingOfTheProductBefore() {
        val repository = FakeFormRepository()
        catalog.answer = found()
        val viewModel = newScanForm(repository)
        viewModel.read()
        viewModel.read(LABEL)

        viewModel.typeRequired(name = "Comté")
        viewModel.save()

        val stored = repository.rows.getValue(1)
        assertEquals("Comté", stored.name)
        assertNull(stored.barcode)
        assertNull(stored.nutrients[Nutrient.SUGAR])
        assertEquals(FoodOrigin.MANUAL, stored.origin)
    }

    @Test
    fun aShopLabelTakesBackACodeThatWasNotFound() {
        val viewModel = newScanForm(FakeFormRepository())
        viewModel.name("Comté")
        viewModel.read()

        viewModel.read(LABEL)

        assertNull(viewModel.form.barcode)
        assertEquals("Comté", viewModel.form.input.name)
    }

    // Not a code that was scanned.
    @Test
    fun aShopLabelKeepsTheCodeTheFormOpenedWith() {
        val viewModel = newScanForm(FakeFormRepository(), SavedStateHandle(mapOf("barcode" to OTHER)))

        viewModel.read(LABEL)

        assertEquals(OTHER, viewModel.form.barcode)
    }

    @Test
    fun whatTheFirstProductPutIsStillKnownAfterTheDeathOfTheProcess() {
        val handle = SavedStateHandle()
        scannedOnce(handle).name("Mon lait")
        val back = newScanForm(FakeFormRepository(), handle.copied())

        back.readOther(ProductLookup.NotFound)

        assertEquals(FoodInput(name = "Mon lait"), back.form.input)
    }

    @Test
    fun whatIsStoredAfterAFailureIsTypedByHandOnly() {
        val repository = FakeFormRepository()
        catalog.answer = found(drink)
        val viewModel = newScanForm(repository)
        viewModel.read()
        viewModel.readOther(ProductLookup.NotFound)

        viewModel.typeRequired(name = "Jus")
        viewModel.save()

        val stored = repository.rows.getValue(1)
        assertEquals(OTHER, stored.barcode)
        assertEquals(FoodOrigin.MANUAL, stored.origin)
        assertEquals(FoodBase.G100, stored.base)
        assertNull(stored.nutrients[Nutrient.SALT])
    }
}
