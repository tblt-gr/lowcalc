package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** A slot of a day and the name of its meal, null when it is empty. It goes with its day. */
@Entity(
    tableName = "day_slot",
    foreignKeys = [
        ForeignKey(
            entity = DayEntity::class,
            parentColumns = ["date"],
            childColumns = ["date"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SavedMealEntity::class,
            parentColumns = ["id"],
            childColumns = ["saved_meal_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    // The first index is also that of the date.
    indices = [Index("date", "normalized_name", unique = true), Index("saved_meal_id")],
)
internal data class DaySlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val date: String,
    val name: String,
    @ColumnInfo(name = "normalized_name") val normalizedName: String,
    val position: Int,
    /** Whether the slot did not come from the schema. */
    val added: Boolean,
    @ColumnInfo(name = "meal_name") val mealName: String?,
    @ColumnInfo(name = "saved_meal_id") val savedMealId: Long?,
)
