package io.github.tbltgr.lowcalc.feature.foods

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The death of the process: only what the handle held comes back. */
class FoodScanRestorationTest : FoodScanSupport() {
    @Test
    fun theCameraComesBack() {
        val handle = SavedStateHandle()
        val viewModel = newScanForm(FakeFormRepository(), handle)
        viewModel.name("Riz")
        viewModel.scan.start()

        val back = newScanForm(FakeFormRepository(), handle.copied())

        assertEquals(ScanStep.Camera, back.form.scanStep)
        assertEquals("Riz", back.form.input.name)
    }

    @Test
    fun aLookupUnderWayIsAskedAgainOnce() {
        catalog.gate = CompletableDeferred()
        val handle = SavedStateHandle(mapOf("scan" to true))
        scanFlow(FakeFormRepository(), handle).scan.scanned(ScanResult.Code(SCANNED))
        catalog.asked.clear()
        catalog.gate = null
        catalog.answer = found()

        val back = scanFlow(FakeFormRepository(), handle.copied())

        assertEquals(listOf(SCANNED), catalog.asked)
        assertEquals("Muesli", back.form.input.name)
        assertTrue(back.form.returnsFood)
        back.save()
        assertEquals(FormDone.Saved(1), back.form.done)
    }

    @Test
    fun theSheetOfAnArchivedFoodComesBack() {
        val repository = FakeFormRepository(stored(barcode = SCANNED, archivedAt = Instant.EPOCH))
        val handle = SavedStateHandle()
        newScanForm(repository, handle).read()

        val back = newScanForm(repository, handle.copied())

        assertEquals(1L, (back.form.scanStep as ScanStep.Archived).food.id)
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun whatTheScanBroughtComesBackAndIsNotAskedAgain() {
        catalog.answer = found()
        val handle = SavedStateHandle()
        newScanForm(FakeFormRepository(), handle).read()
        val repository = FakeFormRepository()

        val back = newScanForm(repository, handle.copied())

        assertEquals(listOf(SCANNED), catalog.asked)
        assertEquals("Muesli", back.form.input.name)
        assertNull(back.form.scanStep)
        back.leave()
        assertTrue(back.form.asksLeave)
        back.stay()
        back.save()
        assertEquals(FoodOrigin.OFF, repository.rows.getValue(1).origin)
    }

    @Test
    fun theMessageComesBack() {
        val handle = SavedStateHandle()
        newScanForm(FakeFormRepository(), handle).answer(ScanResult.Refused)

        val back = newScanForm(FakeFormRepository(), handle.copied())

        assertEquals(ScanMessage.CAMERA_REFUSED, back.form.scanMessage)
    }

    @Test
    fun aScanCancelledAfterAFoundProductKeepsTheRestoredForm() {
        catalog.answer = found()
        val handle = SavedStateHandle(mapOf("scan" to true))
        scanFlow(FakeFormRepository(), handle).scan.scanned(ScanResult.Code(SCANNED))
        val back = scanFlow(FakeFormRepository(), handle.copied())

        back.answer(ScanResult.Cancelled)

        assertNull(back.form.done)
    }

    // Still on its first scan, it leaves.
    @Test
    fun aFirstScanCancelledAfterTheDeathOfTheProcessLeaves() {
        val handle = SavedStateHandle(mapOf("scan" to true))
        scanFlow(FakeFormRepository(), handle)
        val back = scanFlow(FakeFormRepository(), handle.copied())

        back.scan.cancel()

        assertEquals(FormDone.Left, back.form.done)
    }

    @Test
    fun aFirstLookupCancelledAfterTheDeathOfTheProcessLeaves() {
        catalog.gate = CompletableDeferred()
        val handle = SavedStateHandle(mapOf("scan" to true))
        scanFlow(FakeFormRepository(), handle).scan.scanned(ScanResult.Code(SCANNED))
        val back = scanFlow(FakeFormRepository(), handle.copied())

        back.scan.cancel()

        assertEquals(FormDone.Left, back.form.done)
    }
}
