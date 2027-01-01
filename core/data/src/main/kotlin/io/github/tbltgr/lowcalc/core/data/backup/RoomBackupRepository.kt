package io.github.tbltgr.lowcalc.core.data.backup

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.backup.Backup
import io.github.tbltgr.lowcalc.core.domain.backup.BackupCheck
import io.github.tbltgr.lowcalc.core.domain.backup.BackupRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock

internal class RoomBackupRepository(
    private val database: LowCalcDatabase,
    private val clock: Clock,
    private val appVersion: String,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupRepository {
    private val dao = database.backupDao()

    override suspend fun export(output: OutputStream) =
        withContext(dispatcher) {
            val file = snapshot()
            val bytes = Json.encodeToString(file).encodeToByteArray()
            // A file that cannot be restored is worse than no file: it is read back before it is written.
            check(bytes.size <= MAX_BACKUP_BYTES) { "The backup would take ${bytes.size} bytes" }
            val readBack = (readBackup(bytes) as? BackupCheck.Valid)?.backup as? ValidBackup
            check(readBack?.file == file) { "The data cannot be written as a backup that could be restored" }
            output.write(bytes)
            output.flush()
        }

    override suspend fun read(input: InputStream): BackupCheck = withContext(dispatcher) { readBackup(input) }

    override suspend fun restore(backup: Backup) {
        require(backup is ValidBackup) { "Only a backup that was read can be restored" }
        val rows = backup.rows
        val caller = currentCoroutineContext()
        // Once started it runs to its end: cancelled at its commit, it would throw with the data replaced.
        withContext(NonCancellable) {
            database.withWriteTransaction {
                // The database is held, so the replacement starts: the last moment to give up.
                caller.ensureActive()
                // A meal keeps its foods from being deleted, and refers to them.
                dao.deleteMeals()
                dao.deleteFoods()
                dao.deleteProfile()
                dao.insertFoods(rows.foods)
                dao.insertMeals(rows.meals)
                dao.insertItems(rows.items)
                dao.insertProfile(rows.profile)
            }
        }
    }

    /** Every table as it is at one moment: one transaction. */
    private suspend fun snapshot(): BackupFile =
        database.withReadTransaction {
            val profile = profileRecord(dao.profile())
            val foods = dao.foods().map { it.toRecord() }
            val items = dao.items().groupBy { it.mealId }
            val meals = dao.meals().map { it.toRecord(items[it.id].orEmpty()) }
            BackupFile(FORMAT, VERSION, appVersion, time(clock.millis()), profile, foods, meals)
        }
}
