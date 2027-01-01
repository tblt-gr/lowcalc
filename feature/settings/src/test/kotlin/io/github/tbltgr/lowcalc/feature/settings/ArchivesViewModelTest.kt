package io.github.tbltgr.lowcalc.feature.settings

import android.database.SQLException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val Yaourt = ArchivedItem(ArchivedKind.FOOD, 1, "Yaourt")
private val Porridge = ArchivedItem(ArchivedKind.MEAL, 1, "Porridge")

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ArchivesViewModelTest {
    private val foods = FakeArchivedFoods("Yaourt")
    private val meals = FakeArchivedMeals("Porridge")

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        operations: DataOperations = dataOperations(FakeBackupRepository(), FakeDocuments()),
    ) = ArchivesViewModel(foods, meals, operations).also {
        it.state.launchIn(CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)))
    }

    private val ArchivesViewModel.items get() = (state.value.list as ArchiveList.Read).items

    @Test
    fun theFoodsComeBeforeTheMeals() =
        runTest {
            assertEquals(listOf(Yaourt, Porridge), viewModel().items)
        }

    @Test
    fun anItemRestoredLeavesTheList() =
        runTest {
            val viewModel = viewModel()

            viewModel.restore(Yaourt)
            assertEquals(listOf(1L), foods.restored)
            assertTrue(meals.restored.isEmpty())
            assertEquals(listOf(Porridge), viewModel.items)

            viewModel.restore(Porridge)
            assertEquals(listOf(1L), meals.restored)
            assertTrue(viewModel.items.isEmpty())
        }

    @Test
    fun aFailureIsCountedAndTheItemStays() =
        runTest {
            foods.writeFailure = SQLException("disk is full")
            val viewModel = viewModel()

            viewModel.restore(Yaourt)
            viewModel.restore(Yaourt)

            assertEquals(2, viewModel.state.value.failures)
            assertEquals(listOf(Yaourt, Porridge), viewModel.items)
        }

    @Test
    fun aSuccessTakesTheFailureAway() =
        runTest {
            foods.writeFailure = SQLException("disk is full")
            val viewModel = viewModel()
            viewModel.restore(Yaourt)

            viewModel.restore(Porridge)

            assertEquals(0, viewModel.state.value.failures)
        }

    @Test
    fun aSecondRestoreIsIgnoredWhileTheFirstRuns() =
        runTest {
            foods.restoreGate = CompletableDeferred()
            val viewModel = viewModel()

            viewModel.restore(Yaourt)
            viewModel.restore(Yaourt)
            viewModel.restore(Porridge)

            assertEquals(listOf(1L), foods.restored)
            assertTrue(meals.restored.isEmpty())
        }

    @Test
    fun nothingIsRestoredWhileABackupIs() =
        runTest {
            val backups = FakeBackupRepository().apply { restoreGate = CompletableDeferred() }
            val operations = dataOperations(backups, FakeDocuments().apply { put("12") })
            operations.read(PICKED_DOCUMENT)
            operations.restore()

            viewModel(operations).restore(Yaourt)

            assertTrue(foods.restored.isEmpty())
        }

    @Test
    fun eitherReadThatFailsIsSaidInsteadOfHalfTheArchives() =
        runTest {
            listOf(
                Runnable { foods.readFailure = SQLException("damaged") },
                Runnable { meals.readFailure = SQLException("damaged") },
            ).forEach { breakOne ->
                foods.readFailure = null
                meals.readFailure = null
                breakOne.run()

                assertEquals(ArchiveList.Unreadable, viewModel().state.value.list)
            }
        }

    @Test
    fun bothReadsFailingAreSaidOnce() =
        runTest {
            foods.readFailure = SQLException("damaged")
            meals.readFailure = SQLException("damaged")

            assertEquals(ArchiveList.Unreadable, viewModel().state.value.list)
        }
}
