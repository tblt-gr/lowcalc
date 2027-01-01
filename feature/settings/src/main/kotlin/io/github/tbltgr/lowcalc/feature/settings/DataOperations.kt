package io.github.tbltgr.lowcalc.feature.settings

import android.net.Uri
import android.util.Log
import io.github.tbltgr.lowcalc.core.designsystem.component.dropPendingUndos
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.backup.BackupRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

private const val TAG = "DataOperations"

/**
 * The export, the restore, the import and the archives: one of them at a time, on the main thread. [scope] is
 * that of no screen, so that what is started runs to its end and its result waits to be seen.
 */
class DataOperations(
    private val backups: BackupRepository,
    private val files: BackupFiles,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher,
) {
    private val current = MutableStateFlow(DataState())
    val state: StateFlow<DataState> = current.asStateFlow()

    fun export(destination: Uri) =
        start(DataStep.Exporting) {
            end(write(destination))
        }

    fun read(source: Uri) =
        start(DataStep.Reading(source)) {
            when (val check = check(source)) {
                is BackupCheck.Valid -> step(DataStep.Confirming(source, check.backup))
                BackupCheck.TooRecent -> end(DataOutcome.TOO_RECENT)
                BackupCheck.Invalid -> end(DataOutcome.UNREADABLE)
            }
        }

    /** Replaces the data by the backup that waits for a confirmation. Without one, does nothing. */
    fun restore() {
        val confirmed = current.value.step as? DataStep.Confirming ?: return
        step(DataStep.Restoring)
        // The lists offer to undo what they did to an id, which may be another's after this. Dropped
        // before, so that no message is tapped while the data is replaced, and after, for those made
        // meanwhile.
        dropPendingUndos()
        scope.launch {
            val restored = attempt("The data cannot be restored") { backups.restore(confirmed.backup) }
            if (restored != null) dropPendingUndos()
            end(if (restored != null) DataOutcome.RESTORED else DataOutcome.RESTORE_FAILED)
        }
    }

    fun dismiss() {
        if (current.value.step is DataStep.Confirming) step(DataStep.Idle)
    }

    /** Says that an export or a restore could not even start. */
    fun fail(outcome: DataOutcome) {
        if (current.value.step == DataStep.Idle) end(outcome)
    }

    /** The outcome has been on screen. */
    fun shown() = current.update { it.copy(seen = true) }

    /** The screen of the data is left: an outcome that was seen is not said again, another one waits. */
    fun left() = current.update { if (it.seen) it.copy(outcome = null) else it }

    /** Runs [restore], that of an archived item, unless something else is under way. */
    fun restoreArchived(restore: suspend () -> Unit) =
        start(DataStep.RestoringArchived) {
            try {
                restore()
            } finally {
                step(DataStep.Idle)
            }
        }

    /**
     * Runs [add], the import of a file, which returns how many foods it added: none leaves nothing to say.
     * False, and [add] is not run, when something else is under way.
     */
    fun import(add: suspend () -> Int): Boolean {
        if (current.value.step != DataStep.Idle) return false
        start(DataStep.Importing) {
            when (val added = attempt("The foods cannot be imported") { add() }) {
                null -> end(DataOutcome.IMPORT_FAILED)
                0 -> step(DataStep.Idle)
                else -> end(DataOutcome.IMPORTED, added)
            }
        }
        return true
    }

    private fun start(
        step: DataStep,
        work: suspend () -> Unit,
    ) {
        if (current.value.step != DataStep.Idle) return
        // Restoring an archived item leaves what was said of the last export or restore.
        current.update { it.copy(step = step, outcome = it.outcome.takeIf { step == DataStep.RestoringArchived }) }
        scope.launch { work() }
    }

    private fun step(step: DataStep) = current.update { it.copy(step = step) }

    private fun end(
        outcome: DataOutcome,
        imported: Int = 0,
    ) = current.update { DataState(DataStep.Idle, outcome, it.outcomes + 1, imported = imported) }

    private suspend fun check(source: Uri): BackupCheck =
        attempt("The picked file cannot be read") {
            withContext(io) { files.openToRead(source)?.use { backups.read(it) } }
        } ?: BackupCheck.Invalid

    private suspend fun write(destination: Uri): DataOutcome {
        // Asked before opening the document, which may empty it even if no stream is returned.
        val held = size(destination)?.let { it > 0 }
        var attempted = false
        var opened = false
        val written =
            attempt("The backup cannot be written") {
                withContext(io) {
                    // Whole before the document is opened, which empties it: data that cannot be
                    // written leaves an earlier backup as it was.
                    val bytes = ByteArrayOutputStream().also { backups.export(it) }.toByteArray()
                    attempted = true
                    val output = files.openToWrite(destination) ?: throw IOException("No stream")
                    opened = true
                    // A close that fails is a failed export.
                    output.use {
                        it.write(bytes)
                        it.flush()
                    }
                }
            }
        return if (written != null) DataOutcome.EXPORTED else discard(destination, attempted, opened, held)
    }

    // Removes a document known to be empty or opened for writing. An uncertain document stays.
    // [held] is null when the provider did not say whether it held anything.
    private suspend fun discard(
        destination: Uri,
        attempted: Boolean,
        opened: Boolean,
        held: Boolean?,
    ): DataOutcome {
        // A provider may empty a document and then fail to give its stream.
        if (!opened && size(destination) != 0L) {
            return if (attempted && held != false) DataOutcome.EXPORT_CONTENT_UNCERTAIN else DataOutcome.EXPORT_FAILED
        }
        val left =
            withContext(io) {
                attempt("The broken file cannot be removed") { files.delete(destination) } != true
            }
        return when (held) {
            false -> {
                if (left) DataOutcome.EXPORT_LEFT_A_FILE else DataOutcome.EXPORT_FAILED
            }

            true -> {
                if (left) DataOutcome.EXPORT_LOST_EARLIER_AND_LEFT_A_FILE else DataOutcome.EXPORT_LOST_EARLIER
            }

            null -> {
                if (left) {
                    DataOutcome.EXPORT_MAY_HAVE_LOST_AND_LEFT_A_FILE
                } else {
                    DataOutcome.EXPORT_MAY_HAVE_LOST
                }
            }
        }
    }

    private suspend fun size(document: Uri): Long? =
        withContext(io) { attempt("The size is unknown") { files.size(document) } }

    // A document is provided by another app, which may throw anything: it is said, not a crash.
    private inline fun <T> attempt(
        failure: String,
        block: () -> T,
    ): T? =
        try {
            block()
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            Log.e(TAG, failure, cause)
            null
        }
}
