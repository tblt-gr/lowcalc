package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.SQLiteException
import io.github.tbltgr.lowcalc.core.data.backup.RoomBackupRepository
import io.github.tbltgr.lowcalc.core.data.backup.bytes
import io.github.tbltgr.lowcalc.core.data.backup.valid
import io.github.tbltgr.lowcalc.core.data.db.DayEntity
import io.github.tbltgr.lowcalc.core.data.db.DayItemEntity
import io.github.tbltgr.lowcalc.core.data.db.DaySlotEntity
import io.github.tbltgr.lowcalc.core.data.db.GoalEntity
import io.github.tbltgr.lowcalc.core.data.db.SchemaSlotEntity
import io.github.tbltgr.lowcalc.core.data.db.TargetColumns
import io.github.tbltgr.lowcalc.core.data.di.DataModule
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.goal.EnergyRule
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val DATE = "2027-01-05"
private const val NEXT_DATE = "2027-01-06"

private val TARGETS = TargetColumns("Sèche", EnergyRule.MAXIMUM, 2075, 130, 245, 65, 29, 5, 50)

private fun slot(
    date: String = DATE,
    name: String = "Dîner",
    savedMealId: Long? = null,
) = DaySlotEntity(0, date, name, "diner", 0, false, "Porridge", savedMealId)

/** Unknown salt and sugar, and no fibre at all. */
private fun item(
    slotId: Long,
    foodId: Long? = null,
) = DayItemEntity(0, slotId, 0, "Flocons", 80.0, FoodBase.G100, 370.0, 13.0, 60.0, 7.0, 0.0, null, null, 1.0, foodId)

/** The tables of the goals, the schema and the days, in the database as the app opens it. */
@RunWith(RobolectricTestRunner::class)
class DayTablesTest {
    private val database = DataModule.database(RuntimeEnvironment.getApplication())
    private val days = database.dayDao()
    private val schema = database.schemaDao()

    @After
    fun close() = database.close()

    @Test
    fun twoSlotsOfOneDayCannotShareANormalisedName() =
        runTest {
            listOf(DATE, NEXT_DATE).forEach { days.insert(DayEntity(it, TARGETS)) }
            days.insertSlot(slot())

            val refused = runCatching { days.insertSlot(slot(name = "DINER")) }.exceptionOrNull()
            days.insertSlot(slot(date = NEXT_DATE))

            assertTrue("$refused", refused is SQLiteException)
            assertEquals(listOf("Dîner"), days.slots(DATE).map { it.name })
            assertEquals(listOf("Dîner"), days.slots(NEXT_DATE).map { it.name })
        }

    @Test
    fun twoSlotsOfTheSchemaCannotShareANormalisedName() =
        runTest {
            schema.insert(SchemaSlotEntity(0, "Dîner", "diner", 0, null))

            val refused =
                runCatching { schema.insert(SchemaSlotEntity(0, "diner", "diner", 1, null)) }.exceptionOrNull()

            assertTrue("$refused", refused is SQLiteException)
            assertEquals(listOf("Dîner"), schema.slots().map { it.name })
        }

    @Test
    fun aDayKeepsAnUnknownNutrientNullAndAZeroZero() =
        runTest {
            days.insert(DayEntity(DATE, TARGETS))
            val slotId = days.insertSlot(slot())
            val itemId = days.insertItem(item(slotId))

            assertEquals(DayEntity(DATE, TARGETS), days.day(DATE))
            assertEquals(listOf(item(slotId).copy(id = itemId)), days.items(slotId))
            assertEquals(
                listOf(listOf("0.0", null, null)),
                database.rows("SELECT fiber, salt, sugar FROM day_item"),
            )
        }

    @Test
    fun deletingAMealOrAFoodLeavesTheCopiesWithoutTheirLink() =
        runTest {
            val foods = DataModule.foodRepository(database)
            val foodId = (foods.save(null, draft()) as SaveFoodResult.Saved).id
            val ingredient = MealIngredient(requireNotNull(foods.food(foodId)), 80.0)
            val mealId =
                DataModule.savedMealRepository(database).save(null, SavedMealDraft("Porridge", listOf(ingredient)))
            val schemaId = schema.insert(SchemaSlotEntity(0, "Dîner", "diner", 0, mealId))
            days.insert(DayEntity(DATE, TARGETS))
            val slotId = days.insertSlot(slot(savedMealId = mealId))
            val itemId = days.insertItem(item(slotId, foodId))

            database.write("DELETE FROM saved_meal")
            database.write("DELETE FROM food")

            assertEquals(listOf(SchemaSlotEntity(schemaId, "Dîner", "diner", 0, null)), schema.slots())
            assertEquals(listOf(slot().copy(id = slotId)), days.slots(DATE))
            assertEquals(listOf(item(slotId).copy(id = itemId)), days.items(slotId))
        }

    @Test
    fun aDayTakesItsSlotsAndTheirItemsAlong() =
        runTest {
            days.insert(DayEntity(DATE, TARGETS))
            days.insertItem(item(days.insertSlot(slot())))

            database.write("DELETE FROM day")

            assertEquals(listOf(listOf("0")), database.rows("SELECT COUNT(*) FROM day_slot"))
            assertEquals(listOf(listOf("0")), database.rows("SELECT COUNT(*) FROM day_item"))
        }

    // A backup holds none of these tables yet.
    @Test
    fun aRestoreKeepsTheCopiesWithoutTheirLinksAndNoFollowedGoal() =
        runTest {
            val foods = DataModule.foodRepository(database)
            val foodId = (foods.save(null, draft()) as SaveFoodResult.Saved).id
            val goalId = database.goalDao().insert(GoalEntity(0, "Sèche", 0, -0.15, 2.0, 1.0, null))
            database.write("INSERT INTO profile (id) VALUES (1)")
            database.write("UPDATE profile SET followed_goal_id = $goalId")
            days.insert(DayEntity(DATE, TARGETS))
            val slotId = days.insertSlot(slot())
            val itemId = days.insertItem(item(slotId, foodId))
            val backups = RoomBackupRepository(database, TestClock(), "1.0.0")
            val bytes = backups.bytes()

            backups.restore(backups.valid(bytes))

            assertEquals(listOf(item(slotId).copy(id = itemId)), days.items(slotId))
            assertEquals(listOf(listOf("1")), database.rows("SELECT COUNT(*) FROM goal"))
            assertEquals(listOf(listOf(null)), database.rows("SELECT followed_goal_id FROM profile"))
        }
}
