package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Transaction
import androidx.room3.Update
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import kotlinx.coroutines.flow.Flow

/** The profile with the goal that it follows. */
internal data class ProfileWithGoal(
    @Embedded val profile: ProfileEntity,
    @Relation(parentColumns = ["followed_goal_id"], entityColumns = ["id"]) val goal: GoalEntity?,
)

@Dao
internal interface GoalDao {
    @Insert
    suspend fun insert(goal: GoalEntity): Long

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("SELECT * FROM goal WHERE id = :id")
    suspend fun goal(id: Long): GoalEntity?

    @Query("SELECT * FROM goal WHERE archived_at IS NULL ORDER BY position, id")
    fun goals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goal WHERE archived_at IS NOT NULL ORDER BY position, id")
    fun archivedGoals(): Flow<List<GoalEntity>>

    /** After every goal, the archived ones included, as they keep their place. */
    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM goal")
    suspend fun nextPosition(): Int

    /** Returns the number of goals with this id. An archived goal keeps its first archive date. */
    @Query("UPDATE goal SET archived_at = COALESCE(archived_at, :now) WHERE id = :id")
    suspend fun archive(
        id: Long,
        now: Long,
    ): Int

    /** Returns the number of goals with this id. */
    @Query("UPDATE goal SET archived_at = NULL WHERE id = :id")
    suspend fun restore(id: Long): Int

    @Query("DELETE FROM goal")
    suspend fun deleteGoals()

    // Dates are written so that the order of the texts is that of the dates.
    @Query(
        "UPDATE day SET goal_name = :goalName, energy_rule = :energyRule, energy = :energy, protein = :protein, " +
            "carbs = :carbs, fat = :fat, fiber = :fiber, salt = :salt, free_sugar = :freeSugar " +
            "WHERE date >= :firstDate",
    )
    suspend fun updateDayTargets(
        firstDate: String,
        goalName: String,
        energyRule: EnergyRule,
        energy: Int,
        protein: Int,
        carbs: Int,
        fat: Int,
        fiber: Int,
        salt: Int,
        freeSugar: Int,
    )

    // Read in two statements: a transaction, so that no write comes between them.
    @Transaction
    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun profileWithGoal(): ProfileWithGoal?

    /** Emits again when the profile or a goal is written. */
    @Transaction
    @Query("SELECT * FROM profile WHERE id = 1")
    fun profileWithGoalChanges(): Flow<ProfileWithGoal?>
}
