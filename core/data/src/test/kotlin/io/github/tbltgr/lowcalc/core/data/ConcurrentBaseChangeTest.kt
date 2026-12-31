package io.github.tbltgr.lowcalc.core.data

import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** How long the other write is given to slip in. */
private const val CHANCE_MS = 500L

/** A meal saved at the same moment as a base changes: the other write starts in the middle of the first. */
@RunWith(RobolectricTestRunner::class)
class ConcurrentBaseChangeTest {
    private val driver = HookedDriver()

    @get:Rule
    internal val store = FoodStore(driver)

    @Test
    fun aMealSavedAfterTheUsageCheckWaitsForTheBaseChange() =
        runTest {
            val id = store.create(draft())
            val ingredient = store.ingredient(id)
            // The database itself refuses the base change if the meal got in before the write.
            store.execute(
                "CREATE TRIGGER used_base BEFORE UPDATE ON food WHEN new.base <> old.base AND " +
                    "EXISTS(SELECT 1 FROM saved_meal_item WHERE food_id = old.id) " +
                    "BEGIN SELECT RAISE(ABORT, 'the base of a used food changed'); END",
            )

            val (change, meal) =
                raced(
                    after = "FROM saved_meal_item WHERE food_id",
                    first = { store.repository.save(id, draft(base = FoodBase.PIECE)) },
                    second = {
                        runCatching { store.meals.save(null, SavedMealDraft("Porridge", listOf(ingredient))) }
                    },
                )

            assertEquals(SaveFoodResult.Saved(id), change)
            // Judged after the change, on a base that is no longer the one of the draft.
            assertTrue("$meal", meal.exceptionOrNull() is IllegalArgumentException)
            assertEquals(emptyList<Any>() to emptyList<Any>(), store.mealRows())
        }

    @Test
    fun aBaseChangedAfterTheFoodsOfAMealAreReadIsLocked() =
        runTest {
            val id = store.create(draft())
            val ingredient = store.ingredient(id)

            val (_, change) =
                raced(
                    after = "SELECT * FROM food WHERE id",
                    first = { store.meals.save(null, SavedMealDraft("Porridge", listOf(ingredient))) },
                    second = { store.repository.save(id, draft(base = FoodBase.PIECE)) },
                )

            assertEquals(SaveFoodResult.BaseLocked, change)
            assertEquals(FoodBase.G100, store.repository.food(id)?.base)
        }

    /** Runs [first], starts [second] once a statement holding [after] has run, and returns both results. */
    private suspend fun <A, B> raced(
        after: String,
        first: suspend () -> A,
        second: suspend () -> B,
    ): Pair<A, B> {
        var other: Deferred<B>? = null
        driver.runAfter(after) {
            val started = CoroutineScope(Dispatchers.IO).async { second() }
            other = started
            runBlocking { assertNull("ran in between", withTimeoutOrNull(CHANCE_MS) { started.await() }) }
        }
        val result = first()
        return result to requireNotNull(other) { "no statement holds $after" }.await()
    }
}
