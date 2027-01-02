package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** The times are in milliseconds since 1970. */
@Entity(tableName = "saved_meal")
internal data class SavedMealEntity(
    // AUTOINCREMENT: the id of a removed row is not given again, until the ids reach the limit of a backup.
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    @ColumnInfo(name = "normalized_name") val normalizedName: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
)
