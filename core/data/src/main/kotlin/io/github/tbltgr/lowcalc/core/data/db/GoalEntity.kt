package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A goal. [archivedAt] is in milliseconds since 1970. */
@Entity(tableName = "goal")
internal data class GoalEntity(
    // AUTOINCREMENT: the id of a removed row is not given again.
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val position: Int,
    val adjustment: Double,
    @ColumnInfo(name = "protein_per_kg") val proteinPerKg: Double,
    @ColumnInfo(name = "fat_per_kg") val fatPerKg: Double,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
)
