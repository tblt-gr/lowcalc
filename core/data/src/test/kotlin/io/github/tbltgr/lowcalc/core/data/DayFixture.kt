package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.tbltgr.lowcalc.core.data.db.GoalEntity
import io.github.tbltgr.lowcalc.core.data.db.SchemaSlotEntity
import io.github.tbltgr.lowcalc.core.data.di.DataModule
import io.github.tbltgr.lowcalc.core.data.di.DayModule
import io.github.tbltgr.lowcalc.core.domain.day.Day
import io.github.tbltgr.lowcalc.core.domain.day.DayChange
import io.github.tbltgr.lowcalc.core.domain.day.DayMeal
import io.github.tbltgr.lowcalc.core.domain.day.DayRepository
import io.github.tbltgr.lowcalc.core.domain.day.DaySlot
import io.github.tbltgr.lowcalc.core.domain.day.DayTargets
import io.github.tbltgr.lowcalc.core.domain.day.DayUndo
import io.github.tbltgr.lowcalc.core.domain.day.DayView
import io.github.tbltgr.lowcalc.core.domain.day.toDayMeal
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.text.normalizeName
import kotlinx.coroutines.flow.first
import org.junit.rules.ExternalResource
import java.time.LocalDate

internal val DAY_TODAY: LocalDate = LocalDate.of(2027, 1, 5)
internal val DAY_YESTERDAY: LocalDate = DAY_TODAY.minusDays(1)
internal val DAY_TOMORROW: LocalDate = DAY_TODAY.plusDays(1)

internal const val BREAKFAST = "Petit-déjeuner"
internal const val LUNCH = "Déjeuner"
internal const val DINNER = "Dîner"

// The reference data set of docs/calculations.md.
internal val DAY_TARGETS = DayTargets("Sèche", EnergyRule.MAXIMUM, 2075, 130, 245, 65, 29, 5, 50)

/**
 * A day repository over a database file with the one connection of the app, and a today that a test moves. [setUp]
 * gives it a followed goal and a schema of three slots, the first two with a default meal.
 */
internal class DayFixture(
    driver: SQLiteDriver = BundledSQLiteDriver(),
) : ExternalResource() {
    val store = FoodStore(driver, "days.db")
    var today: LocalDate = DAY_TODAY
    val history = DayModule.dayHistory()
    lateinit var writes: DayWrites
        private set
    lateinit var repository: DayRepository
        private set
    val database get() = store.database

    var oats = 0L
    var milk = 0L
    var porridge = 0L
    var soup = 0L

    override fun before() {
        store.open()
        writes = DayWrites(database, store.meals)
        repository = DayModule.dayRepository(database, store.meals, history) { today }
    }

    override fun after() = store.close()

    suspend fun setUp() {
        followGoal()
        // Fibre of 0, and no salt, sugar or free sugar: 0 and unknown must stay apart.
        oats = store.create(draft("Flocons", values = REQUIRED_VALUES + (Nutrient.FIBER to 0.0)))
        milk = store.create(draft("Lait"))
        porridge = store.createMeal("Porridge", oats, milk)
        soup = store.createMeal("Soupe", milk)
        slot(BREAKFAST, 0, porridge)
        slot(LUNCH, 1, soup)
        slot(DINNER, 2, null)
    }

    suspend fun followGoal() {
        DataModule.profileRepository(database).setBody(BodyProfile(80.0, 0.2, 0.15, 1.4))
        val goal = database.goalDao().insert(GoalEntity(0, "Sèche", 0, -0.15, 2.0, 1.0, null))
        database.write("UPDATE profile SET followed_goal_id = $goal")
    }

    suspend fun slot(
        name: String,
        position: Int,
        mealId: Long?,
    ) {
        database.schemaDao().insert(SchemaSlotEntity(0, name, normalizeName(name), position, mealId))
    }

    suspend fun meal(id: Long): DayMeal = requireNotNull(store.meals.meal(id)).toDayMeal()

    suspend fun view(date: LocalDate): DayView = repository.day(date).first()

    suspend fun stored(date: LocalDate): Day = (view(date) as DayView.Stored).day

    suspend fun preview(date: LocalDate): Day = (view(date) as DayView.Preview).day

    /** The names of the slots of a day with those of their meals. */
    suspend fun meals(date: LocalDate): List<Pair<String, String?>> =
        when (val view = view(date)) {
            is DayView.Stored -> view.day
            is DayView.Preview -> view.day
            else -> error("No slots: $view")
        }.slots.map { it.name to it.meal?.name }

    /** Every value of the three tables of the days, without the ids of slots and items. */
    suspend fun tables(): List<List<List<String?>>> =
        listOf(
            database.rows("SELECT * FROM day ORDER BY date"),
            database.rows(
                "SELECT date, name, normalized_name, position, added, meal_name, saved_meal_id FROM day_slot " +
                    "ORDER BY date, position, id",
            ),
            database.rows(
                "SELECT s.date, s.name, i.position, i.name, quantity, base, energy, protein, carbs, fat, fiber, " +
                    "salt, sugar, free_sugar, food_id FROM day_item i JOIN day_slot s ON s.id = i.slot_id " +
                    "ORDER BY s.date, s.position, i.position",
            ),
        )

    fun lastChange(): DayUndo = requireNotNull(repository.lastChange.value) { "No change to undo" }

    suspend fun cleared(
        date: LocalDate,
        slot: String,
    ): DayUndo {
        repository.clear(date, slot)
        return lastChange()
    }

    /** Places a meal as the planner will, with the helpers that it shares with the repository. */
    suspend fun place(
        slot: String,
        mealId: Long,
        vararg dates: LocalDate,
    ): DayUndo {
        val meal = meal(mealId)
        history.write(
            database,
            record = { steps: List<SlotStep> -> history.record(DayChange.PLACED, slot, meal.name, steps) },
        ) {
            dates.map { date ->
                val created = if (writes.isStored(date)) null else writes.create(date, today)
                writes.step(date, slot, created) { before ->
                    val position =
                        before?.slot?.position ?: writes.nextPosition(date, history.takenPosition(date))
                    val placed = DaySlot(before?.slot?.name ?: slot, before?.slot?.added ?: true, meal)
                    writes.write(date, placed, position)
                }
            }
        }
        return lastChange()
    }
}
