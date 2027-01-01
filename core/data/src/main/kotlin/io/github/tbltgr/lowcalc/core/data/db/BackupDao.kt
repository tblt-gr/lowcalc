package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

/** Reads and replaces every row of the tables that a backup covers. */
@Dao
internal interface BackupDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun profile(): ProfileEntity?

    @Query("SELECT * FROM food ORDER BY id")
    suspend fun foods(): List<FoodEntity>

    @Query("SELECT * FROM saved_meal ORDER BY id")
    suspend fun meals(): List<SavedMealEntity>

    @Query("SELECT * FROM saved_meal_item ORDER BY meal_id, position, id")
    suspend fun items(): List<SavedMealItemEntity>

    /** The ingredients go with their meals. */
    @Query("DELETE FROM saved_meal")
    suspend fun deleteMeals()

    @Query("DELETE FROM food")
    suspend fun deleteFoods()

    @Query("DELETE FROM profile")
    suspend fun deleteProfile()

    @Insert
    suspend fun insertFoods(foods: List<FoodEntity>)

    @Insert
    suspend fun insertMeals(meals: List<SavedMealEntity>)

    @Insert
    suspend fun insertItems(items: List<SavedMealItemEntity>)

    @Insert
    suspend fun insertProfile(profile: ProfileEntity)
}
