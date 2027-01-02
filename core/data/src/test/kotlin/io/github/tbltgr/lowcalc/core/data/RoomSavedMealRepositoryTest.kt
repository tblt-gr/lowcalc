package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.SQLiteException
import io.github.tbltgr.lowcalc.core.domain.meal.MAX_QUANTITY
import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RoomSavedMealRepositoryTest {
    @get:Rule
    internal val store = FoodStore()
    private val foods get() = store.repository
    private val meals get() = store.meals

    private suspend fun porridge(): Pair<Long, Long> {
        val oats = store.create(draft("Flocons"))
        val milk = store.create(draft("Lait"))
        return oats to milk
    }

    @Test
    fun aSavedMealReadsBackWithItsFoodsInTheirOrder() =
        runTest {
            val (oats, milk) = porridge()
            // The same food twice, at both ends.
            val ingredients =
                listOf(store.ingredient(milk, 200.0), store.ingredient(oats, 40.5), store.ingredient(milk, 30.0))

            val id = meals.save(null, SavedMealDraft("  Porridge du matin ", ingredients))

            val expected = SavedMeal(id, "Porridge du matin", ingredients, archivedAt = null)
            assertEquals(expected, meals.meal(id))
            assertEquals(listOf(expected), meals.meals().first())
            assertEquals(
                listOf(listOf("porridge du matin", "${FIRST_DAY.toEpochMilli()}", "${FIRST_DAY.toEpochMilli()}")),
                store.rows("normalized_name, created_at, updated_at", "saved_meal"),
            )
        }

    @Test
    fun theIngredientsFollowTheirPositions() =
        runTest {
            val (oats, milk) = porridge()
            val id = store.createMeal("Porridge", oats, milk, oats)

            // The other way round than the order of their rows.
            store.execute("UPDATE saved_meal_item SET position = 2 - position")
            store.execute("UPDATE saved_meal_item SET quantity = 1 + position")

            val read = requireNotNull(meals.meal(id)).ingredients
            assertEquals(listOf(1.0, 2.0, 3.0), read.map { it.quantity })
            assertEquals(listOf(oats, milk, oats), read.map { it.food.id })
            assertEquals(
                read,
                meals
                    .meals()
                    .first()
                    .single()
                    .ingredients,
            )
        }

    @Test
    fun aSaveReplacesTheIngredientsAndKeepsTheCreationAndArchiveDates() =
        runTest {
            val (oats, milk) = porridge()
            val id = store.createMeal("Porridge", oats, milk)
            val other = store.createMeal("Bol", oats)
            store.clock.now = SECOND_DAY
            meals.archive(id)
            store.clock.now = THIRD_DAY
            val ingredients = listOf(store.ingredient(milk, 250.0))

            assertEquals(id, meals.save(id, SavedMealDraft("Lait chaud", ingredients)))

            assertEquals(SavedMeal(id, "Lait chaud", ingredients, SECOND_DAY), meals.meal(id))
            assertEquals(
                listOf("$id", "${FIRST_DAY.toEpochMilli()}", "${THIRD_DAY.toEpochMilli()}"),
                store.rows("id, created_at, updated_at", "saved_meal").first(),
            )
            assertEquals(
                listOf(listOf("$other", "$oats"), listOf("$id", "$milk")),
                store.rows("meal_id, food_id", "saved_meal_item"),
            )
        }

    @Test
    fun aDraftWithAProblemIsRefused() =
        runTest {
            val oats = store.create(draft("Flocons"))
            val incomplete = store.create(draft("Son", values = REQUIRED_VALUES - Nutrient.FAT))
            val id = store.createMeal("Porridge", oats)
            val before = store.mealRows()
            val good = store.ingredient(oats)
            val refused =
                listOf(
                    SavedMealDraft(" ", listOf(good)),
                    SavedMealDraft("Porridge", emptyList()),
                    SavedMealDraft("Porridge", listOf(good, store.ingredient(incomplete))),
                    SavedMealDraft("Porridge", listOf(good, MealIngredient(good.food.copy(id = 42), 10.0))),
                ) +
                    listOf(0.0, -1.0, MAX_QUANTITY + 1, Double.NaN, Double.POSITIVE_INFINITY).map {
                        SavedMealDraft("Porridge", listOf(good, good.copy(quantity = it)))
                    }

            refused.forEach { draft ->
                listOf(null, id).forEach { target ->
                    val failure = runCatching { meals.save(target, draft) }.exceptionOrNull()
                    assertTrue("$draft: $failure", failure is IllegalArgumentException)
                }
            }
            assertEquals(before, store.mealRows())
        }

    @Test
    fun theFoodsAreJudgedAsStoredNotAsTheDraftHoldsThem() =
        runTest {
            val complete = store.create(draft("Flocons"))
            val incomplete = store.create(draft("Son", values = REQUIRED_VALUES - Nutrient.FAT))
            val looksComplete =
                store.ingredient(incomplete).let {
                    it.copy(food = it.food.copy(nutrients = Nutrients(REQUIRED_VALUES)))
                }
            val looksIncomplete =
                store
                    .ingredient(
                        complete,
                    ).let { it.copy(food = it.food.copy(nutrients = Nutrients(emptyMap()))) }

            val failure =
                runCatching { meals.save(null, SavedMealDraft("Son", listOf(looksComplete))) }.exceptionOrNull()
            val id = meals.save(null, SavedMealDraft("Porridge", listOf(looksIncomplete)))

            assertTrue("$failure", failure is IllegalArgumentException)
            assertEquals(listOf(store.ingredient(complete)), meals.meal(id)?.ingredients)
            assertEquals(1, meals.meals().first().size)
        }

    // 30 g must not be saved as 30 pieces.
    @Test
    fun aDraftBuiltBeforeAFoodChangedBaseIsRefused() =
        runTest {
            val (oats, egg) = porridge()
            val id = store.createMeal("Porridge", oats)
            val before = store.mealRows()
            val draft = SavedMealDraft("Omelette", listOf(store.ingredient(oats), store.ingredient(egg, 30.0)))

            foods.save(egg, draft("Lait", base = FoodBase.PIECE))

            listOf(null, id).forEach { target ->
                val failure = runCatching { meals.save(target, draft) }.exceptionOrNull()
                assertTrue("$failure", failure is IllegalArgumentException)
                assertEquals(before, store.mealRows())
            }
        }

    @Test
    fun aSaveThatFailsOnTheSecondIngredientLeavesEverythingAsItWas() =
        runTest {
            val (oats, milk) = porridge()
            val id = store.createMeal("Porridge", oats, milk)
            val before = store.mealRows()
            store.execute(
                "CREATE TRIGGER refuse BEFORE INSERT ON saved_meal_item WHEN new.position = 1 " +
                    "BEGIN SELECT RAISE(ABORT, 'refused'); END",
            )
            val draft = SavedMealDraft("Autre", listOf(store.ingredient(milk, 1.0), store.ingredient(oats, 2.0)))

            listOf(null, id).forEach { target ->
                val failure = runCatching { meals.save(target, draft) }.exceptionOrNull()
                assertTrue("$failure", failure is SQLiteException)
                assertEquals(before, store.mealRows())
            }
        }

    @Test
    fun archivingAndRestoringKeepTheFirstArchiveDateAndTheUpdateDate() =
        runTest {
            val id = store.createMeal("Porridge", store.create(draft()))
            val untouched = store.rows("updated_at", "saved_meal")
            store.clock.now = SECOND_DAY
            meals.archive(id)
            store.clock.now = THIRD_DAY

            meals.archive(id)

            assertEquals(SECOND_DAY, meals.meal(id)?.archivedAt)
            assertEquals(emptyList<Any>(), meals.meals().first())
            assertEquals(listOf(id), meals.archivedMeals().first().map { it.id })

            meals.restore(id)

            assertNull(meals.meal(id)?.archivedAt)
            assertEquals(listOf(id), meals.meals().first().map { it.id })
            assertEquals(emptyList<Any>(), meals.archivedMeals().first())
            assertEquals(untouched, store.rows("updated_at", "saved_meal"))
        }

    @Test
    fun archivingAFoodLeavesItsMealsUnchanged() =
        runTest {
            val (oats, milk) = porridge()
            val id = store.createMeal("Porridge", oats, milk)
            val before = store.mealRows()
            store.clock.now = SECOND_DAY

            foods.archive(oats)

            assertEquals(before, store.mealRows())
            val ingredients =
                meals
                    .meals()
                    .first()
                    .single()
                    .ingredients
            assertEquals(listOf(oats, milk), ingredients.map { it.food.id })
            assertEquals(SECOND_DAY, ingredients.first().food.archivedAt)
            assertNull(meals.meal(id)?.archivedAt)
            // It can still be saved with the archived food.
            assertEquals(id, meals.save(id, SavedMealDraft("Porridge", ingredients)))
        }

    @Test
    fun anIdIsNeverReused() =
        runTest {
            val food = store.create(draft())
            val removed = store.createMeal("Porridge", food)
            store.execute("DELETE FROM saved_meal_item")
            store.execute("DELETE FROM saved_meal")

            assertTrue(store.createMeal("Porridge", food) > removed)
        }

    @Test
    fun anUnknownIdIsReadAsNothingAndRefusedByWrites() =
        runTest {
            val good = SavedMealDraft("Porridge", listOf(store.ingredient(store.create(draft()))))
            val writes =
                listOf<suspend () -> Unit>(
                    { meals.save(42, good) },
                    { meals.archive(42) },
                    { meals.restore(42) },
                )

            assertNull(meals.meal(42))
            writes.forEach { write ->
                val failure = runCatching { write() }.exceptionOrNull()
                assertTrue("$failure", failure is IllegalArgumentException)
            }
            assertEquals(emptyList<Any>() to emptyList<Any>(), store.mealRows())
        }

    @Test
    fun aFailedArchiveOrRestoreLeavesTheMealAsItWas() =
        runTest {
            val oats = store.create(draft())
            val active = store.createMeal("Porridge", oats)
            val archived = store.createMeal("Bol", oats)
            meals.archive(archived)
            val before = store.mealRows()
            store.execute(
                "CREATE TRIGGER refuse AFTER UPDATE ON saved_meal BEGIN SELECT RAISE(ABORT, 'refused'); END",
            )

            listOf<suspend () -> Unit>({ meals.archive(active) }, { meals.restore(archived) }).forEach { write ->
                val failure = runCatching { write() }.exceptionOrNull()
                assertTrue("$failure", failure is SQLiteException)
                assertEquals(before, store.mealRows())
            }
        }
}
