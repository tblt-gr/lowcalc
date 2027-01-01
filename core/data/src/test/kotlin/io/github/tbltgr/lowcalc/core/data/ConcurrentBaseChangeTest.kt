package io.github.tbltgr.lowcalc.core.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.concurrent.CopyOnWriteArrayList

// A file, so that another connection can ask for its lock.
private const val FILE = "concurrent.db"

/** What a save does from its check on, when both are in one transaction. */
private val ONE_TRANSACTION = listOf("checked under the lock", "written", "transaction ended")

/**
 * A meal saved at the same moment as a base changes. The other save starts just after the check of the first
 * one: the database must then be locked, and stay so until the first one has written.
 */
@RunWith(RobolectricTestRunner::class)
class ConcurrentBaseChangeTest {
    private val driver = HookedDriver()

    @get:Rule
    internal val store = FoodStore(driver, FILE)

    @Test
    fun aMealSavedAfterTheUsageCheckWaitsForTheBaseChange() =
        runTest {
            val id = store.create(draft())
            val ingredient = store.ingredient(id)

            val race =
                race(
                    check = "FROM saved_meal_item WHERE food_id",
                    write = "UPDATE OR ABORT `food`",
                    first = { store.repository.save(id, draft(base = FoodBase.PIECE)) },
                    second = {
                        runCatching { store.meals.save(null, SavedMealDraft("Porridge", listOf(ingredient))) }
                    },
                )

            assertEquals(ONE_TRANSACTION, race.steps)
            assertEquals(SaveFoodResult.Saved(id), race.first)
            // Judged after the change, on a base that is no longer the one of the draft.
            assertTrue("${race.second}", race.second.exceptionOrNull() is IllegalArgumentException)
            assertEquals(emptyList<Any>() to emptyList<Any>(), store.mealRows())
        }

    @Test
    fun aBaseChangedAfterTheFoodsOfAMealAreReadIsLocked() =
        runTest {
            val id = store.create(draft())
            val ingredient = store.ingredient(id)

            val race =
                race(
                    check = "SELECT * FROM food WHERE id",
                    write = "INSERT OR ABORT INTO `saved_meal`",
                    first = { store.meals.save(null, SavedMealDraft("Porridge", listOf(ingredient))) },
                    second = { store.repository.save(id, draft(base = FoodBase.PIECE)) },
                )

            assertEquals(ONE_TRANSACTION, race.steps)
            assertEquals(SaveFoodResult.BaseLocked, race.second)
            assertEquals(FoodBase.G100, store.repository.food(id)?.base)
        }

    private class Race<A, B>(
        val first: A,
        val second: B,
        val steps: List<String>,
    )

    /** Runs [first], and starts [second] once the statement holding [check] has run. */
    private suspend fun <A, B> race(
        check: String,
        write: String,
        first: suspend () -> A,
        second: suspend () -> B,
    ): Race<A, B> {
        val steps = CopyOnWriteArrayList<String>()
        var other: Deferred<B>? = null
        driver.onStep = { sql ->
            when {
                steps.isEmpty() -> {
                    if (check in sql) {
                        steps += if (isLocked()) "checked under the lock" else "checked without the lock"
                        other = CoroutineScope(Dispatchers.IO).async { second() }
                    }
                }

                write in sql -> {
                    steps += "written"
                }

                sql.startsWith("END") -> {
                    steps += "transaction ended"
                }
            }
        }
        val result = first()
        val otherResult = requireNotNull(other) { "no statement holds $check" }.await()
        // What follows the end of the first transaction belongs to the other save.
        // A copy first: taken from the list itself, a step added meanwhile would come along.
        return Race(result, otherResult, steps.toList().take(ONE_TRANSACTION.size))
    }

    /** Whether another connection is refused the write lock, at once. */
    private fun isLocked(): Boolean {
        val path = RuntimeEnvironment.getApplication().getDatabasePath(FILE).path
        val failure =
            BundledSQLiteDriver().open(path).use {
                it.execSQL("PRAGMA busy_timeout = 0")
                runCatching { it.execSQL("BEGIN IMMEDIATE") }.exceptionOrNull()
            }
        return "database is locked" in failure?.message.orEmpty()
    }
}
