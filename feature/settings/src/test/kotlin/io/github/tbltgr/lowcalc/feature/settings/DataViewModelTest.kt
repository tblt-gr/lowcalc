package io.github.tbltgr.lowcalc.feature.settings

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** What is left of a restore when the system kills the app: only what the saved state holds. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DataViewModelTest {
    private val backups = FakeBackupRepository()
    private val documents = FakeDocuments().apply { put("12") }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(saved: SavedStateHandle = SavedStateHandle()) =
        DataViewModel(dataOperations(backups, documents), saved)

    // What the system hands to the next process: the saved values, not the objects.
    private fun SavedStateHandle.afterProcessDeath() = SavedStateHandle(keys().associateWith { get<Any>(it) })

    private val DataViewModel.asked get() = (state.value.step as? DataStep.Confirming)?.backup?.summary

    @Test
    fun theConfirmationIsAskedAgainWithWhatTheFileNowHolds() =
        runTest {
            val saved = SavedStateHandle()
            viewModel(saved).open(PICKED_DOCUMENT)
            documents.put("40")

            val back = viewModel(saved.afterProcessDeath())

            assertEquals(summary(foods = 40), back.asked)
            assertTrue(backups.restored.isEmpty())
        }

    @Test
    fun aReadCutShortIsDoneAgain() =
        runTest {
            val saved = SavedStateHandle()
            backups.readGate = CompletableDeferred()
            viewModel(saved).open(PICKED_DOCUMENT)
            backups.readGate = null

            val back = viewModel(saved.afterProcessDeath())

            assertEquals(summary(), back.asked)
        }

    @Test
    fun aFileThatCanNoLongerBeReadIsSaidToBeUnreadable() =
        runTest {
            val saved = SavedStateHandle()
            viewModel(saved).open(PICKED_DOCUMENT)
            documents.openFailure = SecurityException("the grant is gone")

            val back = viewModel(saved.afterProcessDeath())

            assertEquals(DataStep.Idle, back.state.value.step)
            assertEquals(DataOutcome.UNREADABLE, back.state.value.outcome)
        }

    @Test
    fun aConfirmationAnsweredIsNotAskedAgain() =
        runTest {
            listOf(DataViewModel::confirmRestore, DataViewModel::dismissRestore).forEach { answer ->
                val saved = SavedStateHandle()
                val viewModel = viewModel(saved)
                viewModel.open(PICKED_DOCUMENT)

                answer(viewModel)

                assertEquals(DataState().step, viewModel(saved.afterProcessDeath()).state.value.step)
            }
        }
}
