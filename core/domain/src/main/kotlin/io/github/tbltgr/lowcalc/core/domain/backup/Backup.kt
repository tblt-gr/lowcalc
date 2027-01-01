package io.github.tbltgr.lowcalc.core.domain.backup

import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

/** What a backup holds, shown before it replaces the data. */
data class BackupSummary(
    val createdAt: Instant,
    val foodCount: Int,
    val mealCount: Int,
)

/** A file read and found valid. */
interface Backup {
    val summary: BackupSummary
}

sealed interface BackupCheck {
    data class Valid(
        val backup: Backup,
    ) : BackupCheck

    /** Written in a later version of the format. */
    data object TooRecent : BackupCheck

    data object Invalid : BackupCheck
}

/** The profile, the foods and the saved meals as one file. None of these functions closes its stream. */
interface BackupRepository {
    /**
     * Writes the data as it is at one moment. Throws when the whole file could not be written, and writes nothing
     * when the file it would write could not be read back.
     */
    suspend fun export(output: OutputStream)

    /** Writes nothing. A stream that fails gives [BackupCheck.Invalid]. */
    suspend fun read(input: InputStream): BackupCheck

    /**
     * Replaces the profile, the foods and the saved meals by those of [backup], which [read] returned, all or
     * nothing: a failure, or the death of the process, leaves them as they were. The replacement starts once no
     * other write holds the data. A coroutine cancelled before that, while it waits included, changes nothing and
     * throws. From then on a cancellation no longer stops it: it runs to its end, and the function returns.
     */
    suspend fun restore(backup: Backup)
}
