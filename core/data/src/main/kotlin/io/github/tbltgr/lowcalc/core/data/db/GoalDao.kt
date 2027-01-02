package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Transaction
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

    // Read in two statements: a transaction, so that no write comes between them.
    @Transaction
    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun profileWithGoal(): ProfileWithGoal?

    /** Emits again when the profile or a goal is written. */
    @Transaction
    @Query("SELECT * FROM profile WHERE id = 1")
    fun profileWithGoalChanges(): Flow<ProfileWithGoal?>
}
