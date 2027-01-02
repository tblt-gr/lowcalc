package io.github.tbltgr.lowcalc.core.data

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.SchemaSlotEntity
import io.github.tbltgr.lowcalc.core.data.db.updateDaysFromToday
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.goal.GoalDraft
import io.github.tbltgr.lowcalc.core.domain.goal.metrics
import io.github.tbltgr.lowcalc.core.domain.goal.targetsFor
import io.github.tbltgr.lowcalc.core.domain.schema.slotNameProblem
import io.github.tbltgr.lowcalc.core.domain.settings.SetupRepository
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import io.github.tbltgr.lowcalc.core.domain.text.storedName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class RoomSetupRepository(
    private val database: LowCalcDatabase,
    private val today: Today,
) : SetupRepository {
    private val profiles = database.profileDao()
    private val goalDao = database.goalDao()
    private val schemaDao = database.schemaDao()

    override val isDone: Flow<Boolean> = profiles.profile().map { it?.followedGoalId != null }.distinctUntilChanged()

    override suspend fun setUp(
        body: BodyProfile,
        goals: List<GoalDraft>,
        followed: Int,
        slots: List<String>,
    ) {
        val goalRows = goals.mapIndexed { position, draft -> draft.toEntity(position) }
        val slotRows = slots.toSlotRows()
        require(followed in goals.indices) { "No goal is at the index $followed" }
        require(goals[followed].settings.targetsFor(body.metrics()).isFeasible) { "The followed goal cannot be met" }
        database.withWriteTransaction {
            check(profiles.current()?.followedGoalId == null) { "The setup is already done" }
            // A restore leaves goals and slots, as no backup holds them yet: theirs make way for these.
            goalDao.deleteGoals()
            schemaDao.deleteSlots()
            profiles.setBody(body.weightKg, body.bodyFat, body.targetBodyFat, body.activity)
            val ids = goalRows.map { goalDao.insert(it) }
            slotRows.forEach { schemaDao.insert(it) }
            profiles.updateFollowedGoal(ids[followed])
            // A goal is followed from now on, and days may be stored already: a restore keeps them.
            goalDao.updateDaysFromToday(today)
        }
    }
}

/** The slots of a new schema, in this order. Throws when a name is not valid. */
private fun List<String>.toSlotRows(): List<SchemaSlotEntity> {
    val names = map(::storedName)
    return names.mapIndexed { position, name ->
        val problem = slotNameProblem(name, names.take(position))
        require(problem == null) { "The slot \"$name\" cannot be saved: $problem" }
        SchemaSlotEntity(0, name, normalizeName(name), position, defaultMealId = null)
    }
}
