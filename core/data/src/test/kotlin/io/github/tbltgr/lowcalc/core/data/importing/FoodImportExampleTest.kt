package io.github.tbltgr.lowcalc.core.data.importing

import io.github.tbltgr.lowcalc.core.data.FoodStore
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** From the folder of the module, where its tests run. The build file names it as an input of the tests. */
private const val DOCUMENT = "../../docs/food-import.md"

/** The example that the document gives is one the app takes. */
@RunWith(RobolectricTestRunner::class)
class FoodImportExampleTest {
    @get:Rule
    internal val store = FoodStore()

    private fun example(): ByteArray =
        File(DOCUMENT)
            .readText()
            .substringAfter("```csv\n", "")
            .substringBefore("```")
            .encodeToByteArray()

    // Excel drops the separators of empty cells at the end of some rows, which are then rejected.
    @Test
    fun theExampleEndsWithAColumnThatEveryLineFills() {
        val lastColumn = example().decodeToString().substringBefore('\n').substringAfterLast(';')

        assertTrue(lastColumn, lastColumn == "nom" || lastColumn == "base")
    }

    @Test
    fun theExampleOfTheDocumentIsImportedWhole() =
        runTest {
            val plan = store.preview(example())
            RoomFoodImporter(store.database, store.clock).import(plan.drafts(false))

            assertEquals(emptyList<Any>(), plan.rejected)
            assertEquals(emptyList<Any>(), plan.duplicates)
            assertEquals(emptyList<Any>(), plan.inconsistentEnergy(false))
            assertEquals(listOf("Soupe à compléter"), plan.incomplete(false).map { it.draft.name })
            val foods = store.repository.foods().first()
            assertEquals(5, foods.size)
            // Every column of the document is one the app knows: one food has every value.
            assertEquals(Nutrient.entries.size, foods.maxOf { it.nutrients.values.size })
        }
}
