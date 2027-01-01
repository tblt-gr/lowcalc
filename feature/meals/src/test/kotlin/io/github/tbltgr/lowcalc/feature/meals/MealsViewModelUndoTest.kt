package io.github.tbltgr.lowcalc.feature.meals

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import io.github.tbltgr.lowcalc.core.designsystem.component.UndoableItem
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Archiving and its undo. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MealsViewModelUndoTest {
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

    private val MealsViewModel.offered get() = state.value.archived

    private fun MealsViewModel.archivedAndOffered(
        id: Long,
        name: String,
    ): UndoableItem {
        archive(id, name)
        return checkNotNull(offered)
    }

    @Test
    fun archivingHidesTheMealAndOffersToUndo() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()

            viewModel.archive(1, "Porridge")

            assertEquals(listOf("Salade"), viewModel.names)
            assertEquals("Porridge", viewModel.offered?.name)
        }

    @Test
    fun undoRestoresTheMealOfTheMessageOnlyAndAsksToShowIt() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            viewModel.archive(1, "Porridge")
            val salad = viewModel.archivedAndOffered(2, "Salade")

            viewModel.undo(salad)

            assertEquals(setOf(1L), repository.archivedIds)
            assertNull(viewModel.offered)
            assertEquals(2L, viewModel.state.value.revealId)
            viewModel.revealed()
            assertNull(viewModel.state.value.revealId)
        }

    // A meal restored and not found by the search must not move a later list.
    @Test
    fun aSearchForgetsTheMealToShow() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            viewModel.undo(viewModel.archivedAndOffered(1, "Porridge"))

            viewModel.search("sal")

            assertNull(viewModel.state.value.revealId)
        }

    // The tap reaches the message before it is redrawn with the next meal.
    @Test
    fun undoingAMessageJustReplacedRestoresItsMealAndKeepsTheNewMessage() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            val porridge = viewModel.archivedAndOffered(1, "Porridge")
            val salad = viewModel.archivedAndOffered(2, "Salade")

            viewModel.undo(porridge)

            assertEquals(setOf(2L), repository.archivedIds)
            assertSame(salad, viewModel.offered)
        }

    @Test
    fun aMessageThatGoesLeavesTheMealArchivedAndOnlyClosesItself() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            val porridge = viewModel.archivedAndOffered(1, "Porridge")
            val salad = viewModel.archivedAndOffered(2, "Salade")

            viewModel.forget(porridge)
            assertSame(salad, viewModel.offered)
            viewModel.forget(salad)

            assertNull(viewModel.offered)
            assertEquals(listOf("archive 1", "archive 2"), repository.writes)
        }

    @Test
    fun aFailedArchiveIsSaidAndOffersNoUndo() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            repository.writeFailure = SQLException("disk is full")

            viewModel.archive(1, "Porridge")
            viewModel.archive(1, "Porridge")

            assertEquals(2, viewModel.state.value.failures)
            assertNull(viewModel.offered)
            assertEquals(listOf("Porridge", "Salade"), viewModel.names)
        }

    // The id of a meal that no longer exists, after a backup was restored for instance.
    @Test
    fun aFailedUndoIsSaidAndOffersItAgainUntilASuccessClearsIt() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()
            val porridge = viewModel.archivedAndOffered(1, "Porridge")
            repository.writeFailure = IllegalArgumentException("No meal has the id 1")

            viewModel.undo(porridge)

            assertEquals(1, viewModel.state.value.failures)
            assertEquals(1L, viewModel.offered?.id)
            assertNull(viewModel.state.value.revealId)
            repository.writeFailure = null
            viewModel.undo(checkNotNull(viewModel.offered))
            assertEquals(0, viewModel.state.value.failures)
            assertEquals(emptySet<Long>(), repository.archivedIds)
        }

    @Test
    fun aFailedUndoLeavesANewerMessageInPlace() =
        runTest(UnconfinedTestDispatcher()) {
            val failing =
                object : SavedMealRepository by repository {
                    override suspend fun restore(id: Long) {
                        delay(10)
                        throw SQLException("disk is full")
                    }
                }
            val viewModel = viewModel(failing)
            viewModel.undo(viewModel.archivedAndOffered(1, "Porridge"))
            val salad = viewModel.archivedAndOffered(2, "Salade")

            advanceTimeBy(100)

            assertSame(salad, viewModel.offered)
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

            viewModel.archive(1, "Porridge")
            viewModel.archive(2, "Salade")
            advanceTimeBy(100)

            assertEquals("Salade", viewModel.offered?.name)
        }
}
