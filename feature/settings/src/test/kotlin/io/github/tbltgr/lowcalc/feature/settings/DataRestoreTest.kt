package io.github.tbltgr.lowcalc.feature.settings

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.FileNotFoundException
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class DataRestoreTest {
    private val backups = FakeBackupRepository()
    private val documents = FakeDocuments().apply { put("12") }

    private val DataOperations.step get() = state.value.step
    private val DataOperations.outcome get() = state.value.outcome

    @Test
    fun aValidFileAsksBeforeAnythingIsReplaced() =
        runTest {
            val operations = dataOperations(backups, documents)

            operations.read(PICKED_DOCUMENT)

            val asked = operations.step as DataStep.Confirming
            assertEquals(summary(), asked.backup.summary)
            assertTrue(backups.restored.isEmpty())
        }

    @Test
    fun confirmedTheBackupThatWasReadReplacesTheData() =
        runTest {
            val operations = dataOperations(backups, documents)
            operations.read(PICKED_DOCUMENT)
            val asked = operations.step as DataStep.Confirming

            operations.restore()

            assertEquals(listOf(asked.backup), backups.restored)
            assertEquals(DataStep.Idle, operations.step)
            assertEquals(DataOutcome.RESTORED, operations.outcome)
        }

    @Test
    fun nothingIsRestoredWithoutAConfirmationAsked() =
        runTest {
            val operations = dataOperations(backups, documents)

            operations.restore()

            assertTrue(backups.restored.isEmpty())
            assertEquals(DataState(), operations.state.value)
        }

    @Test
    fun aDismissedConfirmationRestoresNothingAndSaysNothing() =
        runTest {
            val operations = dataOperations(backups, documents)
            operations.read(PICKED_DOCUMENT)

            operations.dismiss()
            operations.restore()

            assertTrue(backups.restored.isEmpty())
            assertEquals(DataState(), operations.state.value)
        }

    @Test
    fun confirmingTwiceRestoresOnce() =
        runTest {
            backups.restoreGate = CompletableDeferred()
            val operations = dataOperations(backups, documents)
            operations.read(PICKED_DOCUMENT)

            operations.restore()
            operations.restore()

            assertEquals(DataStep.Restoring, operations.step)
            assertEquals(1, backups.restored.size)
        }

    @Test
    fun aFailedRestoreIsSaid() =
        runTest {
            backups.restoreFailure = IllegalStateException("disk is full")
            val operations = dataOperations(backups, documents)
            operations.read(PICKED_DOCUMENT)

            operations.restore()

            assertEquals(DataStep.Idle, operations.step)
            assertEquals(DataOutcome.RESTORE_FAILED, operations.outcome)
        }

    @Test
    fun aFileFromALaterVersionIsSaidToBeSo() =
        runTest {
            documents.put("recent")
            val operations = dataOperations(backups, documents)

            operations.read(PICKED_DOCUMENT)

            assertEquals(DataStep.Idle, operations.step)
            assertEquals(DataOutcome.TOO_RECENT, operations.outcome)
        }

    @Test
    fun aFileThatIsNotABackupIsUnreadable() = assertUnreadable { documents.put("broken") }

    @Test
    fun aDocumentThatCannotBeOpenedIsUnreadable() {
        listOf(FileNotFoundException("gone"), IOException("offline"), SecurityException("no grant")).forEach {
            assertUnreadable { documents.openFailure = it }
        }
    }

    @Test
    fun aProviderWithoutAStreamIsUnreadable() = assertUnreadable { documents.noStream = true }

    @Test
    fun aReadThatFailsIsUnreadable() = assertUnreadable { documents.readFailure = IOException("offline") }

    @Test
    fun aCloseThatFailsIsUnreadable() = assertUnreadable { documents.closeFailure = IOException("offline") }

    private fun assertUnreadable(arrange: () -> Unit) =
        runTest {
            arrange()
            val operations = dataOperations(backups, documents)

            operations.read(PICKED_DOCUMENT)

            assertEquals(DataStep.Idle, operations.step)
            assertEquals(DataOutcome.UNREADABLE, operations.outcome)
        }

    @Test
    fun nothingElseStartsWhileAFileIsRead() =
        runTest {
            backups.readGate = CompletableDeferred()
            val operations = dataOperations(backups, documents)
            operations.read(PICKED_DOCUMENT)

            assertNothingStarts(operations)
            assertEquals(DataStep.Reading(PICKED_DOCUMENT), operations.step)
        }

    @Test
    fun nothingElseStartsWhileTheBackupIsWritten() =
        runTest {
            backups.exportGate = CompletableDeferred()
            val operations = dataOperations(backups, documents)
            operations.export(PICKED_DOCUMENT)

            assertNothingStarts(operations)
            assertEquals(DataStep.Exporting, operations.step)
            assertEquals(1, backups.exports)
        }

    @Test
    fun nothingElseStartsWhileAnArchivedItemIsRestored() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val operations = dataOperations(backups, documents)
            operations.restoreArchived { gate.await() }

            assertNothingStarts(operations)
            assertEquals(DataStep.RestoringArchived, operations.step)

            gate.complete(Unit)
            assertEquals(DataStep.Idle, operations.step)
        }

    private fun assertNothingStarts(operations: DataOperations) {
        val before = operations.step
        var ran = false

        operations.export(PICKED_DOCUMENT)
        operations.read(PICKED_DOCUMENT)
        operations.restoreArchived { ran = true }

        assertEquals(before, operations.step)
        assertTrue(!ran)
        assertTrue(backups.restored.isEmpty())
    }

    @Test
    fun theSameOutcomeTwiceIsCountedTwice() =
        runTest {
            documents.put("broken")
            val operations = dataOperations(backups, documents)

            operations.read(PICKED_DOCUMENT)
            operations.read(PICKED_DOCUMENT)

            assertEquals(2, operations.state.value.outcomes)
        }

    @Test
    fun aNewOperationTakesTheLastMessageAway() =
        runTest {
            documents.put("broken")
            val operations = dataOperations(backups, documents)
            operations.read(PICKED_DOCUMENT)
            documents.put("12")

            operations.read(PICKED_DOCUMENT)

            assertEquals(null, operations.outcome)
        }
}
