package io.github.tbltgr.lowcalc.core.data

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealRepository
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

internal val FIRST_DAY: Instant = Instant.parse("2027-01-01T08:00:00Z")
internal val SECOND_DAY: Instant = Instant.parse("2027-01-02T08:00:00Z")
internal val THIRD_DAY: Instant = Instant.parse("2027-01-03T08:00:00Z")

internal val REQUIRED_VALUES =
    mapOf(
        Nutrient.ENERGY to 370.0,
        Nutrient.PROTEIN to 13.0,
        Nutrient.CARBS to 60.0,
        Nutrient.FAT to 7.0,
    )

internal fun draft(
    name: String = "Flocons",
    barcode: String? = null,
    values: Map<Nutrient, Double> = REQUIRED_VALUES,
    base: FoodBase = FoodBase.G100,
    origin: FoodOrigin = FoodOrigin.MANUAL,
) = FoodDraft(name, base, barcode, Nutrients(values), origin)

internal class TestClock(
    var now: Instant = FIRST_DAY,
) : Clock() {
    override fun instant(): Instant = now

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this
}

/** The repositories of foods and meals over an empty database, in memory unless a [file] is named. */
internal class FoodStore(
    private val driver: SQLiteDriver = BundledSQLiteDriver(),
    private val file: String? = null,
) : ExternalResource() {
    val clock = TestClock()
    lateinit var database: LowCalcDatabase
        private set
    lateinit var repository: FoodRepository
        private set
    lateinit var meals: SavedMealRepository
        private set

    override fun before() {
        val context = RuntimeEnvironment.getApplication()
        val builder =
            if (file == null) {
                Room.inMemoryDatabaseBuilder<LowCalcDatabase>(context)
            } else {
                // One connection, as in the app.
                Room.databaseBuilder<LowCalcDatabase>(context, file).setSingleConnectionPool()
            }
        database = builder.setDriver(driver).build()
        repository = RoomFoodRepository(database, clock)
        meals = RoomSavedMealRepository(database, clock)
    }

    override fun after() = database.close()

    /** For a store that is not a rule of the test. */
    fun open() = before()

    fun close() = after()

    suspend fun create(draft: FoodDraft): Long = (repository.save(null, draft) as SaveFoodResult.Saved).id

    /** A meal ingredient of the stored food [foodId]. */
    suspend fun ingredient(
        foodId: Long,
        quantity: Double = 100.0,
    ) = MealIngredient(requireNotNull(repository.food(foodId)), quantity)

    suspend fun createMeal(
        name: String,
        vararg foodIds: Long,
    ): Long = meals.save(null, SavedMealDraft(name, foodIds.map { ingredient(it) }))

    suspend fun execute(sql: String) = database.useWriterConnection { it.executeSQL(sql) }

    /** Every row of the table, with every column, as SQL sees it. */
    suspend fun rows(
        columns: String = "*",
        table: String = "food",
    ): List<List<String?>> =
        database.useWriterConnection { connection ->
            connection.usePrepared("SELECT $columns FROM $table ORDER BY id") { statement ->
                buildList {
                    while (statement.step()) {
                        add(
                            List(statement.getColumnCount()) {
                                if (statement.isNull(it)) null else statement.getText(it)
                            },
                        )
                    }
                }
            }
        }

    /** Every row of the two tables of the meals. */
    suspend fun mealRows() = rows(table = "saved_meal") to rows(table = "saved_meal_item")
}
