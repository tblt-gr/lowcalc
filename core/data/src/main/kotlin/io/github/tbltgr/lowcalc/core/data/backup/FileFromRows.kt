package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.db.FoodEntity
import io.github.tbltgr.lowcalc.core.data.db.ProfileEntity
import io.github.tbltgr.lowcalc.core.data.db.SavedMealEntity
import io.github.tbltgr.lowcalc.core.data.db.SavedMealItemEntity
import io.github.tbltgr.lowcalc.core.data.toFood
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import java.time.Instant

/** The profile as the app reads it: a value that it would not show is not written, as no file may hold it. */
internal fun profileRecord(row: ProfileEntity?): ProfileRecord {
    val body = row?.body()
    val theme = ThemeMode.entries.find { it.name == row?.themeMode } ?: ThemeMode.SYSTEM
    return ProfileRecord(body?.weightKg, body?.bodyFat, body?.targetBodyFat, body?.activity, theme.name)
}

private fun ProfileEntity.body(): BodyProfile? {
    if (weightKg == null || bodyFat == null || targetBodyFat == null || activity == null) return null
    return try {
        BodyProfile(weightKg, bodyFat, targetBodyFat, activity)
    } catch (_: IllegalArgumentException) {
        null
    }
}

internal fun FoodEntity.toRecord(): FoodRecord =
    FoodRecord(
        id = id,
        name = name,
        base = base.name,
        barcode = barcode,
        nutrients = toFood().nutrients.values.mapKeys { it.key.key },
        origin = origin.name,
        createdAt = time(createdAt),
        updatedAt = time(updatedAt),
        archivedAt = archivedAt?.let(::time),
    )

/** [items] are those of this meal, in their order. */
internal fun SavedMealEntity.toRecord(items: List<SavedMealItemEntity>): MealRecord =
    MealRecord(
        id = id,
        name = name,
        createdAt = time(createdAt),
        updatedAt = time(updatedAt),
        archivedAt = archivedAt?.let(::time),
        items = items.map { ItemRecord(it.foodId, it.quantity) },
    )

/** A time as the file writes it, to the millisecond, as the database holds it. */
internal fun time(millis: Long): String = Instant.ofEpochMilli(millis).toString()
