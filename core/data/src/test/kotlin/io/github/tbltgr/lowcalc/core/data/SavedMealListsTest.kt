package io.github.tbltgr.lowcalc.core.data

import app.cash.turbine.test
import app.cash.turbine.turbineScope
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMealDraft
import io.github.tbltgr.lowcalc.core.domain.meal.total
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SavedMealListsTest {
    @get:Rule
    internal val store = FoodStore()
    private val meals get() = store.meals

    private suspend fun names(query: String = "") = meals.meals(query).first().map { it.name }

    @Test
    fun searchIgnoresCaseAndAccentsAndHasNoWildcard() =
        runTest {
            val oats = store.create(draft())
            listOf("Crème dessert", "Bol 70%").forEach { store.createMeal(it, oats) }

            listOf("creme", "CRÈME", "  rèm ").forEach { assertEquals(it, listOf("Crème dessert"), names(it)) }
            assertEquals(listOf("Bol 70%"), names("%"))
            assertEquals(emptyList<String>(), names("_"))
            assertEquals(listOf("Bol 70%", "Crème dessert"), names("  "))
            // The names of the foods are not searched.
            assertEquals(emptyList<String>(), names("flocons"))
        }

    @Test
    fun bothListsAreSortedByNormalisedNameThenId() =
        runTest {
            val oats = store.create(draft())
            val ids = listOf("zeste", "Éclair", "abricot", "eclair").map { store.createMeal(it, oats) }
            val sorted = listOf(ids[2], ids[1], ids[3], ids[0])

            assertEquals(sorted, meals.meals().first().map { it.id })

            ids.forEach { meals.archive(it) }
            assertEquals(sorted, meals.archivedMeals().first().map { it.id })
        }

    @Test
    fun aSearchEmitsItsNewMatches() =
        runTest {
            val oats = store.create(draft())
            meals.meals("por").test {
                assertEquals(emptyList<Any>(), awaitItem())
                val id = store.createMeal("Porridge", oats)
                assertEquals(listOf(id), awaitItem().map { it.id })
            }
        }

    @Test
    fun archivingAndRestoringMoveTheMealFromOneListToTheOther() =
        runTest {
            val id = store.createMeal("Porridge", store.create(draft()))
            turbineScope {
                val active = meals.meals().testIn(backgroundScope)
                val archived = meals.archivedMeals().testIn(backgroundScope)
                assertEquals(listOf(id), active.awaitItem().map { it.id })
                assertEquals(emptyList<Long>(), archived.awaitItem().map { it.id })

                meals.archive(id)

                assertEquals(emptyList<Long>(), active.awaitItem().map { it.id })
                assertEquals(listOf(id), archived.awaitItem().map { it.id })

                meals.restore(id)

                assertEquals(listOf(id), active.awaitItem().map { it.id })
                assertEquals(emptyList<Long>(), archived.awaitItem().map { it.id })
            }
        }

    @Test
    fun aSaveEmitsTheWholeNewMealAndNothingBetween() =
        runTest {
            val oats = store.create(draft("Flocons"))
            val milk = store.create(draft("Lait"))
            val id = store.createMeal("Porridge", oats)
            meals.meals().test {
                assertEquals("Porridge", awaitItem().single().name)
                val ingredients = listOf(store.ingredient(milk, 200.0), store.ingredient(oats, 40.0))

                meals.save(id, SavedMealDraft("Bol", ingredients))

                val meal = awaitItem().single()
                assertEquals("Bol" to ingredients, meal.name to meal.ingredients)
                expectNoEvents()
            }
        }

    @Test
    fun bothListsEmitAgainWhenAFoodTheyUseChanges() =
        runTest {
            val oats = store.create(draft("Flocons"))
            store.createMeal("Porridge", oats)
            val old = store.createMeal("Bol", oats)
            meals.archive(old)
            turbineScope {
                val active = meals.meals().testIn(backgroundScope)
                val archived = meals.archivedMeals().testIn(backgroundScope)
                listOf(active, archived).forEach {
                    assertEquals(
                        370.0,
                        it
                            .awaitItem()
                            .single()
                            .ingredients
                            .total(Nutrient.ENERGY)
                            .value,
                    )
                }

                store.repository.save(oats, draft("Son", values = REQUIRED_VALUES + (Nutrient.ENERGY to 200.0)))

                listOf(active, archived).forEach {
                    val ingredients = it.awaitItem().single().ingredients
                    assertEquals("Son", ingredients.single().food.name)
                    assertEquals(200.0, ingredients.total(Nutrient.ENERGY).value)
                }
            }
        }
}
