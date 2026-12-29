package io.github.tbltgr.lowcalc.core.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** The single row of the profile. The body values are null until the user enters them. */
@Entity(tableName = "profile")
internal data class ProfileEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "weight_kg") val weightKg: Double?,
    @ColumnInfo(name = "body_fat") val bodyFat: Double?,
    @ColumnInfo(name = "target_body_fat") val targetBodyFat: Double?,
    val activity: Double?,
    @ColumnInfo(name = "theme_mode", defaultValue = "SYSTEM") val themeMode: String,
)
