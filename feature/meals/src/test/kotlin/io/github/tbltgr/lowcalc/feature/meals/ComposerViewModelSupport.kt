package io.github.tbltgr.lowcalc.feature.meals

import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.food.Food
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The view model of the composer over foods and meals in memory: all it does is done at once. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
internal abstract class ComposerViewModelSupport {
    protected val foods = foodsOf()
    protected val repository = FakeSavedMealRepository(Breakfast)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    protected fun newMeal(handle: SavedStateHandle = SavedStateHandle()) = ComposerViewModel(repository, foods, handle)

    protected fun editing(handle: SavedStateHandle = SavedStateHandle(mapOf("id" to 1L))) =
        ComposerViewModel(repository, foods, handle)

    protected fun held() = CompletableDeferred<Unit>().also { repository.saveGate = it }

    protected val ComposerViewModel.lines get() = state.value.content.lines

    protected val ComposerViewModel.totals get() = state.value.content.totals

    protected val ComposerViewModel.quantities get() = lines.map { it.line.quantity }

    protected fun ComposerViewModel.key(index: Int) = lines[index].line.key

    protected fun ComposerViewModel.add(food: Food) {
        openPicker()
        pick(food)
    }
}
