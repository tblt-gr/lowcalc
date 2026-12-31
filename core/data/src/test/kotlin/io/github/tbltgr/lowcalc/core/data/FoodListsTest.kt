package io.github.tbltgr.lowcalc.core.data

import app.cash.turbine.test
import app.cash.turbine.turbineScope
import io.github.tbltgr.lowcalc.core.domain.food.SaveFoodResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FoodListsTest {
    @get:Rule
    internal val store = FoodStore()
    private val repository get() = store.repository

    private suspend fun names(query: String = "") = repository.foods(query).first().map { it.name }

    @Test
    fun searchIgnoresCaseAndAccents() =
        runTest {
            store.create(draft("Crème"))
            store.create(draft("Lait"))

            listOf("creme", "CRÈME", "  rèm ").forEach { assertEquals(it, listOf("Crème"), names(it)) }
            assertEquals(emptyList<String>(), names("crèmes"))
            assertEquals(listOf("Crème", "Lait"), names("  "))
        }

    @Test
    fun wildcardsAndEscapeCharactersAreOrdinary() =
        runTest {
            listOf("Cacao 70%", "Riz_complet", "Sel \\ poivre", "Pain").forEach { store.create(draft(it)) }

            assertEquals(listOf("Cacao 70%"), names("%"))
            assertEquals(listOf("Riz_complet"), names("_"))
            assertEquals(listOf("Sel \\ poivre"), names("\\"))
            assertEquals(emptyList<String>(), names("p%n"))
            assertEquals(emptyList<String>(), names("pa_n"))
        }

    @Test
    fun bothListsAreSortedByNormalisedNameThenId() =
        runTest {
            val ids = listOf("zeste", "Éclair", "abricot", "eclair").map { store.create(draft(it)) }
            val sorted = listOf(ids[2], ids[1], ids[3], ids[0])

            assertEquals(sorted, repository.foods().first().map { it.id })

            ids.forEach { repository.archive(it) }
            assertEquals(sorted, repository.archivedFoods().first().map { it.id })
        }

    @Test
    fun archivingAndRestoringMoveTheFoodFromOneListToTheOther() =
        runTest {
            val id = store.create(draft())
            turbineScope {
                val foods = repository.foods().testIn(backgroundScope)
                val archived = repository.archivedFoods().testIn(backgroundScope)
                assertEquals(listOf(id), foods.awaitItem().map { it.id })
                assertEquals(emptyList<Long>(), archived.awaitItem().map { it.id })
                store.clock.now = SECOND_DAY

                repository.archive(id)

                assertEquals(emptyList<Long>(), foods.awaitItem().map { it.id })
                assertEquals(listOf(SECOND_DAY), archived.awaitItem().map { it.archivedAt })

                repository.restore(id)

                assertEquals(listOf(id), foods.awaitItem().map { it.id })
                assertEquals(emptyList<Long>(), archived.awaitItem().map { it.id })
            }
            assertNull(repository.food(id)?.archivedAt)
            assertEquals(FIRST_DAY, repository.food(id)?.updatedAt)
        }

    @Test
    fun aSearchEmitsItsNewMatches() =
        runTest {
            repository.foods("flo").test {
                assertEquals(emptyList<Any>(), awaitItem())
                val id = store.create(draft("Flocons"))
                assertEquals(listOf(id), awaitItem().map { it.id })
            }
        }

    @Test
    fun archivingAnArchivedFoodKeepsItsFirstDate() =
        runTest {
            val id = store.create(draft())
            store.clock.now = SECOND_DAY
            repository.archive(id)
            store.clock.now = THIRD_DAY

            repository.archive(id)

            assertEquals(SECOND_DAY, repository.food(id)?.archivedAt)
        }

    @Test
    fun parallelSavesOfOneBarcodeStoreOneFood() =
        runTest {
            val results =
                withContext(Dispatchers.Default) {
                    List(50) { async { repository.save(null, draft("Food $it", "12345678")) } }.awaitAll()
                }

            val saved = results.filterIsInstance<SaveFoodResult.Saved>().single()
            assertEquals(
                List(49) { saved.id },
                results.filterIsInstance<SaveFoodResult.BarcodeTaken>().map { it.food.id },
            )
            assertEquals(1, store.rows().size)
        }
}
