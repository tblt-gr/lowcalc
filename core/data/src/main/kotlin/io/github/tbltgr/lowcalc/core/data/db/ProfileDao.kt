package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

/** Each write updates only its own columns, so that writes cannot overwrite each other. */
@Dao
internal interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun profile(): Flow<ProfileEntity?>

    /** The row as it is now, for a transaction that writes after reading it. */
    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun current(): ProfileEntity?

    /** For a row that exists. */
    @Query("UPDATE profile SET followed_goal_id = :goalId WHERE id = 1")
    suspend fun updateFollowedGoal(goalId: Long)

    @Transaction
    suspend fun setThemeMode(themeMode: String) {
        insertDefault()
        updateThemeMode(themeMode)
    }

    @Transaction
    suspend fun setBody(
        weightKg: Double,
        bodyFat: Double,
        targetBodyFat: Double,
        activity: Double,
    ) {
        insertDefault()
        updateBody(weightKg, bodyFat, targetBodyFat, activity)
    }

    @Query("INSERT OR IGNORE INTO profile (id) VALUES (1)")
    suspend fun insertDefault()

    @Query("UPDATE profile SET theme_mode = :themeMode WHERE id = 1")
    suspend fun updateThemeMode(themeMode: String)

    @Query(
        "UPDATE profile SET weight_kg = :weightKg, body_fat = :bodyFat, " +
            "target_body_fat = :targetBodyFat, activity = :activity WHERE id = 1",
    )
    suspend fun updateBody(
        weightKg: Double,
        bodyFat: Double,
        targetBodyFat: Double,
        activity: Double,
    )
}
