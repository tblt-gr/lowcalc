package io.github.tbltgr.lowcalc.core.data

import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.tbltgr.lowcalc.core.data.db.LowCalcDatabase
import io.github.tbltgr.lowcalc.core.domain.food.FoodDraft
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.FoodRepository
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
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

/** The food repository over an empty database in memory. */
internal class FoodStore : ExternalResource() {
    val clock = TestClock()
    lateinit var database: LowCalcDatabase
        private set
    lateinit var repository: FoodRepository
        private set

    override fun before() {
        database =
            Room
                .inMemoryDatabaseBuilder<LowCalcDatabase>(RuntimeEnvironment.getApplication())
                .setDriver(BundledSQLiteDriver())
                .build()
        repository = RoomFoodRepository(database, clock)
    }

    override fun after() = database.close()

    suspend fun create(draft: FoodDraft): Long = (repository.save(null, draft) as SaveFoodResult.Saved).id

    suspend fun execute(sql: String) = database.useWriterConnection { it.executeSQL(sql) }

    /** Every row of the table, with every column, as SQL sees it. */
    suspend fun rows(columns: String = "*"): List<List<String?>> =
        database.useWriterConnection { connection ->
            connection.usePrepared("SELECT $columns FROM food ORDER BY id") { statement ->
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
}
