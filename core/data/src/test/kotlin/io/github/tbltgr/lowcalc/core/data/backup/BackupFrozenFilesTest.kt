package io.github.tbltgr.lowcalc.core.data.backup

import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.domain.backup.BackupSummary
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.goal.BodyProfile
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.settings.ThemeMode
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
import java.security.MessageDigest
import java.time.Instant

private const val FULL = "v0.2.0-full.json"
private const val EMPTY = "v0.2.0-empty.json"

/** A value at each limit, on each side, and what a stricter rule could refuse. */
private const val LIMITS = "v0.2.0-limits.json"

/**
 * Files as version 0.2.0 writes them. Every later version reads them: they are never edited, and the reader is
 * changed instead.
 */
@RunWith(RobolectricTestRunner::class)
class BackupFrozenFilesTest {
    @get:Rule
    internal val store = FoodStore()

    @Test
    fun theFrozenFilesAreNeverEdited() {
        val hashes =
            listOf(FULL, EMPTY, LIMITS).map { name ->
                MessageDigest.getInstance("SHA-256").digest(resource(name)).joinToString("") { "%02x".format(it) }
            }

        assertEquals(
            listOf(
                "a010f3288a389f69c0f5db3dc03f36647d13855c8f3d80b67e76ebbd40fb4a47",
                "7464721182444a726742130c37f888056022bd93f4ea9d4d7be80cabb2bbd513",
                "18b906f41ebdf3b3248dcfcd7757a0de21bc127181837308c37ef9cb579ffd5b",
            ),
            hashes,
        )
    }

    @Test
    fun theFullFileIsReadAndRestored() =
        runTest {
            val backup = store.backups.valid(resource(FULL))
            assertEquals(BackupSummary(Instant.parse("2027-01-05T09:00:00.120Z"), 10, 2), backup.summary)

            store.backups.restore(backup)

            val profile = store.profile
            assertEquals(ThemeMode.DARK, profile.themeMode.first())
            assertEquals(BodyProfile(35.0, 0.6, 0.05, 1.8), profile.body.first())

            val foods = store.repository.foods().first() + store.repository.archivedFoods().first()
            assertEquals(listOf(1L, 2, 3, 5, 6, 8, 9, 10, 11, 12), foods.map { it.id }.sorted())
            assertEquals(FoodBase.entries.toSet(), foods.map { it.base }.toSet())
            assertEquals(FoodOrigin.entries.toSet(), foods.map { it.origin }.toSet())

            val oats = requireNotNull(store.repository.foodByBarcode("2000000000008"))
            assertEquals(0.0, oats.nutrients[Nutrient.SALT])
            assertNull(requireNotNull(store.repository.food(3)).nutrients[Nutrient.SUGAR])
            assertTrue(requireNotNull(store.repository.food(6)).nutrients.values.isEmpty())
            assertEquals(Instant.parse("2027-01-03T11:00:00Z"), store.repository.food(6)?.archivedAt)
            assertEquals(Instant.parse("1969-07-20T20:17:40Z"), store.repository.food(10)?.createdAt)

            val porridge = requireNotNull(store.meals.meal(1))
            assertEquals(listOf(80.0, 200.0, 30.5), porridge.ingredients.map { it.quantity })
            assertEquals(listOf(1L, 2, 1), porridge.ingredients.map { it.food.id })
            val breakfast =
                store.meals
                    .archivedMeals()
                    .first()
                    .single()
            assertEquals(listOf(11L, 9, 8, 3), breakfast.ingredients.map { it.food.id })
            // The names are searched as the app writes them.
            assertEquals(
                listOf(10L),
                store.repository
                    .foods("cafe etiquette")
                    .first()
                    .map { it.id },
            )
            assertEquals(
                listOf("Porridge du matin"),
                store.meals
                    .meals("PORRIDGE")
                    .first()
                    .map { it.name },
            )
            // A food of a meal keeps its base.
            assertTrue(store.repository.isBaseLocked(1))
            assertTrue(store.repository.isBaseLocked(11))
            assertFalse(store.repository.isBaseLocked(5))
        }

    @Test
    fun exportingTheRestoredDataGivesTheContentOfTheFile() =
        runTest {
            listOf(FULL, EMPTY, LIMITS).forEach { name ->
                val file = resource(name)
                val backup = store.backups.valid(file)
                store.backups.restore(backup)
                store.clock.now = backup.summary.createdAt

                assertEquals(name, file.json(), store.backups.bytes().json())
            }
        }

    @Test
    fun theFileOfTheLimitsIsReadAndRestored() =
        runTest {
            val backup = store.backups.valid(resource(LIMITS))
            assertEquals(BackupSummary(Instant.parse("2027-01-06T09:00:00Z"), 31, 20), backup.summary)

            store.backups.restore(backup)

            assertEquals(ThemeMode.SYSTEM, store.profile.themeMode.first())
            assertEquals(BodyProfile(250.0, 0.05, 0.4, 1.15), store.profile.body.first())
            val meals = store.meals.meals().first() + store.meals.archivedMeals().first()
            assertEquals(20, meals.size)
            assertEquals(31, (store.repository.foods().first() + store.repository.archivedFoods().first()).size)
        }

    @Test
    fun theEmptyFileIsReadAndRestored() =
        runTest {
            val backup = store.backups.valid(resource(EMPTY))
            assertEquals(BackupSummary(Instant.parse("2027-01-05T09:00:00Z"), 0, 0), backup.summary)

            store.backups.restore(backup)

            assertEquals(ThemeMode.LIGHT, store.profile.themeMode.first())
            assertNull(store.profile.body.first())
            assertEquals(emptyList<Any>(), store.repository.foods().first())
            assertEquals(emptyList<Any>(), store.meals.meals().first())
        }
}
