package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.tbltgr.lowcalc.core.data.db.DayEntity
import io.github.tbltgr.lowcalc.core.data.db.DayItemEntity
import io.github.tbltgr.lowcalc.core.data.db.DaySlotEntity
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.data.db.TargetColumns
import io.github.tbltgr.lowcalc.core.data.di.DataModule
import io.github.tbltgr.lowcalc.core.domain.day.Today
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.goal.GoalDraft
import io.github.tbltgr.lowcalc.core.domain.goal.GoalSettings
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

// The reference data set of docs/calculations.md.
internal val SETUP_BODY = BodyProfile(weightKg = 80.0, bodyFat = 0.2, targetBodyFat = 0.15, activity = 1.4)

/** Too heavy and lean for a deep cut with high ratios: its carbs would be negative. */
internal val SETUP_HEAVY_BODY = BodyProfile(weightKg = 250.0, bodyFat = 0.05, targetBodyFat = 0.05, activity = 1.15)

internal val SETUP_GOALS = listOf(setupGoal("Sèche", -0.13), setupGoal("Maintien", 0.0), setupGoal("Prise", 0.10))

internal val SETUP_SLOTS = listOf("Petit-déjeuner", "Déjeuner", "Dîner")

/** Targets that no goal gives, each column its own, so that every written column shows. */
internal val GOAL_STALE_TARGETS = TargetColumns("Ancien", EnergyRule.RANGE, 1000, 1, 2, 3, 4, 6, 7)

private val GOAL_TABLES = listOf("goal", "profile", "schema_slot", "day", "day_slot", "day_item")

internal fun setupGoal(
    name: String,
    adjustment: Double,
    proteinPerKg: Double = 2.0,
    fatPerKg: Double = 1.0,
) = GoalDraft(name, GoalSettings(adjustment, proteinPerKg, fatPerKg))

/** A today that a test moves, and that counts its readings. */
internal class GoalToday(
    var date: LocalDate = LocalDate.parse("2027-03-10"),
) : Today {
    var reads = 0
    var onRead: () -> Unit = {}

    override fun date(): LocalDate {
        reads++
        onRead()
        return date
    }
}

/** The repositories of the goals, the body data and the setup, over the database as the app opens it. */
internal class GoalStore : ExternalResource() {
    val today = GoalToday()
    lateinit var database: LowCalcDatabase
        private set
    lateinit var goals: RoomGoalRepository
        private set
    lateinit var profile: RoomProfileRepository
        private set
    lateinit var setup: RoomSetupRepository
        private set

    override fun before() {
        database = DataModule.database(RuntimeEnvironment.getApplication())
        goals = RoomGoalRepository(database, today, TestClock())
        profile = RoomProfileRepository(database, today)
        setup = RoomSetupRepository(database, today)
    }

    override fun after() = database.close()

    /** Sets up the three goals, the first followed, and returns their ids in that order. */
    suspend fun setUp(): List<Long> {
        setup.setUp(SETUP_BODY, SETUP_GOALS, 0, SETUP_SLOTS)
        today.reads = 0
        return ids()
    }

    suspend fun ids(): List<Long> = database.rows("SELECT id FROM goal ORDER BY position, id").map { it[0]!!.toLong() }

    /** A day [offset] days from today, with a meal in its one slot. */
    suspend fun storeDay(
        offset: Long,
        targets: TargetColumns = GOAL_STALE_TARGETS,
    ) {
        val date = today.date.plusDays(offset).toString()
        val days = database.dayDao()
        days.insert(DayEntity(date, targets))
        val slot = days.insertSlot(DaySlotEntity(0, date, "Dîner", "diner", 0, false, "Porridge", null))
        days.insertItem(
            DayItemEntity(
                0,
                slot,
                0,
                "Flocons",
                80.0,
                FoodBase.G100,
                370.0,
                13.0,
                60.0,
                7.0,
                0.0,
                null,
                null,
                1.0,
                null,
            ),
        )
    }

    suspend fun targets(offset: Long): TargetColumns? =
        database.dayDao().day(today.date.plusDays(offset).toString())?.targets

    /** Every column of the day [offset] days from today. */
    suspend fun dayRow(offset: Long): List<String?> =
        database.rows("SELECT * FROM day WHERE date = '${today.date.plusDays(offset)}'").single()

    suspend fun meals() =
        database.rows("SELECT * FROM day_slot ORDER BY id") to database.rows("SELECT * FROM day_item ORDER BY id")

    /** Every row of the tables that a goal, a setup or their days touch. */
    suspend fun tables() = GOAL_TABLES.associateWith { database.rows("SELECT * FROM $it ORDER BY rowid") }

    /** Makes each write of [event] fail, such as `UPDATE ON day`, on the rows that [condition] picks. */
    suspend fun refuse(
        event: String,
        condition: String,
    ) = database.write(
        "CREATE TRIGGER refuse BEFORE $event WHEN $condition BEGIN SELECT RAISE(ABORT, 'refused'); END",
    )

    /** Whether another connection is refused the write lock, at once. */
    fun isLocked(): Boolean = isWriteLocked("lowcalc.db")

    /** [action] is refused by a rule of the app, and writes nothing. */
    suspend fun assertRefused(action: suspend () -> Unit) {
        val before = tables()
        val failure = runCatching { action() }.exceptionOrNull()
        assertTrue("$failure", failure is IllegalArgumentException || failure is IllegalStateException)
        assertEquals(before, tables())
    }
}

internal fun isWriteLocked(file: String): Boolean {
    val path = RuntimeEnvironment.getApplication().getDatabasePath(file).path
    val failure =
        BundledSQLiteDriver().open(path).use {
            it.execSQL("PRAGMA busy_timeout = 0")
            runCatching { it.execSQL("BEGIN IMMEDIATE") }.exceptionOrNull()
        }
    return "database is locked" in failure?.message.orEmpty()
}
