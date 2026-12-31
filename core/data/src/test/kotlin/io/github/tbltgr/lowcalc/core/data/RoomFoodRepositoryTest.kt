package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.SQLiteException
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// A distinct value per nutrient, free sugar below sugar.
private val ALL_VALUES = Nutrient.entries.associateWith { it.ordinal + 1.5 } + (Nutrient.FREE_SUGAR to 0.5)

@RunWith(RobolectricTestRunner::class)
class RoomFoodRepositoryTest {
    @get:Rule
    internal val store = FoodStore()
    private val repository get() = store.repository

    @Test
    fun aSavedFoodReadsBackWithEveryValue() =
        runTest {
            val id =
                store.create(
                    draft("Lait", "12345678", ALL_VALUES, FoodBase.ML100, FoodOrigin.OFF),
                )

            val expected =
                Food(
                    id = id,
                    name = "Lait",
                    base = FoodBase.ML100,
                    barcode = "12345678",
                    nutrients = Nutrients(ALL_VALUES),
                    origin = FoodOrigin.OFF,
                    createdAt = FIRST_DAY,
                    updatedAt = FIRST_DAY,
                    archivedAt = null,
                )
            assertEquals(expected, repository.food(id))
            assertEquals(expected, repository.foodByBarcode("12345678"))
            assertEquals(listOf(expected), repository.foods().first())
        }

    @Test
    fun anUnknownValueIsNullAndAZeroIsZero() =
        runTest {
            val values = mapOf(Nutrient.ENERGY to 0.0, Nutrient.SALT to 0.0, Nutrient.FAT to 2.5)

            val id = store.create(draft(values = values, origin = FoodOrigin.IMPORT))

            assertEquals(Nutrients(values), repository.food(id)?.nutrients)
            assertEquals(
                listOf(listOf("0.0", null, null, "2.5", null, "0.0", null, null)),
                store.rows("energy, protein, carbs, fat, fiber, salt, sugar, free_sugar"),
            )
        }

    @Test
    fun theNameIsTrimmedAndStoredNormalised() =
        runTest {
            store.create(draft("  Crème  Brûlée \u00A0"))

            assertEquals(listOf(listOf("Crème  Brûlée", "creme brulee")), store.rows("name, normalized_name"))
        }

    @Test
    fun anUpdateKeepsTheCreationAndArchiveDates() =
        runTest {
            val id = store.create(draft("Flocons", "12345678", ALL_VALUES))
            store.clock.now = SECOND_DAY
            repository.archive(id)
            store.clock.now = THIRD_DAY

            val result = repository.save(id, draft(" Son ", base = FoodBase.PIECE, origin = FoodOrigin.IMPORT))

            assertEquals(SaveFoodResult.Saved(id), result)
            assertEquals(
                Food(
                    id = id,
                    name = "Son",
                    base = FoodBase.PIECE,
                    barcode = null,
                    nutrients = Nutrients(REQUIRED_VALUES),
                    origin = FoodOrigin.IMPORT,
                    createdAt = FIRST_DAY,
                    updatedAt = THIRD_DAY,
                    archivedAt = SECOND_DAY,
                ),
                repository.food(id),
            )
            assertEquals(1, store.rows().size)
        }

    @Test
    fun aDraftWithAProblemIsRefused() =
        runTest {
            val id = store.create(draft())
            val before = store.rows()
            val refused =
                listOf(
                    draft(" "),
                    draft(barcode = "123"),
                    draft(values = REQUIRED_VALUES + (Nutrient.FAT to 101.0)),
                    draft(values = mapOf(Nutrient.SUGAR to 1.0, Nutrient.FREE_SUGAR to 2.0)),
                )

            refused.forEach { draft ->
                listOf(null, id).forEach { target ->
                    val failure = runCatching { repository.save(target, draft) }.exceptionOrNull()
                    assertTrue("$draft: $failure", failure is IllegalArgumentException)
                }
            }
            assertEquals(before, store.rows())
        }

    @Test
    fun aBarcodeIsTakenByAnActiveOrArchivedFood() =
        runTest {
            val id = store.create(draft("Flocons", "12345678"))

            listOf(false, true).forEach { archived ->
                if (archived) repository.archive(id)
                val before = store.rows()

                val result = repository.save(null, draft("Son", "12345678"))

                assertEquals(SaveFoodResult.BarcodeTaken(requireNotNull(repository.food(id))), result)
                assertEquals(before, store.rows())
            }
        }

    @Test
    fun anUpdateCannotTakeTheBarcodeOfAnotherFood() =
        runTest {
            val first = store.create(draft("Flocons", "12345678"))
            val second = store.create(draft("Son", "87654321"))
            val before = store.rows()

            val result = repository.save(second, draft("Semoule", "12345678"))

            assertEquals(SaveFoodResult.BarcodeTaken(requireNotNull(repository.food(first))), result)
            assertEquals(before, store.rows())
        }

    @Test
    fun aFoodKeepsItsOwnBarcode() =
        runTest {
            val id = store.create(draft("Flocons", "12345678"))

            assertEquals(SaveFoodResult.Saved(id), repository.save(id, draft("Son", "12345678")))
            assertEquals("Son", repository.foodByBarcode("12345678")?.name)
        }

    @Test
    fun foodsWithoutBarcodeAreAllAccepted() =
        runTest {
            val first = store.create(draft())
            val second = store.create(draft())

            assertEquals(listOf(first, second), repository.foods().first().map { it.id })
        }

    @Test
    fun anIdIsNeverReused() =
        runTest {
            val removed = store.create(draft())
            store.execute("DELETE FROM food")

            assertTrue(store.create(draft()) > removed)
        }

    @Test
    fun anUnknownIdReadsAsNothing() =
        runTest {
            assertNull(repository.food(42))
            assertNull(repository.foodByBarcode("12345678"))
            assertFalse(repository.isBaseLocked(42))
            assertFalse(repository.isBaseLocked(store.create(draft())))
        }

    @Test
    fun aWriteToAnUnknownIdIsRefused() =
        runTest {
            val writes =
                listOf<suspend () -> Unit>(
                    { repository.save(42, draft()) },
                    { repository.archive(42) },
                    { repository.restore(42) },
                )

            writes.forEach { write ->
                val failure = runCatching { write() }.exceptionOrNull()
                assertTrue("$failure", failure is IllegalArgumentException)
            }
            assertEquals(emptyList<Any>(), store.rows())
        }

    @Test
    fun aFailedWriteLeavesTheTableAsItWas() =
        runTest {
            val active = store.create(draft("Flocons"))
            val archived = store.create(draft("Son"))
            repository.archive(archived)
            val before = store.rows()
            // After the change: the statement has written its row when it fails.
            listOf("INSERT", "UPDATE").forEach {
                store.execute("CREATE TRIGGER refuse_$it AFTER $it ON food BEGIN SELECT RAISE(ABORT, 'refused'); END")
            }
            val writes =
                listOf<suspend () -> Unit>(
                    { repository.save(null, draft("Semoule")) },
                    { repository.save(active, draft("Semoule")) },
                    { repository.archive(active) },
                    { repository.restore(archived) },
                )

            writes.forEach { write ->
                val failure = runCatching { write() }.exceptionOrNull()
                assertTrue("$failure", failure is SQLiteException)
                assertEquals(before, store.rows())
            }
        }
}
