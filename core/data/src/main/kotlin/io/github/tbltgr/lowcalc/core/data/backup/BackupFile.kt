package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.serialization.Serializable

internal const val FORMAT = "lowcalc-backup"
internal const val VERSION = 1

/** Far above what a lifetime of foods takes, and small enough to be held in memory. */
internal const val MAX_BACKUP_BYTES = 20 * 1024 * 1024

/**
 * The file, as `docs/backup-format.md` describes it. Every field is written, `null` included, and no field has a
 * default: the reader requires each one. A change to these classes is a new version of the format.
 */
@Serializable
internal data class BackupFile(
    val format: String,
    val version: Int,
    val appVersion: String,
    val createdAt: String,
    val profile: ProfileRecord,
    val foods: List<FoodRecord>,
    val meals: List<MealRecord>,
)

@Serializable
internal data class ProfileRecord(
    val weightKg: Double?,
    val bodyFat: Double?,
    val targetBodyFat: Double?,
    val activity: Double?,
    val themeMode: String,
)

/** An unknown nutrient has no entry in [nutrients]. */
@Serializable
internal data class FoodRecord(
    val id: Long,
    val name: String,
    val base: String,
    val barcode: String?,
    val nutrients: Map<String, Double>,
    val origin: String,
    val createdAt: String,
    val updatedAt: String,
    val archivedAt: String?,
)

@Serializable
internal data class MealRecord(
    val id: Long,
    val name: String,
    val createdAt: String,
    val updatedAt: String,
    val archivedAt: String?,
    val items: List<ItemRecord>,
)

@Serializable
internal data class ItemRecord(
    val foodId: Long,
    val quantity: Double,
)

internal val Nutrient.key: String
    get() =
        when (this) {
            Nutrient.ENERGY -> "energy"
            Nutrient.PROTEIN -> "protein"
            Nutrient.CARBS -> "carbs"
            Nutrient.FAT -> "fat"
            Nutrient.FIBER -> "fiber"
            Nutrient.SALT -> "salt"
            Nutrient.SUGAR -> "sugar"
            Nutrient.FREE_SUGAR -> "freeSugar"
        }
