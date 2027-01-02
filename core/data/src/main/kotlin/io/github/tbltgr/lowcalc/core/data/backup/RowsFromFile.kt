package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.db.FoodEntity
import io.github.tbltgr.lowcalc.core.data.db.ProfileEntity
import io.github.tbltgr.lowcalc.core.data.db.SavedMealEntity
import io.github.tbltgr.lowcalc.core.data.db.SavedMealItemEntity
import io.github.tbltgr.lowcalc.core.data.toFood
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodProblem
import io.github.tbltgr.lowcalc.core.domain.food.problems
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.problems
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import java.time.DateTimeException
import java.time.Instant

/** The highest whole number that every JSON reader keeps exact: no id goes above it. */
internal const val MAX_ID = (1L shl 53) - 1

/** What a restore writes. */
internal class BackupRows(
    val profile: ProfileEntity,
    val foods: List<FoodEntity>,
    val meals: List<SavedMealEntity>,
    val items: List<SavedMealItemEntity>,
)

/**
 * The rows of this file. Throws [IllegalArgumentException] for a value that the app could not have written: one
 * such row would make the lists fail for good, so a file is judged whole before anything is written.
 */
internal fun BackupFile.toRows(): BackupRows {
    require(format == FORMAT) { "Not a backup of this app" }
    require(appVersion.isWellFormed())
    millis(createdAt)
    requireIds(foods.map { it.id })
    requireIds(meals.map { it.id })
    val barcodes = foods.mapNotNull { it.barcode }
    require(barcodes.size == barcodes.toSet().size) { "A barcode comes twice" }
    val foodRows = foods.map { it.toEntity() }
    val foodsById = foodRows.associate { it.id to it.toFood() }
    return BackupRows(
        profile = profile.toEntity(),
        foods = foodRows,
        meals = meals.map { it.toEntity() },
        items = meals.flatMap { it.toItems(foodsById) },
    )
}

private fun ProfileRecord.toEntity(): ProfileEntity {
    // The app writes the four body values together, within the bounds of the domain.
    if (weightKg != null && bodyFat != null && targetBodyFat != null && activity != null) {
        BodyProfile(weightKg, bodyFat, targetBodyFat, activity)
    } else {
        require(listOf(weightKg, bodyFat, targetBodyFat, activity).all { it == null }) { "Partial body data" }
    }
    // A file of version 1 holds no goal, so none is followed.
    val theme = ThemeMode.valueOf(themeMode).name
    return ProfileEntity(1, weightKg, bodyFat, targetBodyFat, activity, theme, followedGoalId = null)
}

private fun FoodRecord.toEntity(): FoodEntity {
    requireName(name)
    val foodBase = FoodBase.valueOf(base)
    val foodOrigin = FoodOrigin.valueOf(origin)
    val values = Nutrient.entries.mapNotNull { nutrient -> nutrients[nutrient.key]?.let { nutrient to it } }.toMap()
    require(values.size == nutrients.size) { "Unknown nutrient" }
    // An imported food may lack values: it is incomplete, and stays so.
    val problems = FoodDraft(name, foodBase, barcode, Nutrients(values), foodOrigin).problems()
    require(problems.all { it is FoodProblem.Missing }) { "Food $id: $problems" }
    return FoodEntity(
        id = id,
        name = name,
        normalizedName = normalizeName(name),
        base = foodBase,
        barcode = barcode,
        energy = values[Nutrient.ENERGY],
        protein = values[Nutrient.PROTEIN],
        carbs = values[Nutrient.CARBS],
        fat = values[Nutrient.FAT],
        fiber = values[Nutrient.FIBER],
        salt = values[Nutrient.SALT],
        sugar = values[Nutrient.SUGAR],
        freeSugar = values[Nutrient.FREE_SUGAR],
        origin = foodOrigin,
        createdAt = millis(createdAt),
        updatedAt = millis(updatedAt),
        archivedAt = archivedAt?.let(::millis),
    )
}

private fun MealRecord.toEntity(): SavedMealEntity {
    // Before the name is worked on: a hostile one is as long as the file.
    requireName(name)
    return SavedMealEntity(
        id = id,
        name = name,
        normalizedName = normalizeName(name),
        createdAt = millis(createdAt),
        updatedAt = millis(updatedAt),
        archivedAt = archivedAt?.let(::millis),
    )
}

private fun MealRecord.toItems(foods: Map<Long, Food>): List<SavedMealItemEntity> {
    val ingredients = items.map { MealIngredient(requireNotNull(foods[it.foodId]) { "No food" }, it.quantity) }
    val problems = SavedMealDraft(name, ingredients).problems()
    require(problems.isEmpty()) { "Meal $id: $problems" }
    // 0 lets the database choose the id: nothing refers to an ingredient.
    return items.mapIndexed { position, item -> SavedMealItemEntity(0, id, item.foodId, item.quantity, position) }
}

private fun requireIds(ids: List<Long>) =
    require(ids.all { it in 1..MAX_ID } && ids.size == ids.toSet().size) { "An id is out of range or comes twice" }

/**
 * A name that the database keeps as it is: it drops a leading U+FEFF, swaps the bytes after a leading U+FFFE,
 * and changes U+FFFE, U+FFFF and a lone surrogate. Whether it is blank, the problems of its owner say.
 */
private fun requireName(name: String) =
    require(
        name.length <= MAX_NAME_LENGTH &&
            !name.startsWith('\uFEFF') &&
            name.none { it == '\uFFFE' || it == '\uFFFF' } &&
            name.isWellFormed(),
    ) { "A name that cannot be stored, or too long" }

/** Whether no half of a character, a lone surrogate, is in this text. */
private fun String.isWellFormed(): Boolean =
    codePoints().noneMatch {
        it in
            Char.MIN_SURROGATE.code..Char.MAX_SURROGATE.code
    }

/** The milliseconds since 1970 of a time. Only the text that the app writes for them is read. */
private fun millis(time: String): Long {
    val millis =
        try {
            Instant.parse(time).toEpochMilli()
        } catch (e: DateTimeException) {
            throw IllegalArgumentException("Not a time: $time", e)
        } catch (e: ArithmeticException) {
            throw IllegalArgumentException("Too far in time: $time", e)
        }
    require(Instant.ofEpochMilli(millis).toString() == time) { "Not a time as it is written: $time" }
    return millis
}
