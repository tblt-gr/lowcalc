package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** A slot of the meal schema, with the meal that a new day takes, if any. */
@Entity(
    tableName = "schema_slot",
    foreignKeys = [
        ForeignKey(
            entity = SavedMealEntity::class,
            parentColumns = ["id"],
            childColumns = ["default_meal_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("normalized_name", unique = true), Index("default_meal_id")],
)
internal data class SchemaSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    @ColumnInfo(name = "normalized_name") val normalizedName: String,
    val position: Int,
    @ColumnInfo(name = "default_meal_id") val defaultMealId: Long?,
)
