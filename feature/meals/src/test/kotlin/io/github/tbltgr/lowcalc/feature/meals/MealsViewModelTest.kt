package io.github.tbltgr.lowcalc.feature.meals

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MealsViewModelTest {
    private val repository = FakeSavedMealRepository(meal(1, "Porridge"), meal(2, "Salade"))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        meals: SavedMealRepository = repository,
        saved: SavedStateHandle = SavedStateHandle(),
    ) = MealsViewModel(meals, saved).also { it.state.launchIn(backgroundScope) }

    private val MealsViewModel.rows get() = (state.value.list as MealList.Loaded).rows

    private val MealsViewModel.names get() = rows.map { it.name }

    /** Answers a search when the test says so, and not before. */
    private class SlowRepository(
        private val repository: FakeSavedMealRepository = FakeSavedMealRepository(),
    ) : SavedMealRepository by repository {
        val answers = mutableMapOf<String, MutableSharedFlow<List<SavedMeal>>>()

        override fun meals(query: String): Flow<List<SavedMeal>> = answers.getOrPut(query) { MutableSharedFlow() }
    }

    @Test
    fun theListIsLoadingUntilTheMealsAreRead() =
        runTest(UnconfinedTestDispatcher()) {
            assertEquals(MealList.Loading, viewModel(SlowRepository()).state.value.list)
        }

    @Test
    fun totalsAreSummedOverTheIngredientsThenRoundedForDisplay() =
        runTest(UnconfinedTestDispatcher()) {
            val half = ingredient(energy = 100.25, protein = 1.25, carbs = 2.25, fat = 0.25)
            val viewModel = viewModel(FakeSavedMealRepository(meal(1, "Porridge", half, half)))

            assertEquals(MealRow(1, "Porridge", 201.0, 3.0, 5.0, 1.0), viewModel.rows.single())
        }

    @Test
    fun aTotalWithNoKnownValueIsUnknownAndAPartialOneSumsWhatIsKnown() =
        runTest(UnconfinedTestDispatcher()) {
            val first = ingredient(energy = null, protein = 10.0, carbs = null, fat = 0.0)
            val second = ingredient(energy = null, protein = null, carbs = null, fat = null)

            val viewModel = viewModel(FakeSavedMealRepository(meal(1, "Porridge", first, second)))

            assertEquals(MealRow(1, "Porridge", null, 10.0, null, 0.0), viewModel.rows.single())
        }

    @Test
    fun aMealThatCannotBeTotalledStaysInTheListWithUnknownTotals() =
        runTest(UnconfinedTestDispatcher()) {
            val broken = meal(1, "Porridge", ingredient(quantity = -1.0))

            val viewModel = viewModel(FakeSavedMealRepository(broken, meal(2, "Salade")))

            assertEquals(MealRow(1, "Porridge", null, null, null, null), viewModel.rows.first())
            assertEquals(100.0, viewModel.rows.last().energy)
        }

    @Test
    fun theSearchGivesTheMealsThatMatch() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()

            viewModel.search("sal")

            assertEquals("sal", viewModel.state.value.query)
            assertEquals(listOf("Salade"), viewModel.names)
        }

    @Test
    fun anOlderSearchThatAnswersLateIsNotShown() =
        runTest(UnconfinedTestDispatcher()) {
            val slow = SlowRepository()
            val viewModel = viewModel(slow)
            slow.answers.getValue("").emit(listOf(meal(1, "Porridge")))
            viewModel.search("p")
            viewModel.search("po")

            slow.answers.getValue("po").emit(listOf(meal(1, "Porridge")))
            slow.answers.getValue("p").emit(emptyList())

            assertEquals("po", (viewModel.state.value.list as MealList.Loaded).query)
            assertEquals(listOf("Porridge"), viewModel.names)
        }

    @Test
    fun theResultsOfTheLastSearchStayUntilTheNextAnswers() =
        runTest(UnconfinedTestDispatcher()) {
            val slow = SlowRepository()
            val viewModel = viewModel(slow)
            slow.answers.getValue("").emit(listOf(meal(1, "Porridge")))

            viewModel.search("p")

            assertEquals("p", viewModel.state.value.query)
            assertEquals("", (viewModel.state.value.list as MealList.Loaded).query)
            assertEquals(listOf("Porridge"), viewModel.names)
        }

    @Test
    fun theSearchIsRestoredAfterTheProcessDied() =
        runTest(UnconfinedTestDispatcher()) {
            val saved = SavedStateHandle()
            viewModel(saved = saved).search("sal")

            // What the system keeps of the handle, and gives to the next process.
            val restored = SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) })
            val viewModel = viewModel(saved = restored)

            assertEquals("sal", viewModel.state.value.query)
            assertEquals(listOf("Salade"), viewModel.names)
        }

    @Test
    fun aFailedReadIsSaidAndLoggedAndTheNextSearchReadsAgain() =
        runTest(UnconfinedTestDispatcher()) {
            repository.readFailure = SQLException("damaged database")
            val viewModel = viewModel()
            assertEquals(MealList.Unreadable, viewModel.state.value.list)
            assertEquals("damaged database", logged())

            repository.readFailure = null
            viewModel.search("sal")

            assertEquals(listOf("Salade"), viewModel.names)
        }

    @Test
    fun aFailedReadIsTriedAgainWhenTheScreenComesBack() =
        runTest(UnconfinedTestDispatcher()) {
            repository.readFailure = SQLException("damaged database")
            val viewModel = MealsViewModel(repository, SavedStateHandle())
            val first = viewModel.state.launchIn(backgroundScope)
            first.cancel()
            repository.readFailure = null
            advanceTimeBy(6_000)

            viewModel.state.launchIn(backgroundScope)

            assertEquals(listOf("Porridge", "Salade"), viewModel.names)
        }

    private fun logged() =
        ShadowLog
            .getLogsForTag("MealsViewModel")
            .first()
            .throwable.message
}
