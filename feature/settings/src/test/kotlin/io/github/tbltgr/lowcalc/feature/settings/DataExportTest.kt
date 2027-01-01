package io.github.tbltgr.lowcalc.feature.settings

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.FileNotFoundException
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class DataExportTest {
    private val backups = FakeBackupRepository()

    // The picker has just created the document: it is empty.
    private val documents = FakeDocuments().apply { put("") }

    private fun export(): DataOutcome? {
        var outcome: DataOutcome? = null
        runTest {
            val operations = dataOperations(backups, documents)
            operations.export(PICKED_DOCUMENT)
            assertEquals(DataStep.Idle, operations.state.value.step)
            outcome = operations.state.value.outcome
        }
        return outcome
    }

    private val left get() = documents.stored[PICKED_DOCUMENT]

    @Test
    fun theBackupIsWrittenAndSaidToBeSaved() {
        assertEquals(DataOutcome.EXPORTED, export())

        assertArrayEquals(WRITTEN, left)
    }

    @Test
    fun aLongerBackupIsReplacedWhole() {
        documents.put("a much longer backup than the new one")

        assertEquals(DataOutcome.EXPORTED, export())

        assertArrayEquals(WRITTEN, left)
    }

    @Test
    fun dataThatCannotBeWrittenLeavesAnEarlierBackupAsItWas() {
        documents.put("an earlier backup")
        backups.exportFailure = IllegalStateException("too large")

        assertEquals(DataOutcome.EXPORT_FAILED, export())

        assertArrayEquals("an earlier backup".toByteArray(), left)
    }

    @Test
    fun dataThatCannotBeWrittenLeavesNoEmptyFile() {
        backups.exportFailure = IllegalStateException("too large")

        assertEquals(DataOutcome.EXPORT_FAILED, export())

        assertNull(left)
    }

    @Test
    fun aDocumentThatCannotBeOpenedIsAFailedExport() {
        listOf(FileNotFoundException("gone"), IOException("offline"), SecurityException("no grant")).forEach {
            documents.put("")
            documents.openFailure = it

            assertEquals(DataOutcome.EXPORT_FAILED, export())
            assertNull(left)
        }
    }

    @Test
    fun aProviderWithoutAStreamIsAFailedExport() {
        documents.noStream = true

        assertEquals(DataOutcome.EXPORT_FAILED, export())

        assertNull(left)
    }

    @Test
    fun aDocumentThatIsNotOpenedKeepsWhatItHolds() {
        documents.put("an earlier backup")
        documents.noStream = true

        assertEquals(DataOutcome.EXPORT_CONTENT_UNCERTAIN, export())

        assertArrayEquals("an earlier backup".toByteArray(), left)
    }

    @Test
    fun aWriteThatFailsRemovesTheBrokenFile() {
        documents.writeFailure = IOException("no space left")

        assertEquals(DataOutcome.EXPORT_FAILED, export())

        assertNull(left)
    }

    @Test
    fun anEarlierBackupThatAFailedWriteEmptiedIsSaidLost() {
        documents.put("an earlier backup")
        documents.writeFailure = IOException("no space left")

        assertEquals(DataOutcome.EXPORT_LOST_EARLIER, export())

        assertNull(left)
    }

    @Test
    fun anEarlierBackupThatAFailedCloseEmptiedIsSaidLost() {
        documents.put("an earlier backup")
        documents.closeFailure = IOException("upload refused")

        assertEquals(DataOutcome.EXPORT_LOST_EARLIER, export())
    }

    @Test
    fun anEarlierBackupLostWithItsBrokenFileLeftSaysBoth() {
        documents.put("an earlier backup")
        documents.writeFailure = IOException("no space left")
        documents.keepsDocuments = true

        assertEquals(DataOutcome.EXPORT_LOST_EARLIER_AND_LEFT_A_FILE, export())
    }

    @Test
    fun aDocumentEmptiedByAnOpeningThatFailsIsSaidLost() {
        documents.put("an earlier backup")
        documents.emptiesWithoutAStream = true

        assertEquals(DataOutcome.EXPORT_LOST_EARLIER, export())
    }

    // Nothing then tells a new file from an earlier backup: what is said holds for both.
    @Test
    fun aFailedWriteOnADocumentOfUnknownSizeSaysAnEarlierBackupMayBeLost() {
        documents.givesSize = false
        documents.writeFailure = IOException("no space left")

        assertEquals(DataOutcome.EXPORT_MAY_HAVE_LOST, export())

        documents.put("")
        documents.keepsDocuments = true
        assertEquals(DataOutcome.EXPORT_MAY_HAVE_LOST_AND_LEFT_A_FILE, export())
    }

    @Test
    fun aCloseThatFailsIsAFailedExport() {
        listOf(IOException("upload refused"), SecurityException("no grant")).forEach {
            documents.put("")
            documents.closeFailure = it

            assertEquals(DataOutcome.EXPORT_FAILED, export())
            assertNull(left)
        }
    }

    @Test
    fun aBrokenFileThatTheProviderKeepsIsSaidToBeLeft() {
        documents.writeFailure = IOException("no space left")
        documents.keepsDocuments = true

        assertEquals(DataOutcome.EXPORT_LEFT_A_FILE, export())
    }

    @Test
    fun aBrokenFileThatCannotBeRemovedIsSaidToBeLeft() {
        documents.writeFailure = IOException("no space left")
        documents.deleteFailure = UnsupportedOperationException("read only")

        assertEquals(DataOutcome.EXPORT_LEFT_A_FILE, export())
    }

    @Test
    fun aProviderThatCannotGiveASizeKeepsTheDocumentItDidNotOpen() {
        documents.put("an earlier backup")
        documents.noStream = true
        documents.sizeFailure = SecurityException("no grant")

        assertEquals(DataOutcome.EXPORT_CONTENT_UNCERTAIN, export())

        assertArrayEquals("an earlier backup".toByteArray(), left)
    }

    @Test
    fun openingMayChangeAFileWithoutReturningAStream() {
        for (throws in listOf(false, true)) {
            for (content in listOf("", "truncated")) {
                documents.put("an earlier backup")
                documents.givesSize = false
                documents.contentBeforeOpenFailure = content
                documents.noStream = !throws
                documents.openFailure = if (throws) IOException("offline") else null

                assertEquals(DataOutcome.EXPORT_CONTENT_UNCERTAIN, export())
                assertArrayEquals(content.toByteArray(), left)
            }
        }
    }

    @Test
    fun openingMayTruncateToANonEmptyFile() {
        documents.put("an earlier backup")
        documents.contentBeforeOpenFailure = "truncated"
        documents.noStream = true

        assertEquals(DataOutcome.EXPORT_CONTENT_UNCERTAIN, export())
        assertArrayEquals("truncated".toByteArray(), left)
    }

    @Test
    fun anInitiallyEmptyFileDoesNotWarnOfAnEarlierBackupWhenOpeningFails() {
        documents.sizeUnknownAfterOpen = true
        documents.noStream = true

        assertEquals(DataOutcome.EXPORT_FAILED, export())
        assertArrayEquals(ByteArray(0), left)
    }

    @Test
    fun generationFailureWithUnknownSizeKeepsTheEarlierFile() {
        documents.put("an earlier backup")
        documents.givesSize = false
        backups.exportFailure = IOException("cannot generate")

        assertEquals(DataOutcome.EXPORT_FAILED, export())
        assertArrayEquals("an earlier backup".toByteArray(), left)
    }

    @Test
    fun aRefusedOpeningKeepsAnIntactEarlierBackupAndWarns() {
        documents.put("an earlier backup")
        documents.openFailure = IOException("refused")

        assertEquals(DataOutcome.EXPORT_CONTENT_UNCERTAIN, export())
        assertArrayEquals("an earlier backup".toByteArray(), left)
    }
}
