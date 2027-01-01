package io.github.tbltgr.lowcalc.core.data.backup

import androidx.room3.withWriteTransaction
import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.draft
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.text.storedName
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.minutes

/** So that the file of a batch stays within its limit. */
private const val BATCH = 16_384

/** Whatever text is saved as a name, the export succeeds and gives the name that the app shows. */
@RunWith(RobolectricTestRunner::class)
class BackupNamesTest {
    private val units = (0..0xFFFF).map { it.toChar().toString() }

    @Test
    fun aCodeUnitAlone() = assertNamesComeBack(units)

    @Test
    fun aCodeUnitFirst() = assertNamesComeBack(units.map { it + "a" })

    @Test
    fun aCodeUnitLast() = assertNamesComeBack(units.map { "a$it" })

    @Test
    fun aCodeUnitTwice() = assertNamesComeBack(units.map { it + it })

    // After the one that makes the database swap the bytes of all that follows.
    @Test
    fun aCodeUnitAfterANoncharacter() = assertNamesComeBack(units.map { "\uFFFE$it" })

    private fun assertNamesComeBack(names: List<String>) =
        runTest(timeout = 10.minutes) {
            val (blank, kept) = names.partition { storedName(it).isEmpty() }
            kept.chunked(BATCH).forEach { assertBatchComesBack(it) }
            assertRefused(blank)
        }

    private suspend fun assertBatchComesBack(names: List<String>) {
        val store = FoodStore()
        store.open()
        val ingredient = store.ingredient(store.create(draft("Base")))
        store.database.withWriteTransaction {
            names.forEach { name ->
                store.repository.save(null, draft(name))
                store.meals.save(null, SavedMealDraft(name, listOf(ingredient)))
            }
        }

        val bytes = store.backups.bytes()

        val file = bytes.json()
        val expected = names.map { storedName(it) }
        val foods =
            store.repository
                .foods()
                .first()
                .sortedBy { it.id }
                .map { it.name }
        val meals =
            store.meals
                .meals()
                .first()
                .sortedBy { it.id }
                .map { it.name }
        // The database keeps the stored name as it is.
        assertEquals(listOf("Base") + expected, foods)
        assertEquals(expected, meals)
        listOf("foods" to foods, "meals" to meals).forEach { (key, shown) ->
            val written =
                file.getValue(key).jsonArray.map {
                    it.jsonObject
                        .getValue("name")
                        .jsonPrimitive.content
                }
            assertEquals(shown, written)
        }
        store.backups.valid(bytes)
        store.close()
    }

    private suspend fun assertRefused(names: List<String>) {
        val store = FoodStore()
        store.open()
        val ingredient = store.ingredient(store.create(draft("Base")))

        val saved =
            names.filter {
                runCatching { store.repository.save(null, draft(it)) }.isSuccess ||
                    runCatching { store.meals.save(null, SavedMealDraft(it, listOf(ingredient))) }.isSuccess
            }

        assertTrue("saved: ${saved.map { name -> name.map { it.code } }}", saved.isEmpty())
        store.close()
    }
}
