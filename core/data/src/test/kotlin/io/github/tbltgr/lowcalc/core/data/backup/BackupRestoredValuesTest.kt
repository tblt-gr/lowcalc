package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant

/**
 * The restored data against literal values: a reader and a writer that mistake one field for another, alike, would
 * pass every comparison of a file with another.
 */
@RunWith(RobolectricTestRunner::class)
class BackupRestoredValuesTest {
    @get:Rule
    internal val store = FoodStore()

    private suspend fun restoreFull() = store.backups.restore(store.backups.valid(resource("v0.2.0-full.json")))

    private fun at(time: String) = Instant.parse(time)

    /** In an order written here, whatever that of [Nutrient]. Null for an unknown value. */
    private fun values(
        energy: Double?,
        protein: Double?,
        carbs: Double?,
        fat: Double?,
        fiber: Double?,
        salt: Double?,
        sugar: Double?,
        freeSugar: Double?,
    ) = Nutrients(
        listOf(
            Nutrient.ENERGY to energy,
            Nutrient.PROTEIN to protein,
            Nutrient.CARBS to carbs,
            Nutrient.FAT to fat,
            Nutrient.FIBER to fiber,
            Nutrient.SALT to salt,
            Nutrient.SUGAR to sugar,
            Nutrient.FREE_SUGAR to freeSugar,
        ).mapNotNull { (nutrient, value) -> value?.let { nutrient to it } }.toMap(),
    )

    @Test
    fun eachFoodHasItsOwnValuesInEachField() =
        runTest {
            restoreFull()

            assertEquals(
                Food(
                    id = 1,
                    name = "Flocons d’avoine complets",
                    base = FoodBase.G100,
                    barcode = "2000000000008",
                    nutrients = values(370.0, 13.0, 60.0, 7.0, 10.0, 0.0, 1.1, 0.0),
                    origin = FoodOrigin.MANUAL,
                    createdAt = at("2027-01-01T08:00:00Z"),
                    updatedAt = at("2027-01-01T08:00:00Z"),
                    archivedAt = null,
                ),
                store.repository.food(1),
            )
            assertEquals(
                Food(
                    id = 2,
                    name = "Jus d’orange pressé",
                    base = FoodBase.ML100,
                    barcode = "20000004",
                    nutrients = values(45.0, 0.7, 10.4, 0.2, 0.2, null, 8.4, 8.4),
                    origin = FoodOrigin.OFF,
                    createdAt = at("2027-01-01T08:15:30.250Z"),
                    updatedAt = at("2027-01-02T07:00:00Z"),
                    archivedAt = null,
                ),
                store.repository.food(2),
            )
            assertEquals(
                Food(
                    id = 11,
                    name = "Yaourt d’autrefois",
                    base = FoodBase.G100,
                    barcode = "3000000000007",
                    nutrients = values(60.0, 4.0, 5.0, 3.0, null, null, 5.0, 3.0),
                    origin = FoodOrigin.OFF,
                    createdAt = at("2027-01-01T08:00:00Z"),
                    updatedAt = at("2027-01-04T08:00:00Z"),
                    archivedAt = at("2027-01-04T08:30:00Z"),
                ),
                store.repository.food(11),
            )
            assertEquals(at("2027-01-03T10:00:00Z"), store.repository.food(6)?.updatedAt)
            assertEquals(at("2027-01-03T11:00:00Z"), store.repository.food(6)?.archivedAt)
            assertEquals(at("2026-12-31T21:00:00.001Z"), store.repository.food(3)?.updatedAt)
        }

    @Test
    fun eachMealAndIngredientHasItsOwnValuesInEachColumn() =
        runTest {
            restoreFull()

            fun ms(time: String) = at(time).toEpochMilli().toString()
            val breakfast = "Petit-déjeuner d’été"
            assertEquals(
                listOf(
                    listOf(
                        "1",
                        "Porridge du matin",
                        "porridge du matin",
                        ms("2027-01-02T10:00:00Z"),
                        ms("2027-01-02T10:00:00Z"),
                        null,
                    ),
                    listOf(
                        "4",
                        breakfast,
                        "petit-dejeuner d'ete",
                        ms("2027-01-02T11:00:00Z"),
                        ms("2027-01-04T09:00:00.999Z"),
                        ms("2027-01-04T09:30:00Z"),
                    ),
                ),
                store.rows("id, name, normalized_name, created_at, updated_at, archived_at", "saved_meal"),
            )
            assertEquals(
                listOf(
                    listOf("1", "1", "80.0", "0"),
                    listOf("1", "2", "200.0", "1"),
                    listOf("1", "1", "30.5", "2"),
                    listOf("4", "11", "125.0", "0"),
                    listOf("4", "9", "4.94065645841247e-324", "1"),
                    listOf("4", "8", "100000.0", "2"),
                    listOf("4", "3", "2.0", "3"),
                ),
                store.rows("meal_id, food_id, quantity, position", "saved_meal_item"),
            )
        }
}
