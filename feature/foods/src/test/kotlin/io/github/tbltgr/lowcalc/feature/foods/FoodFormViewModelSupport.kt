package io.github.tbltgr.lowcalc.feature.foods

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A form on a repository in memory, its writes done at once. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
abstract class FoodFormViewModelSupport {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    internal fun newForm(
        repository: FakeFormRepository,
        barcode: String? = null,
    ) = FoodFormViewModel(repository, FakeCatalog(), SavedStateHandle(mapOf("barcode" to barcode)))

    internal fun formOn(
        repository: FakeFormRepository,
        id: Long = 1,
        handle: SavedStateHandle = SavedStateHandle(mapOf("id" to id)),
    ) = FoodFormViewModel(repository, FakeCatalog(), handle)

    /** As after the death of the process: a new view model on what the handle held. */
    internal fun SavedStateHandle.copied() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

    /** Name, energy and macros: what a food typed by hand cannot be saved without. */
    internal fun FoodFormViewModel.typeRequired(
        name: String = "Riz",
        energy: String = "362",
        protein: String = "13",
        carbs: String = "60",
        fat: String = "7",
    ) {
        name(name)
        number(Nutrient.ENERGY, energy)
        number(Nutrient.PROTEIN, protein)
        number(Nutrient.CARBS, carbs)
        number(Nutrient.FAT, fat)
    }

    internal val FoodFormViewModel.form: FoodFormState get() = state.value
}
