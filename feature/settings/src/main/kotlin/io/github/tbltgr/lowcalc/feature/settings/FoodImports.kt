package io.github.tbltgr.lowcalc.feature.settings

import android.net.Uri
import android.util.Log
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.CsvRow
import io.github.tbltgr.lowcalc.core.domain.importing.FoodImporter
import io.github.tbltgr.lowcalc.core.domain.importing.ImportPlan
import io.github.tbltgr.lowcalc.core.domain.importing.MAX_CSV_BYTES
import io.github.tbltgr.lowcalc.core.domain.importing.parseFoodCsv
import io.github.tbltgr.lowcalc.core.domain.importing.planImport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

private const val TAG = "FoodImports"

/** The picked file, against the foods of the app. What takes time runs on [dispatcher], off the main thread. */
class FoodImports(
    private val files: BackupFiles,
    private val foods: FoodRepository,
    private val importer: FoodImporter,
    val dispatcher: CoroutineDispatcher,
) {
    suspend fun read(document: Uri): CsvResult =
        withContext(dispatcher) {
            try {
                // One byte more than a file can have is enough to refuse it.
                files.openToRead(document)?.use { parseFoodCsv(it.readUpTo(MAX_CSV_BYTES + 1)) }
                    ?: CsvResult.Unreadable
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                // A document is provided by another app, which may throw anything.
                Log.e(TAG, "The picked file cannot be read", cause)
                CsvResult.Unreadable
            }
        }

    /** Every food, the archived ones too. */
    fun existing(): Flow<List<Food>> =
        combine(foods.foods(), foods.archivedFoods()) { active, archived -> active + archived }

    /** The plan against the foods as they are now. */
    suspend fun plan(rows: List<CsvRow>): ImportPlan = withContext(dispatcher) { planImport(rows, existing().first()) }

    suspend fun add(drafts: List<FoodDraft>) = withContext(dispatcher) { importer.import(drafts) }
}

private fun InputStream.readUpTo(limit: Int): ByteArray {
    val bytes = ByteArrayOutputStream()
    val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
    while (bytes.size() < limit) {
        val count = read(chunk, 0, minOf(chunk.size, limit - bytes.size()))
        if (count < 0) break
        bytes.write(chunk, 0, count)
    }
    return bytes.toByteArray()
}
