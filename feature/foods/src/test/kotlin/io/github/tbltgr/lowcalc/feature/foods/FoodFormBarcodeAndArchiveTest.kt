package io.github.tbltgr.lowcalc.feature.foods

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

private const val CODE = "3000000000017"

/** A taken barcode and the archiving. */
class FoodFormBarcodeAndArchiveTest : FoodFormViewModelSupport() {
    @Test
    fun aNewFoodTakesTheBarcodeOfTheRoute() {
        val repository = FakeFormRepository()
        val viewModel = newForm(repository, barcode = CODE)

        viewModel.typeRequired()
        viewModel.save()

        assertEquals(CODE, repository.rows.getValue(1).barcode)
    }

    @Test
    fun aTextThatIsNoBarcodeIsLeftOut() {
        assertNull(newForm(FakeFormRepository(), barcode = "123").form.barcode)
    }

    @Test
    fun aTakenBarcodeIsSaidAndNothingIsWritten() {
        val holder = stored(name = "Pain", barcode = CODE)
        val repository = FakeFormRepository(holder)
        val viewModel = newForm(repository, barcode = CODE)
        viewModel.typeRequired()

        viewModel.save()

        assertEquals(holder, viewModel.form.barcodeTaken)
        assertEquals(FormTarget.BARCODE, viewModel.form.attention)
        assertNull(viewModel.form.failure)
        assertEquals(mapOf(1L to holder), repository.rows)
        viewModel.openTaken()
        assertEquals(1L, viewModel.form.opens)
        // Asked again on the way back, as the other food may have changed.
        assertNull(viewModel.form.barcodeTaken)
        viewModel.opened()
        assertNull(viewModel.form.opens)
    }

    @Test
    fun anArchivedHolderOfTheBarcodeIsRestoredThenOpened() {
        val repository = FakeFormRepository(stored(barcode = CODE, archivedAt = Instant.EPOCH))
        val viewModel = newForm(repository, barcode = CODE)
        viewModel.typeRequired()
        viewModel.save()

        viewModel.restoreTaken()
        viewModel.restoreTaken()

        assertEquals(listOf("save null", "restore 1"), repository.writes)
        assertNull(repository.rows.getValue(1).archivedAt)
        assertEquals(1L, viewModel.form.opens)
    }

    @Test
    fun aFailedRestoreKeepsTheOffer() {
        val repository = FakeFormRepository(stored(barcode = CODE, archivedAt = Instant.EPOCH))
        val viewModel = newForm(repository, barcode = CODE)
        viewModel.typeRequired()
        viewModel.save()
        repository.writeFailure = SQLException("disk is full")

        viewModel.restoreTaken()

        assertEquals(FormFailure.OPERATION, viewModel.form.failure)
        assertEquals(
            Instant.EPOCH,
            viewModel.form.barcodeTaken
                ?.archivedAt,
        )
        assertNull(viewModel.form.opens)
    }

    @Test
    fun archivingIsAskedThenDoneOnceAndEndsTheForm() {
        val repository = FakeFormRepository(stored(name = "Riz"))
        val viewModel = formOn(repository)
        viewModel.name("Riz complet")

        viewModel.askToArchive()
        assertTrue(viewModel.form.asksArchive)
        viewModel.confirmArchive()
        viewModel.confirmArchive()

        assertEquals(listOf("archive 1"), repository.writes)
        // The name it is stored with, not the one being typed.
        assertEquals(FormDone.Archived(ArchivedFood(1, "Riz")), viewModel.form.done)
    }

    @Test
    fun aDismissedSheetArchivesNothing() {
        val repository = FakeFormRepository(stored())
        val viewModel = formOn(repository)

        viewModel.askToArchive()
        viewModel.dismissArchive()
        viewModel.confirmArchive()

        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun aFailedArchiveKeepsTheForm() {
        val repository = FakeFormRepository(stored())
        repository.writeFailure = SQLException("disk is full")
        val viewModel = formOn(repository)

        viewModel.askToArchive()
        viewModel.confirmArchive()

        assertEquals(FormFailure.OPERATION, viewModel.form.failure)
        assertFalse(viewModel.form.busy)
        assertNull(viewModel.form.done)
    }

    @Test
    fun aNewFoodAndAnArchivedOneHaveNothingToArchive() {
        assertFalse(newForm(FakeFormRepository()).form.archivable)
        assertFalse(formOn(FakeFormRepository(stored(archivedAt = Instant.EPOCH))).form.archivable)
        assertTrue(formOn(FakeFormRepository(stored())).form.archivable)
    }

    @Test
    fun aFormRestoredAfterTheArchivingDoesNotOfferItAgain() {
        val repository = FakeFormRepository(stored())
        val handle = SavedStateHandle(mapOf("id" to 1L))
        val viewModel = formOn(repository, handle = handle)
        viewModel.askToArchive()
        viewModel.confirmArchive()

        val restored = formOn(repository, handle = handle.copied())

        assertFalse(restored.form.archivable)
    }
}
