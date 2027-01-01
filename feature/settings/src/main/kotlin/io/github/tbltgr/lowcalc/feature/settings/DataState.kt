package io.github.tbltgr.lowcalc.feature.settings

import android.net.Uri
import io.github.tbltgr.lowcalc.core.domain.backup.Backup

/** What is done to the data now. One thing at a time. */
sealed interface DataStep {
    data object Idle : DataStep

    data object Exporting : DataStep

    data class Reading(
        val document: Uri,
    ) : DataStep

    /** [backup], read in [document], waits for the user to confirm that it replaces the data. */
    data class Confirming(
        val document: Uri,
        val backup: Backup,
    ) : DataStep

    data object Restoring : DataStep

    data object RestoringArchived : DataStep

    /** The foods of a file are checked against those of the app, then added. */
    data object Importing : DataStep
}

/** How the last export, restore or import ended. */
enum class DataOutcome {
    EXPORTED,
    EXPORT_FAILED,

    /** Opening failed after the provider may have modified an existing backup. */
    EXPORT_CONTENT_UNCERTAIN,

    /** The export failed and left a file that could not be removed. */
    EXPORT_LEFT_A_FILE,

    /** The export failed and emptied an earlier backup, which is lost. */
    EXPORT_LOST_EARLIER,
    EXPORT_LOST_EARLIER_AND_LEFT_A_FILE,

    /** As above, when the provider did not say whether the document held anything. */
    EXPORT_MAY_HAVE_LOST,
    EXPORT_MAY_HAVE_LOST_AND_LEFT_A_FILE,
    TOO_RECENT,
    UNREADABLE,
    RESTORED,
    RESTORE_FAILED,
    IMPORTED,
    IMPORT_FAILED,
}

data class DataState(
    val step: DataStep = DataStep.Idle,
    val outcome: DataOutcome? = null,
    /** Counts the outcomes, so that the same one said twice is announced twice. */
    val outcomes: Int = 0,
    /** Whether [outcome] has been on screen. */
    val seen: Boolean = false,
    /** How many foods the import added, for [DataOutcome.IMPORTED]. */
    val imported: Int = 0,
)
