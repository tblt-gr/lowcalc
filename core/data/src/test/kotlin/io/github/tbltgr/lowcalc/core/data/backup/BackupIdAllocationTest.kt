package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.draft
import io.github.tbltgr.lowcalc.core.data.importing.RoomFoodImporter
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val LIMIT = 9_007_199_254_740_991L

@RunWith(RobolectricTestRunner::class)
class BackupIdAllocationTest {
    @get:Rule
    internal val store = FoodStore()

    @get:Rule
    internal val target = FoodStore()

    @Test
    fun creatingAndImportingAfterRestoringLimitIdsStillAllowsABackup() =
        runTest {
            store.backups.restore(store.backups.valid(resource("v0.2.0-limits.json")))
            val foodIdsBefore = store.rows("id").map { it.single()!!.toLong() }.toSet()
            val mealIdsBefore = store.rows("id", "saved_meal").map { it.single()!!.toLong() }.toSet()
            val food = store.create(draft("Nouvel aliment"))
            val meal = store.createMeal("Nouveau repas", food)
            RoomFoodImporter(
                store.database,
                store.clock,
            ).import(listOf(draft("Aliment importé"), draft("Autre aliment importé")))
            val foodIdsAfter = store.rows("id").map { it.single()!!.toLong() }.toSet()
            val mealIdsAfter = store.rows("id", "saved_meal").map { it.single()!!.toLong() }.toSet()
            assertTrue(food in 1..LIMIT && food !in foodIdsBefore)
            assertTrue(meal in 1..LIMIT && meal !in mealIdsBefore)
            assertEquals(3, (foodIdsAfter - foodIdsBefore).size)
            assertEquals(1, (mealIdsAfter - mealIdsBefore).size)
            val backup = store.backups.bytes()
            target.backups.restore(target.backups.valid(backup))
            assertEquals(store.everything(), target.everything())

            store.backups.restore(store.backups.valid(resource("v0.2.0-full.json")))
            val afterRestore = store.create(draft("Après restauration"))
            assertEquals(13L, afterRestore)
            assertEquals(5L, store.createMeal("Repas après restauration", afterRestore))
            store.backups.valid(store.backups.bytes())
        }

    @Test
    fun concurrentCreationsChooseDistinctAvailableIds() =
        runTest {
            store.backups.restore(store.backups.valid(resource("v0.2.0-limits.json")))
            val ids = (1..4).map { async { store.create(draft("Aliment $it")) } }.awaitAll()
            assertEquals(4, ids.toSet().size)
            assertTrue(ids.all { it in 1..LIMIT })
            store.backups.valid(store.backups.bytes())
        }

    @Test
    fun whenTheTwoHighestIdsAreOccupiedCreationsFindGaps() =
        runTest {
            store.backups.restore(store.backups.valid(resource("v0.2.0-limits.json")))
            val food = store.create(draft("À déplacer"))
            store.execute("UPDATE food SET id = ${LIMIT - 1} WHERE id = $food")
            val before = store.rows("id").map { it.single()!!.toLong() }.toSet()

            val added = (1..3).map { store.create(draft("Autre $it")) }

            assertEquals(3, added.toSet().size)
            assertTrue(added.all { it in 1..LIMIT && it !in before })
            store.backups.valid(store.backups.bytes())
        }

    @Test
    fun whenTheTwoHighestIdsAreOccupiedNewMealsFindGapsToo() =
        runTest {
            store.backups.restore(store.backups.valid(resource("v0.2.0-limits.json")))
            val food = store.create(draft("Aliment"))
            val meal = store.createMeal("À déplacer", food)
            store.execute("DELETE FROM saved_meal_item WHERE meal_id = $meal")
            store.execute("UPDATE saved_meal SET id = ${LIMIT - 1} WHERE id = $meal")
            store.execute(
                "INSERT INTO saved_meal_item (meal_id, food_id, quantity, position) VALUES (${LIMIT - 1}, $food, 1, 0)",
            )
            val before = store.rows("id", "saved_meal").map { it.single()!!.toLong() }.toSet()
            assertTrue(LIMIT in before && LIMIT - 1 in before)

            val added = (1..3).map { store.createMeal("Autre $it", food) }

            assertEquals(3, added.toSet().size)
            assertTrue(added.all { it in 1..LIMIT && it !in before })
            store.backups.valid(store.backups.bytes())
        }
}
