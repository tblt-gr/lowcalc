package io.github.tbltgr.lowcalc.core.data.importing

import app.cash.turbine.test
import io.github.tbltgr.lowcalc.core.data.FIRST_DAY
import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.data.draft
import io.github.tbltgr.lowcalc.core.domain.food.Food
import io.github.tbltgr.lowcalc.core.domain.food.FoodOrigin
import io.github.tbltgr.lowcalc.core.domain.importing.CsvResult
import io.github.tbltgr.lowcalc.core.domain.importing.ImportPlan
import io.github.tbltgr.lowcalc.core.domain.importing.MAX_CSV_FOODS
import io.github.tbltgr.lowcalc.core.domain.importing.parseFoodCsv
import io.github.tbltgr.lowcalc.core.domain.importing.planImport
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** One of the files in `src/test/resources/importing`. */
private fun file(name: String): ByteArray =
    requireNotNull(RoomFoodImporterTest::class.java.getResourceAsStream("/importing/$name")) { name }
        .use { it.readBytes() }

/** The preview of a file over what the app holds, archived foods included, as the screen makes it. */
internal suspend fun FoodStore.preview(content: ByteArray): ImportPlan {
    val result = parseFoodCsv(content)
    check(result is CsvResult.Rows) { "$result" }
    return planImport(result.rows, repository.foods().first() + repository.archivedFoods().first())
}

@RunWith(RobolectricTestRunner::class)
class RoomFoodImporterTest {
    @get:Rule
    internal val store = FoodStore()
    private val importer by lazy { RoomFoodImporter(store.database, store.clock) }

    private suspend fun foods(): List<Food> = store.repository.foods().first()

    @Test
    fun theFoodsOfAFileAreAddedWithTheirOriginAndTheirUnknownValues() =
        runTest {
            importer.import(store.preview(file("foods.csv")).drafts(false))

            val (drink, oats, cake) = foods()
            assertEquals(List(3) { FoodOrigin.IMPORT }, foods().map { it.origin })
            assertEquals(List(3) { FIRST_DAY }, foods().map { it.createdAt })
            assertEquals("0012345678905", oats.barcode)
            assertEquals(0.0, oats.nutrients[Nutrient.SALT])
            assertEquals(
                Nutrients(mapOf(Nutrient.ENERGY to 19.0, Nutrient.CARBS to 4.6)),
                drink.nutrients,
            )
            assertTrue(drink.isIncomplete)
            assertEquals(FoodBase.PIECE, cake.base)
            assertEquals(Nutrients(emptyMap()), cake.nutrients)
            // Found by a search that ignores accents, as a food typed by hand is.
            assertEquals(
                listOf("Flocons inventés"),
                store.repository
                    .foods("inventes")
                    .first()
                    .map { it.name },
            )
        }

    @Test
    fun aPreviewWritesNothing() =
        runTest {
            store.create(draft("Riz"))
            val before = store.rows()

            store.preview(file("foods.csv")).drafts(true)

            assertEquals(before, store.rows())
        }

    @Test
    fun noExistingFoodIsChanged() =
        runTest {
            store.create(draft("Flocons inventés", "11111111"))
            store.repository.archive(store.create(draft("Boisson inventée")))
            val before = store.rows()
            store.clock.now = store.clock.now.plusSeconds(1)

            importer.import(store.preview(file("foods.csv")).drafts(true))

            assertEquals(before, store.rows().take(2))
            assertEquals(5, store.rows().size)
        }

    @Test
    fun theSameFileTwiceAddsNothingTheSecondTime() =
        runTest {
            importer.import(store.preview(file("foods.csv")).drafts(false))
            // Archived foods count too.
            store.repository.archive(foods().first().id)
            val after = store.rows()

            val second = store.preview(file("foods.csv"))
            importer.import(second.drafts(false))

            assertEquals(listOf(3, 4), second.duplicates.map { it.line })
            // The barcode is taken, which no switch allows.
            assertEquals(listOf(2), second.rejected.map { it.line })
            assertEquals(after, store.rows())
        }

    @Test
    fun aBarcodeTakenSinceThePreviewAddsNothing() =
        runTest {
            val drafts = listOf(draft("Pain"), draft("Riz", "12345678"), draft("Sel"))
            store.create(draft("Biscotte", "12345678"))
            val before = store.rows()

            val failure = runCatching { importer.import(drafts) }.exceptionOrNull()

            assertTrue("$failure", failure is IllegalStateException)
            assertEquals(before, store.rows())
        }

    @Test
    fun aFailureHalfWayAddsNothing() =
        runTest {
            store.create(draft("Biscotte"))
            val before = store.rows()
            store.execute(
                "CREATE TRIGGER refuse BEFORE INSERT ON food WHEN NEW.name = 'Riz' " +
                    "BEGIN SELECT RAISE(ABORT, 'refused'); END",
            )

            val failure =
                runCatching { importer.import(listOf(draft("Pain"), draft("Riz"), draft("Sel"))) }
                    .exceptionOrNull()

            assertTrue("$failure", failure?.message.orEmpty().contains("refused"))
            assertEquals(before, store.rows())
        }

    @Test
    fun aDraftThatNoFormWouldSaveAddsNothing() =
        runTest {
            val failure =
                runCatching { importer.import(listOf(draft("Pain"), draft(" "))) }.exceptionOrNull()

            assertTrue("$failure", failure is IllegalArgumentException)
            assertEquals(emptyList<Any>(), store.rows())
        }

    // One change, so that a screen never shows half of a file.
    @Test
    fun anOpenScreenSeesEveryFoodAtOnce() =
        runTest {
            store.repository.foods().test {
                assertEquals(emptyList<Food>(), awaitItem())

                importer.import(listOf(draft("Pain"), draft("Riz"), draft("Sel")))

                assertEquals(3, awaitItem().size)
            }
        }

    @Test
    fun theLargestFileIsImported() =
        runTest {
            val lines = (1..MAX_CSV_FOODS).joinToString("") { "Aliment $it;100g;${it.toString().padStart(13, '0')}\n" }

            importer.import(store.preview("nom;base;code_barres\n$lines".encodeToByteArray()).drafts(false))

            assertEquals(MAX_CSV_FOODS, foods().size)
        }
}
