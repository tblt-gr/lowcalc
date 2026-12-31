package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** An ingredient of a saved meal. It goes with its meal, and it keeps its food from being deleted. */
@Entity(
    tableName = "saved_meal_item",
    foreignKeys = [
        ForeignKey(
            entity = SavedMealEntity::class,
            parentColumns = ["id"],
            childColumns = ["meal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["food_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("meal_id"), Index("food_id")],
)
internal data class SavedMealItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "meal_id") val mealId: Long,
    @ColumnInfo(name = "food_id") val foodId: Long,
    val quantity: Double,
    val position: Int,
)
