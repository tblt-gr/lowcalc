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

class FoodFormWritesTest : FoodFormViewModelSupport() {
    @Test
    fun aSaveAskedTwiceWritesOnce() {
        val repository = FakeFormRepository()
        val gate = CompletableDeferred<Unit>()
        repository.writeGate = gate
        val viewModel = newForm(repository)
        viewModel.typeRequired()

        viewModel.save()
        assertTrue(viewModel.form.busy)
        viewModel.save()
        gate.complete(Unit)
        viewModel.save()

        assertEquals(listOf("save null"), repository.writes)
    }

    @Test
    fun aFailedSaveKeepsTheFormAndCanBeAskedAgain() {
        val repository = FakeFormRepository()
        repository.writeFailure = SQLException("disk is full")
        val viewModel = newForm(repository)
        viewModel.typeRequired()
        val typed = viewModel.form.input

        viewModel.save()

        assertEquals(FormFailure.SAVE, viewModel.form.failure)
        assertEquals(1, viewModel.form.failures)
        assertEquals(typed, viewModel.form.input)
        assertFalse(viewModel.form.busy)
        assertNull(viewModel.form.done)
        repository.writeFailure = null
        viewModel.save()
        assertEquals(FormDone.Saved(1), viewModel.form.done)
    }

    @Test
    fun aFoodGoneMeanwhileIsAFailedSave() {
        val repository = FakeFormRepository(stored())
        val viewModel = formOn(repository)
        repository.rows.clear()

        viewModel.save()

        assertEquals(FormFailure.SAVE, viewModel.form.failure)
        assertEquals(emptyMap<Long, Any>(), repository.rows)
    }

    @Test
    fun theFormIsLoadingUntilTheFoodIsReadAndTakesNothingBefore() {
        val repository = FakeFormRepository(stored(name = "Riz"))
        val gate = CompletableDeferred<Unit>()
        repository.readGate = gate
        val viewModel = formOn(repository)

        assertEquals(FormStatus.LOADING, viewModel.form.status)
        viewModel.name("Pain")
        viewModel.save()
        gate.complete(Unit)

        assertEquals("Riz", viewModel.form.input.name)
        assertEquals(emptyList<String>(), repository.writes)
    }

    @Test
    fun leavingDuringLoadRemainsDoneWhenReadFinishes() {
        val repository = FakeFormRepository(stored())
        val gate = CompletableDeferred<Unit>()
        repository.readGate = gate
        val viewModel = formOn(repository)

        viewModel.leave()
        gate.complete(Unit)

        assertEquals(FormDone.Left, viewModel.form.done)
    }

    @Test
    fun aFoodThatIsNotThereOrCannotBeReadIsSaid() {
        assertEquals(FormStatus.GONE, formOn(FakeFormRepository()).form.status)

        val repository = FakeFormRepository(stored())
        repository.readFailure = SQLException("damaged")
        assertEquals(FormStatus.UNREADABLE, formOn(repository).form.status)
    }

    @Test
    fun theBaseOfAFoodUsedByAMealCannotBeChanged() {
        val repository = FakeFormRepository(stored())
        repository.used += 1
        val viewModel = formOn(repository)

        assertTrue(viewModel.form.locked)
        viewModel.base(FoodBase.PIECE)

        assertEquals(FoodBase.G100, viewModel.form.input.base)
    }

    @Test
    fun aMealSavedMeanwhileLocksTheBaseAtTheSave() {
        val repository = FakeFormRepository(stored())
        val viewModel = formOn(repository)
        viewModel.base(FoodBase.PIECE)
        repository.used += 1

        viewModel.save()

        assertTrue(viewModel.form.locked)
        assertEquals(FormTarget.BASE, viewModel.form.attention)
        assertNull(viewModel.form.done)
        assertNull(viewModel.form.failure)
        assertEquals(stored(), repository.rows.getValue(1))
        // What was typed stays as typed, for the copy. Only the stored base can be chosen back.
        assertEquals(FoodBase.PIECE, viewModel.form.input.base)
        viewModel.base(FoodBase.ML100)
        assertEquals(FoodBase.PIECE, viewModel.form.input.base)
        viewModel.base(FoodBase.G100)
        assertEquals(FoodBase.G100, viewModel.form.input.base)
    }

    @Test
    fun theCopyCanChangeItsBaseAndTheOriginalKeepsItsOwn() {
        val original =
            stored(
                barcode = CODE,
                origin = FoodOrigin.OFF,
                values =
                    arrayOf(
                        Nutrient.ENERGY to 0.1 + 0.2,
                        Nutrient.PROTEIN to 13.0,
                        Nutrient.CARBS to 60.0,
                        Nutrient.FAT to 7.0,
                        Nutrient.SUGAR to 0.3,
                        Nutrient.FREE_SUGAR to 0.1 + 0.2,
                    ),
            )
        val repository = FakeFormRepository(original)
        repository.used += 1
        val viewModel = formOn(repository)

        viewModel.copy("Riz (copie)")

        assertNull(viewModel.form.id)
        assertNull(viewModel.form.barcode)
        assertFalse(viewModel.form.locked)
        assertFalse(viewModel.form.archivable)
        assertEquals(emptyList<String>(), repository.writes)
        viewModel.base(FoodBase.PIECE)
        viewModel.save()
        val copy = repository.rows.getValue(2)
        assertEquals("Riz (copie)", copy.name)
        assertEquals(FoodBase.PIECE, copy.base)
        assertEquals(FoodOrigin.MANUAL, copy.origin)
        assertNull(copy.barcode)
        assertNull(copy.archivedAt)
        assertEquals(original.nutrients, copy.nutrients)
        assertEquals(original, repository.rows.getValue(1))
    }

    @Test
    fun whatWasTypedSurvivesTheDeathOfTheProcess() {
        val repository = FakeFormRepository(stored())
        val handle = SavedStateHandle(mapOf("id" to 1L))
        val viewModel = formOn(repository, handle = handle)
        viewModel.typeRequired(name = "Riz long ", protein = "1,50", fat = "")
        viewModel.number(Nutrient.FIBER, "0,")
        viewModel.base(FoodBase.ML100)
        viewModel.freeSugar(FreeSugarKind.VALUE)
        viewModel.number(Nutrient.FREE_SUGAR, ",5")
        viewModel.save()
        viewModel.askToArchive()
        val before = viewModel.form.copy(attention = null)
        // The stored food does not come back over what was typed.
        repository.rows[1] = stored(name = "Autre")

        val restored = formOn(repository, handle = handle.copied())

        assertEquals(before, restored.form)
    }

    @Test
    fun aCopyStaysACopyThroughTheDeathOfTheProcess() {
        val repository = FakeFormRepository(stored())
        val handle = SavedStateHandle(mapOf("id" to 1L))
        formOn(repository, handle = handle).copy("Riz (copie)")

        formOn(repository, handle = handle.copied()).save()

        assertEquals(listOf("save null"), repository.writes)
        assertEquals("Riz", repository.rows.getValue(1).name)
    }

    // Asked on the food, answered once the form is that of its copy.
    @Test
    fun aLockReadAfterTheCopyDoesNotLockIt() {
        val repository = FakeFormRepository(stored())
        repository.used += 1
        val handle = SavedStateHandle(mapOf("id" to 1L))
        formOn(repository, handle = handle)
        val gate = CompletableDeferred<Unit>()
        repository.lockGate = gate
        val restored = formOn(repository, handle = handle.copied())

        restored.copy("Riz (copie)")
        gate.complete(Unit)

        assertFalse(restored.form.locked)
    }

    @Test
    fun aRestoredFormReadsTheLockAndTheBarcodeAgain() {
        val repository = FakeFormRepository(stored(id = 1), stored(id = 2, barcode = CODE))
        val handle = SavedStateHandle(mapOf("id" to 1L))
        formOn(repository, handle = handle)
        val fresh = SavedStateHandle(mapOf("barcode" to CODE))
        val other = FoodFormViewModel(repository, FakeCatalog(), fresh)
        other.typeRequired()
        other.save()
        repository.used += 1

        assertTrue(formOn(repository, handle = handle.copied()).form.locked)
        assertEquals(2L, FoodFormViewModel(repository, FakeCatalog(), fresh.copied()).form.barcodeTaken?.id)
    }
}
