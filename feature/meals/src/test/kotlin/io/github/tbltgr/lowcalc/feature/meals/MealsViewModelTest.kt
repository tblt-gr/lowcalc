package io.github.tbltgr.lowcalc.feature.meals

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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

    @Test
    fun archivingHidesTheMealAndOffersToUndo() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()

            viewModel.archive(PORRIDGE)

            assertEquals(listOf("Salade"), viewModel.names)
            assertEquals(PORRIDGE, viewModel.state.value.archived)
        }

    @Test
    fun undoRestoresTheMealOfTheMessageOnly() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            viewModel.archive(PORRIDGE)
            viewModel.archive(SALAD)

            viewModel.undo(SALAD)

            assertEquals(setOf(1L), repository.archivedIds)
            assertEquals(null, viewModel.state.value.archived)
        }

    // The tap reaches the message before it is redrawn with the next meal.
    @Test
    fun undoingAMessageJustReplacedRestoresItsMealAndKeepsTheNewMessage() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            viewModel.archive(PORRIDGE)
            viewModel.archive(SALAD)

            viewModel.undo(PORRIDGE)

            assertEquals(setOf(2L), repository.archivedIds)
            assertEquals(SALAD, viewModel.state.value.archived)
        }

    @Test
    fun aMessageThatGoesLeavesTheMealArchivedAndOnlyClosesItself() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            viewModel.archive(PORRIDGE)

            viewModel.closeUndo(SALAD)
            assertEquals(PORRIDGE, viewModel.state.value.archived)
            viewModel.closeUndo(PORRIDGE)

            assertEquals(null, viewModel.state.value.archived)
            assertEquals(listOf("archive 1"), repository.writes)
        }

    @Test
    fun aFailedArchiveIsSaidAndOffersNoUndo() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            repository.writeFailure = SQLException("disk is full")

            viewModel.archive(PORRIDGE)
            viewModel.archive(PORRIDGE)

            assertEquals(2, viewModel.state.value.failures)
            assertEquals(null, viewModel.state.value.archived)
            assertEquals(listOf("Porridge", "Salade"), viewModel.names)
        }

    // The id of a meal that no longer exists, after a backup was restored for instance.
    @Test
    fun aFailedUndoIsSaidAndTheNextSuccessClearsIt() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            viewModel.archive(PORRIDGE)
            repository.writeFailure = IllegalArgumentException("No meal has the id 1")

            viewModel.undo(PORRIDGE)
            assertEquals(1, viewModel.state.value.failures)
            repository.writeFailure = null
            viewModel.archive(SALAD)

            assertEquals(0, viewModel.state.value.failures)
        }

    // Writes end in the order they were asked: the message is that of the last meal.
    @Test
    fun theMessageOfTwoSlowArchivingsIsThatOfTheSecond() =
        runTest(UnconfinedTestDispatcher()) {
            val slow =
                object : SavedMealRepository by repository {
                    override suspend fun archive(id: Long) {
                        delay(10)
                        repository.archive(id)
                    }
                }
            val viewModel = viewModel(slow)

            viewModel.archive(PORRIDGE)
            viewModel.archive(SALAD)
            advanceTimeBy(100)

            assertEquals(SALAD, viewModel.state.value.archived)
        }

    private fun logged() =
        ShadowLog
            .getLogsForTag("MealsViewModel")
            .first()
            .throwable.message

    private companion object {
        val PORRIDGE = ArchivedMeal(1, "Porridge")
        val SALAD = ArchivedMeal(2, "Salade")
    }
}
