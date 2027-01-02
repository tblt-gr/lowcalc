package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase

/** An ingredient of a meal of a day: a copy of its food. A null nutrient is unknown. It goes with its slot. */
@Entity(
    tableName = "day_item",
    foreignKeys = [
        ForeignKey(
            entity = DaySlotEntity::class,
            parentColumns = ["id"],
            childColumns = ["slot_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["food_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("slot_id"), Index("food_id")],
)
internal data class DayItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    @ColumnInfo(name = "slot_id") val slotId: Long,
    val position: Int,
    val name: String,
    val quantity: Double,
    val base: FoodBase,
    val energy: Double?,
    val protein: Double?,
    val carbs: Double?,
    val fat: Double?,
    val fiber: Double?,
    val salt: Double?,
    val sugar: Double?,
    @ColumnInfo(name = "free_sugar") val freeSugar: Double?,
    @ColumnInfo(name = "food_id") val foodId: Long?,
)
