package io.github.tbltgr.lowcalc.core.data.importing

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.RoomFoodRepository
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.importing.FoodImporter
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.Clock

/** Writes each food as [RoomFoodRepository.save] does, all of them in one transaction. */
internal class RoomFoodImporter(
    private val database: LowCalcDatabase,
    clock: Clock,
) : FoodImporter {
    private val foods = RoomFoodRepository(database, clock)

    override suspend fun import(drafts: List<FoodDraft>) {
        val caller = currentCoroutineContext()
        // Once started it runs to its end: cancelled at its commit, it would throw with the foods added.
        withContext(NonCancellable) {
            database.withWriteTransaction {
                // The database is held, so the import starts: the last moment to give up.
                caller.ensureActive()
                drafts.forEach { draft ->
                    val result = foods.save(null, draft)
                    // A refusal is a value: thrown, it rolls back what was already written.
                    check(result is SaveFoodResult.Saved) { "A food cannot be imported: $result" }
                }
            }
        }
    }
}
