package io.github.tbltgr.lowcalc.core.data

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.db.GoalEntity
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.settings
import io.github.tbltgr.lowcalc.core.data.db.updateDaysFromToday
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.goal.Goal
import io.github.tbltgr.lowcalc.core.domain.goal.GoalDraft
import io.github.tbltgr.lowcalc.core.domain.goal.GoalRepository
import io.github.tbltgr.lowcalc.core.domain.goal.GoalSetting
import io.github.tbltgr.lowcalc.core.domain.goal.decreased
import io.github.tbltgr.lowcalc.core.domain.goal.increased
import io.github.tbltgr.lowcalc.core.domain.goal.metrics
import io.github.tbltgr.lowcalc.core.domain.goal.problems
import io.github.tbltgr.lowcalc.core.domain.goal.targetsFor
import io.github.tbltgr.lowcalc.core.domain.text.storedName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

/** A write to an id that no goal has throws. */
internal class RoomGoalRepository(
    private val database: LowCalcDatabase,
    private val today: Today,
    private val clock: Clock,
) : GoalRepository {
    private val dao = database.goalDao()
    private val profiles = database.profileDao()

    override fun goals(): Flow<List<Goal>> = dao.goals().toGoals()

    override fun archivedGoals(): Flow<List<Goal>> = dao.archivedGoals().toGoals()

    override val followedId: Flow<Long?> = profiles.profile().map { it?.followedGoalId }.distinctUntilChanged()

    override suspend fun add(draft: GoalDraft): Long =
        database.withWriteTransaction { dao.insert(draft.toEntity(dao.nextPosition())) }

    override suspend fun rename(
        id: Long,
        name: String,
    ) = change(id) { goal ->
        GoalDraft(name, goal.settings).requireNoProblem()
        goal.copy(name = storedName(name))
    }

    override suspend fun adjust(
        id: Long,
        setting: GoalSetting,
        up: Boolean,
    ) = change(id) { goal ->
        val settings = if (up) goal.settings.increased(setting) else goal.settings.decreased(setting)
        settings?.let {
            goal.copy(adjustment = it.adjustment, proteinPerKg = it.proteinPerKg, fatPerKg = it.fatPerKg)
        }
    }

    override suspend fun follow(id: Long) =
        database.withWriteTransaction {
            val goal = goal(id)
            require(goal.archivedAt == null) { "The goal $id is archived" }
            val body = requireNotNull(profiles.current()?.toBody()) { "No goal can be followed without body data" }
            require(goal.settings.targetsFor(body.metrics()).isFeasible) { "The goal $id cannot be met" }
            profiles.updateFollowedGoal(id)
            dao.updateDaysFromToday(today)
        }

    override suspend fun archive(id: Long) =
        database.withWriteTransaction {
            require(profiles.current()?.followedGoalId != id) { "The followed goal cannot be archived" }
            requireFound(id, dao.archive(id, clock.millis()))
        }

    override suspend fun restore(id: Long) = requireFound(id, dao.restore(id))

    /**
     * Writes what [edit] makes of the goal [id], and the days from today on when it is the followed one, in one
     * transaction. Writes nothing when [edit] returns null.
     */
    private suspend fun change(
        id: Long,
        edit: (GoalEntity) -> GoalEntity?,
    ) = database.withWriteTransaction {
        val profile = profiles.current()
        val followed = profile?.followedGoalId
        // Without the body data, no target of the followed goal can be computed: they are to be repaired first.
        check(followed == null || profile.toBody() != null) { "The body data cannot be read" }
        val edited = edit(goal(id))
        if (edited != null) {
            dao.update(edited)
            if (followed == id) dao.updateDaysFromToday(today)
        }
    }

    private suspend fun goal(id: Long): GoalEntity = requireNotNull(dao.goal(id)) { "No goal has the id $id" }
}

/** The row of this draft, which throws when it has a problem. */
internal fun GoalDraft.toEntity(position: Int): GoalEntity {
    requireNoProblem()
    return GoalEntity(
        id = 0,
        name = storedName(name),
        position = position,
        adjustment = settings.adjustment,
        proteinPerKg = settings.proteinPerKg,
        fatPerKg = settings.fatPerKg,
        archivedAt = null,
    )
}

private fun GoalDraft.requireNoProblem() {
    val problems = problems()
    require(problems.isEmpty()) { "The goal cannot be saved: $problems" }
}

private fun Flow<List<GoalEntity>>.toGoals(): Flow<List<Goal>> =
    map { rows ->
        rows.map { Goal(it.id, it.name, it.settings, it.archivedAt?.let(Instant::ofEpochMilli)) }
    }.distinctUntilChanged()

private fun requireFound(
    id: Long,
    found: Int,
) = require(found == 1) { "No goal has the id $id" }
