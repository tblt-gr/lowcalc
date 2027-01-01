package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.backup.Backup
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.backup.BackupRepository
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock

internal class RoomBackupRepository(
    private val database: LowCalcDatabase,
    private val clock: Clock,
    private val appVersion: String,
) : BackupRepository {
    override suspend fun export(output: OutputStream): Unit = TODO()

    override suspend fun read(input: InputStream): BackupCheck = TODO()

    override suspend fun restore(backup: Backup): Unit = TODO()
}
