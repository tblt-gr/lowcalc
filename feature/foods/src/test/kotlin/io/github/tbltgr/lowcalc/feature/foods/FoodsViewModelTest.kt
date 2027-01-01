package io.github.tbltgr.lowcalc.feature.foods

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

private val Oats = food(1, "Flocons d’avoine")
private val Cream = food(2, "Crème fraîche")

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FoodsViewModelTest {
    private val repository = FakeFoodRepository(Oats, Cream)
    private val handle = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        scope: CoroutineScope,
        saved: SavedStateHandle = handle,
    ) = FoodsViewModel(repository, saved).also { it.state.launchIn(scope) }

    private val FoodsViewModel.shown: List<String>
        get() = (state.value.list as FoodList.Read).foods.map { it.name }

    @Test
    fun theListIsLoadingUntilTheRepositoryAnswers() =
        runTest(UnconfinedTestDispatcher()) {
            repository.gates[""] = CompletableDeferred()
            val viewModel = viewModel(backgroundScope)

            assertEquals(FoodList.Loading, viewModel.state.value.list)
        }

    @Test
    fun theListFollowsTheQuery() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)

            viewModel.search("creme")

            assertEquals("creme", viewModel.state.value.query)
            assertEquals(listOf("Crème fraîche"), viewModel.shown)
        }

    @Test
    fun theAnswerToAnOlderQueryNeverComesAfterANewerOne() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            val slow = CompletableDeferred<Unit>()
            repository.gates["c"] = slow

            viewModel.search("c")
            // Until the answer, what is shown still answers the query before.
            assertEquals("", (viewModel.state.value.list as FoodList.Read).query)
            viewModel.search("flo")
            slow.complete(Unit)

            assertEquals("flo", (viewModel.state.value.list as FoodList.Read).query)
            assertEquals(listOf("Flocons d’avoine"), viewModel.shown)
        }

    @Test
    fun theQuerySurvivesTheDeathOfTheProcess() =
        runTest(UnconfinedTestDispatcher()) {
            viewModel(backgroundScope).search("creme")

            val restored = viewModel(backgroundScope, SavedStateHandle(handle.keys().associateWith { handle[it] }))

            assertEquals("creme", restored.state.value.query)
            assertEquals(listOf("Crème fraîche"), restored.shown)
        }

    @Test
    fun aFailedReadIsSaidAndLoggedAndTheNextQueryReadsAgain() =
        runTest(UnconfinedTestDispatcher()) {
            repository.readFailure = SQLException("damaged")
            val viewModel = viewModel(backgroundScope)
            assertEquals(FoodList.Unreadable, viewModel.state.value.list)
            assertEquals(
                "damaged",
                ShadowLog
                    .getLogsForTag(TAG)
                    .single()
                    .throwable.message,
            )

            repository.readFailure = null
            viewModel.search("flo")

            assertEquals(listOf("Flocons d’avoine"), viewModel.shown)
        }

    @Test
    fun askingToArchiveWritesNothingUntilItIsConfirmed() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)

            viewModel.askToArchive(Oats)
            assertEquals(Oats, viewModel.state.value.toArchive)
            viewModel.dismissArchive()

            assertNull(viewModel.state.value.toArchive)
            assertEquals(emptyList<String>(), repository.writes)
        }

    @Test
    fun confirmingTwiceArchivesOnce() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            viewModel.askToArchive(Oats)

            viewModel.confirmArchive()
            viewModel.confirmArchive()

            assertEquals(listOf("archive 1"), repository.writes)
            assertEquals(
                "Flocons d’avoine",
                viewModel.state.value.archived
                    ?.name,
            )
        }

    @Test
    fun aFailedArchiveIsSaidAndLoggedAndGivesNoMessage() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            repository.writeFailure = SQLException("disk is full")
            viewModel.askToArchive(Oats)

            viewModel.confirmArchive()

            assertEquals(1, viewModel.state.value.failures)
            assertNull(viewModel.state.value.archived)
            assertEquals(
                "disk is full",
                ShadowLog
                    .getLogsForTag(TAG)
                    .single()
                    .throwable.message,
            )
        }

    // A food that a restored backup removed: the repository refuses the unknown id.
    @Test
    fun aFailedUndoIsSaidAndTheNextSuccessClearsIt() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            viewModel.askToArchive(Oats)
            viewModel.confirmArchive()
            repository.writeFailure = IllegalArgumentException("No food has the id 1")

            viewModel.undo(checkNotNull(viewModel.state.value.archived))
            assertEquals(1, viewModel.state.value.failures)

            repository.writeFailure = null
            viewModel.askToArchive(Cream)
            viewModel.confirmArchive()
            assertEquals(0, viewModel.state.value.failures)
        }

    @Test
    fun aWriteThatFailsForAnyReasonIsSaid() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            repository.writeFailure = IllegalStateException("closed database")
            viewModel.askToArchive(Oats)

            viewModel.confirmArchive()

            assertEquals(1, viewModel.state.value.failures)
        }

    @Test
    fun aCancelledWriteIsNoFailure() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            repository.writeFailure = CancellationException("left")
            viewModel.askToArchive(Oats)

            viewModel.confirmArchive()

            assertEquals(0, viewModel.state.value.failures)
        }

    @Test
    fun aFailedReadIsTriedAgainWhenTheScreenComesBack() =
        runTest(UnconfinedTestDispatcher()) {
            repository.readFailure = SQLException("damaged")
            val viewModel = FoodsViewModel(repository, handle)
            viewModel.state.launchIn(backgroundScope).cancel()
            repository.readFailure = null
            advanceTimeBy(6_000)

            viewModel.state.launchIn(backgroundScope)

            assertEquals(listOf("Flocons d’avoine", "Crème fraîche"), viewModel.shown)
        }

    private companion object {
        const val TAG = "FoodsViewModel"
    }

    @Test
    fun theFoodTheSheetAsksAboutSurvivesTheDeathOfTheProcess() =
        runTest(UnconfinedTestDispatcher()) {
            viewModel(backgroundScope).askToArchive(Cream)

            val restored = viewModel(backgroundScope, SavedStateHandle(handle.keys().associateWith { handle[it] }))

            assertEquals(Cream, restored.state.value.toArchive)
            restored.confirmArchive()
            restored.confirmArchive()
            assertEquals(listOf("archive 2"), repository.writes)
        }

    @Test
    fun aFoodGoneMeanwhileClosesTheSheetForGood() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            viewModel.askToArchive(Cream)

            repository.setArchived(Cream.id)

            assertNull(viewModel.state.value.toArchive)
            // Back again: the sheet does not open on its own.
            repository.unarchive(Cream.id)
            assertNull(viewModel.state.value.toArchive)
            viewModel.confirmArchive()
            assertEquals(emptyList<String>(), repository.writes)
        }
}
