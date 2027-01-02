package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase

/** A null nutrient is unknown. The times are in milliseconds since 1970. */
@Entity(tableName = "food", indices = [Index("barcode", unique = true)])
internal data class FoodEntity(
    // AUTOINCREMENT: the id of a removed row is not given again, until the ids reach the limit of a backup.
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    @ColumnInfo(name = "normalized_name") val normalizedName: String,
    val base: FoodBase,
    val barcode: String?,
    val energy: Double?,
    val protein: Double?,
    val carbs: Double?,
    val fat: Double?,
    val fiber: Double?,
    val salt: Double?,
    val sugar: Double?,
    @ColumnInfo(name = "free_sugar") val freeSugar: Double?,
    val origin: FoodOrigin,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
)
