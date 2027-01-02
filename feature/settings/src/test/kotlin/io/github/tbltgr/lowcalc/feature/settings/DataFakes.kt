package io.github.tbltgr.lowcalc.feature.settings

import android.net.Uri
import io.github.tbltgr.lowcalc.core.domain.backup.Backup
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.backup.BackupRepository
import io.github.tbltgr.lowcalc.core.domain.backup.BackupSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

internal val PICKED_DOCUMENT: Uri = Uri.parse("content://documents/picked")

internal val WRITTEN: ByteArray = "the backup".toByteArray()

internal class FakeBackup(
    override val summary: BackupSummary,
) : Backup

internal fun summary(
    foods: Int = 12,
    meals: Int = 3,
    createdAt: String = "2027-01-05T09:00:00Z",
) = BackupSummary(Instant.parse(createdAt), foods, meals)

/** Writes [WRITTEN], and judges a file by its words: "recent", "broken", or else a number of foods. */
internal class FakeBackupRepository : BackupRepository {
    var exportFailure: Throwable? = null
    var restoreFailure: Throwable? = null

    /** What is held here goes on once its gate is completed. */
    var exportGate: CompletableDeferred<Unit>? = null
    var readGate: CompletableDeferred<Unit>? = null
    var restoreGate: CompletableDeferred<Unit>? = null

    val restored = mutableListOf<Backup>()
    var exports = 0

    override suspend fun export(output: OutputStream) {
        exports++
        exportGate?.await()
        exportFailure?.let { throw it }
        output.write(WRITTEN)
    }

    override suspend fun read(input: InputStream): BackupCheck {
        val words = input.readBytes().decodeToString()
        readGate?.await()
        return when (words) {
            "recent" -> BackupCheck.TooRecent
            "broken" -> BackupCheck.Invalid
            else -> BackupCheck.Valid(FakeBackup(summary(foods = words.toInt())))
        }
    }

    override suspend fun restore(backup: Backup) {
        restored += backup
        restoreGate?.await()
        restoreFailure?.let { throw it }
    }
}

/** Documents held in memory. Each failure set is what a provider would throw at that moment. */
internal class FakeDocuments : BackupFiles {
    val stored = mutableMapOf<Uri, ByteArray>()
    var openFailure: Throwable? = null
    var noStream = false

    /** The document is emptied, and no stream is given. */
    var emptiesWithoutAStream = false
    var contentBeforeOpenFailure: String? = null
    var readFailure: IOException? = null
    var writeFailure: Throwable? = null
    var closeFailure: Throwable? = null
    var sizeFailure: Throwable? = null
    var deleteFailure: Throwable? = null
    var givesSize = true
    var sizeUnknownAfterOpen = false
    private var triedOpening = false

    /** The provider answers that it did not delete. */
    var keepsDocuments = false

    fun put(
        words: String,
        document: Uri = PICKED_DOCUMENT,
    ) {
        stored[document] = words.toByteArray()
    }

    override fun openToRead(document: Uri): InputStream? {
        openFailure?.let { throw it }
        if (noStream) return null
        val bytes = ByteArrayInputStream(stored.getValue(document))
        return object : InputStream() {
            override fun read(): Int {
                readFailure?.let { throw it }
                return bytes.read()
            }

            override fun close() {
                closeFailure?.let { throw it }
            }
        }
    }

    override fun openToWrite(document: Uri): OutputStream? {
        triedOpening = true
        contentBeforeOpenFailure?.let { stored[document] = it.toByteArray() }
        openFailure?.let { throw it }
        if (emptiesWithoutAStream) stored[document] = ByteArray(0)
        if (noStream || emptiesWithoutAStream) return null
        stored[document] = ByteArray(0)
        return object : OutputStream() {
            private val bytes = ByteArrayOutputStream()

            override fun write(byte: Int) {
                writeFailure?.let { throw it }
                bytes.write(byte)
                stored[document] = bytes.toByteArray()
            }

            override fun close() {
                closeFailure?.let { throw it }
            }
        }
    }

    override fun size(document: Uri): Long? {
        sizeFailure?.let { throw it }
        return if (givesSize && !(sizeUnknownAfterOpen && triedOpening)) stored[document]?.size?.toLong() else null
    }

    override fun delete(document: Uri): Boolean {
        deleteFailure?.let { throw it }
        if (keepsDocuments) return false
        return stored.remove(document) != null
    }
}

/** Everything runs at once, on the test's scheduler. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun TestScope.dataOperations(
    backups: BackupRepository,
    files: BackupFiles,
): DataOperations {
    val dispatcher = UnconfinedTestDispatcher(testScheduler)
    return DataOperations(backups, files, CoroutineScope(dispatcher), dispatcher)
}
