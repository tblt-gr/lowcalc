package io.github.tbltgr.lowcalc.core.data

import io.github.tbltgr.lowcalc.core.data.db.DayEntity
import io.github.tbltgr.lowcalc.core.data.db.DayItemEntity
import io.github.tbltgr.lowcalc.core.data.db.DaySlotEntity
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.TargetColumns
import io.github.tbltgr.lowcalc.core.data.db.followedTargets
import io.github.tbltgr.lowcalc.core.domain.day.Day
import io.github.tbltgr.lowcalc.core.domain.day.DayItem
import io.github.tbltgr.lowcalc.core.domain.day.DayMeal
import io.github.tbltgr.lowcalc.core.domain.day.DaySlot
import io.github.tbltgr.lowcalc.core.domain.day.DayTargets
import io.github.tbltgr.lowcalc.core.domain.day.newDay
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import io.github.tbltgr.lowcalc.core.domain.schema.SchemaSlot
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import java.time.LocalDate

/**
 * A slot as its rows hold it. [foodsCreatedAt], by food id, and [mealCreatedAt] are those of the foods and of the
 * saved meal that it refers to.
 */
internal data class SlotCopy(
    val slot: DaySlotEntity,
    val items: List<DayItemEntity>,
    val foodsCreatedAt: Map<Long, Long?>,
    val mealCreatedAt: Long?,
) {
    /** What it holds: not the ids of its rows, nor its links, which a deletion or a restore can take away. */
    fun content(): Pair<DaySlotEntity, List<DayItemEntity>> =
        slot.copy(id = 0, savedMealId = null) to items.map { it.copy(id = 0, slotId = 0, foodId = null) }
}

/**
 * What one change did to the slot [slot] of [date], null standing for no slot. [created] holds the slots that the
 * day was stored with, when this change stored it.
 */
internal data class SlotStep(
    val date: LocalDate,
    val slot: String,
    val before: SlotCopy?,
    val after: SlotCopy?,
    val created: List<SlotCopy>?,
)

/** Reads and writes of the days, for the repository and the planner. Each is to be called in a transaction. */
internal class DayWrites(
    database: LowCalcDatabase,
    private val meals: SavedMealRepository,
) {
    private val days = database.dayDao()
    private val schema = database.schemaDao()
    private val goals = database.goalDao()

    suspend fun isStored(date: LocalDate): Boolean = days.day(date.toString()) != null

    suspend fun targets(): TargetColumns? = goals.followedTargets()

    /** The slots of the schema, with their default meals and the foods of those as they are now. */
    suspend fun schema(): List<SchemaSlot> =
        schema.slots().map { SchemaSlot(it.id, it.name, it.defaultMealId?.let { id -> meals.meal(id) }) }

    suspend fun read(date: LocalDate): Day? {
        val day = days.day(date.toString()) ?: return null
        val slots =
            days.slots(day.date).map { slot ->
                val meal =
                    slot.mealName?.let { name ->
                        DayMeal(name, days.items(slot.id).map { it.toDayItem() }, slot.savedMealId)
                    }
                DaySlot(slot.name, slot.added, meal)
            }
        return Day(date, day.targets.toDayTargets(), slots)
    }

    /** Stores the day that [date] starts with, and returns its slots. Without a goal it throws. */
    suspend fun create(
        date: LocalDate,
        today: LocalDate,
    ): List<SlotCopy> {
        val targets = checkNotNull(targets()) { "No goal is followed, so $date cannot be stored" }
        days.insert(DayEntity(date.toString(), targets))
        newDay(date, today, targets.toDayTargets(), schema()).slots.forEachIndexed { position, slot ->
            write(date, slot, position)
        }
        return copies(date)
    }

    suspend fun copies(date: LocalDate): List<SlotCopy> = days.slots(date.toString()).map { copy(it) }

    suspend fun copy(
        date: LocalDate,
        slot: String,
    ): SlotCopy? = row(date, slot)?.let { copy(it) }

    /** Runs [change] on the slot [slot] of the stored day [date], and tells what it did to it. */
    suspend fun step(
        date: LocalDate,
        slot: String,
        created: List<SlotCopy>?,
        change: suspend (before: SlotCopy?) -> Unit,
    ): SlotStep {
        val before = copy(date, slot)
        change(before)
        return SlotStep(date, slot, before, copy(date, slot), created)
    }

    /** The position of a slot added to [date]: after those it has, and after [taken], that of one it may get back. */
    suspend fun nextPosition(
        date: LocalDate,
        taken: Int?,
    ): Int {
        val last = (days.slots(date.toString()).map { it.position } + listOfNotNull(taken)).maxOrNull()
        return if (last == null) 0 else last + 1
    }

    /** Writes [slot] at [position], in place of the slot of that name if the day has one. */
    suspend fun write(
        date: LocalDate,
        slot: DaySlot,
        position: Int,
    ) {
        delete(date, slot.name)
        val meal = slot.meal
        val id =
            days.insertSlot(
                DaySlotEntity(
                    id = 0,
                    date = date.toString(),
                    name = slot.name,
                    normalizedName = normalizeName(slot.name),
                    position = position,
                    added = slot.added,
                    mealName = meal?.name,
                    savedMealId = meal?.savedMealId,
                ),
            )
        meal?.items?.forEachIndexed { index, item -> days.insertItem(item.toEntity(id, index)) }
    }

    /**
     * Makes the slot [slot] of [date] what [copy] holds, or takes it away. A link is kept only to the very food or
     * saved meal of the copy: a restore may have removed it, or given its id to another one.
     */
    suspend fun putBack(
        date: LocalDate,
        slot: String,
        copy: SlotCopy?,
    ) {
        delete(date, slot)
        if (copy == null) return
        val mealId = copy.slot.savedMealId?.takeIf { days.mealCreatedAt(it) == copy.mealCreatedAt }
        val id = days.insertSlot(copy.slot.copy(id = 0, savedMealId = mealId))
        copy.items.forEach { item ->
            val foodId = item.foodId?.takeIf { days.foodCreatedAt(it) == copy.foodsCreatedAt[it] }
            days.insertItem(item.copy(id = 0, slotId = id, foodId = foodId))
        }
    }

    suspend fun delete(date: LocalDate) = days.delete(date.toString())

    suspend fun delete(
        date: LocalDate,
        slot: String,
    ) {
        row(date, slot)?.let { days.deleteSlot(it.id) }
    }

    private suspend fun row(
        date: LocalDate,
        slot: String,
    ): DaySlotEntity? {
        val key = normalizeName(slot)
        return days.slots(date.toString()).find { it.normalizedName == key }
    }

    private suspend fun copy(slot: DaySlotEntity): SlotCopy {
        val items = days.items(slot.id)
        val foods = items.mapNotNull { it.foodId }.associateWith { days.foodCreatedAt(it) }
        return SlotCopy(slot, items, foods, slot.savedMealId?.let { days.mealCreatedAt(it) })
    }
}

internal fun TargetColumns.toDayTargets(): DayTargets =
    DayTargets(goalName, energyRule, energy, protein, carbs, fat, fiber, salt, freeSugar)

private fun DayItem.toEntity(
    slotId: Long,
    position: Int,
) = DayItemEntity(
    id = 0,
    slotId = slotId,
    position = position,
    name = name,
    quantity = quantity,
    base = base,
    energy = nutrients[Nutrient.ENERGY],
    protein = nutrients[Nutrient.PROTEIN],
    carbs = nutrients[Nutrient.CARBS],
    fat = nutrients[Nutrient.FAT],
    fiber = nutrients[Nutrient.FIBER],
    salt = nutrients[Nutrient.SALT],
    sugar = nutrients[Nutrient.SUGAR],
    freeSugar = nutrients[Nutrient.FREE_SUGAR],
    foodId = foodId,
)

private fun DayItemEntity.toDayItem(): DayItem {
    val values =
        mapOf(
            Nutrient.ENERGY to energy,
            Nutrient.PROTEIN to protein,
            Nutrient.CARBS to carbs,
            Nutrient.FAT to fat,
            Nutrient.FIBER to fiber,
            Nutrient.SALT to salt,
            Nutrient.SUGAR to sugar,
            Nutrient.FREE_SUGAR to freeSugar,
        )
    // An unknown value has no entry.
    val known = values.mapNotNull { (nutrient, value) -> value?.let { nutrient to it } }.toMap()
    return DayItem(name, base, quantity, Nutrients(known), foodId)
}
