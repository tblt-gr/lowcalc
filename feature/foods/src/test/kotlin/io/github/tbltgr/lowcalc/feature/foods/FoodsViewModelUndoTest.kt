package io.github.tbltgr.lowcalc.feature.foods

import android.database.SQLException
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val Oats = food(1, "Flocons d’avoine")
private val Cream = food(2, "Crème fraîche")

/** "Annuler" and what follows it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FoodsViewModelUndoTest {
    private val repository = FakeFoodRepository(Oats, Cream)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(scope: CoroutineScope) =
        FoodsViewModel(repository, SavedStateHandle()).also { it.state.launchIn(scope) }

    @Test
    fun aFailedUndoGivesItsMessageBack() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            viewModel.askToArchive(Oats)
            viewModel.confirmArchive()
            val message = checkNotNull(viewModel.state.value.archived)
            repository.writeFailure = SQLException("disk is full")

            viewModel.undo(message)

            val back = checkNotNull(viewModel.state.value.archived)
            assertEquals(Oats.id, back.id)
            // Another message, so that the screen shows it.
            assertNotSame(message, back)
            assertNull(viewModel.state.value.revealId)
        }

    @Test
    fun aFailedUndoLeavesTheNewerMessage() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            viewModel.askToArchive(Oats)
            viewModel.confirmArchive()
            val gate = CompletableDeferred<Unit>()
            repository.restoreGate = gate
            viewModel.undo(checkNotNull(viewModel.state.value.archived))
            viewModel.askToArchive(Cream)
            viewModel.confirmArchive()

            repository.writeFailure = SQLException("disk is full")
            gate.complete(Unit)

            assertEquals(
                Cream.id,
                viewModel.state.value.archived
                    ?.id,
            )
            assertEquals(1, viewModel.state.value.failures)
        }

    @Test
    fun aRestoredFoodIsToBeBroughtIntoViewUntilItIsOrAnotherSearchIsTyped() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)

            fun restoreOats() {
                viewModel.askToArchive(Oats)
                viewModel.confirmArchive()
                viewModel.undo(checkNotNull(viewModel.state.value.archived))
            }
            restoreOats()
            assertEquals(Oats.id, viewModel.state.value.revealId)
            viewModel.revealed()
            assertNull(viewModel.state.value.revealId)

            restoreOats()
            viewModel.search("creme")

            assertNull(viewModel.state.value.revealId)
        }

    @Test
    fun undoRestoresTheFoodOfTheMessageAndAnOldMessageNoLongerClearsTheNewOne() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel(backgroundScope)
            viewModel.askToArchive(Oats)
            viewModel.confirmArchive()
            val first = checkNotNull(viewModel.state.value.archived)
            viewModel.askToArchive(Cream)
            viewModel.confirmArchive()
            val second = checkNotNull(viewModel.state.value.archived)

            viewModel.forget(first)
            assertEquals(second, viewModel.state.value.archived)
            viewModel.undo(second)

            assertNull(viewModel.state.value.archived)
            assertEquals(listOf(Oats.id), repository.archived)
        }
}
