package io.github.tbltgr.lowcalc.core.data

import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.total
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val OTHER_BASES = listOf(FoodBase.ML100, FoodBase.PIECE)

/** What a saved meal forbids on the foods it uses. */
@RunWith(RobolectricTestRunner::class)
class FoodUsedByMealTest {
    @get:Rule
    internal val store = FoodStore()
    private val foods get() = store.repository
    private val meals get() = store.meals

    /** A food used by an active meal, and one used by an archived one. */
    private suspend fun usedFoods(): List<Long> {
        val active = store.create(draft("Flocons"))
        val archived = store.create(draft("Lait"))
        store.createMeal("Porridge", active)
        meals.archive(store.createMeal("Bol", archived))
        return listOf(active, archived)
    }

    @Test
    fun theBaseOfAUsedFoodIsLocked() =
        runTest {
            val used = usedFoods()
            // Archiving the food does not unlock it.
            foods.archive(used.first())
            val before = store.rows()

            used.forEach { id ->
                assertTrue(foods.isBaseLocked(id))
                OTHER_BASES.forEach { base ->
                    assertEquals(SaveFoodResult.BaseLocked, foods.save(id, draft("Son", base = base)))
                }
            }

            assertEquals(before, store.rows())
        }

    @Test
    fun theNameAndValuesOfAUsedFoodCanChangeAndTheMealTotalsFollow() =
        runTest {
            val oats = store.create(draft("Flocons"))
            val id = meals.save(null, SavedMealDraft("Porridge", listOf(store.ingredient(oats, 50.0))))
            val values = REQUIRED_VALUES + (Nutrient.ENERGY to 100.0) + (Nutrient.FIBER to 10.0)

            assertEquals(SaveFoodResult.Saved(oats), foods.save(oats, draft("Son", "12345678", values)))

            val ingredients = requireNotNull(meals.meal(id)).ingredients
            assertEquals("Son", ingredients.single().food.name)
            assertEquals(50.0, ingredients.total(Nutrient.ENERGY).value)
            assertEquals(5.0, ingredients.total(Nutrient.FIBER).value)
            // A value a meal does not need can become unknown again.
            assertEquals(SaveFoodResult.Saved(oats), foods.save(oats, draft("Son")))
        }

    @Test
    fun aUsedFoodCannotLoseItsEnergyOrAMacro() =
        runTest {
            val used = usedFoods()
            val before = store.rows()

            used.forEach { id ->
                REQUIRED_VALUES.keys.forEach { nutrient ->
                    listOf(FoodBase.G100, FoodBase.PIECE).forEach { base ->
                        val incomplete = draft(values = REQUIRED_VALUES - nutrient, base = base)
                        val failure = runCatching { foods.save(id, incomplete) }.exceptionOrNull()
                        assertTrue("$nutrient: $failure", failure is IllegalArgumentException)
                    }
                }
            }

            assertEquals(before, store.rows())
        }

    @Test
    fun aFoodThatNoMealUsesAnyMoreIsFree() =
        runTest {
            val oats = store.create(draft("Flocons"))
            val milk = store.create(draft("Lait"))
            val id = store.createMeal("Porridge", oats)

            meals.save(id, SavedMealDraft("Porridge", listOf(store.ingredient(milk))))

            assertFalse(foods.isBaseLocked(oats))
            assertEquals(
                SaveFoodResult.Saved(oats),
                foods.save(oats, draft(values = emptyMap(), base = FoodBase.PIECE)),
            )
        }

    // The locked base is reported first: another barcode would not let the save through.
    @Test
    fun aLockedBaseIsReportedBeforeATakenBarcode() =
        runTest {
            val used = usedFoods().first()
            val other = store.create(draft("Son", "12345678"))
            val before = store.rows()

            assertEquals(
                SaveFoodResult.BaseLocked,
                foods.save(used, draft("Flocons", "12345678", base = FoodBase.PIECE)),
            )
            assertEquals(
                SaveFoodResult.BarcodeTaken(requireNotNull(foods.food(other))),
                foods.save(used, draft("Flocons", "12345678")),
            )
            assertEquals(before, store.rows())
        }
}
