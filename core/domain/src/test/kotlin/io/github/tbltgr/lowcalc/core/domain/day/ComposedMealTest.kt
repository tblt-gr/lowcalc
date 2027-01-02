package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.food.COMPLETE
import io.github.tbltgr.lowcalc.core.domain.meal.MealProblem
import io.github.tbltgr.lowcalc.core.domain.meal.food
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.text.MAX_NAME_LENGTH
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ComposedMealTest {
    private val eaten = item(*COMPLETE.toList().toTypedArray(), foodId = 1)
    private val keeps = listOf(Keep.No, Keep.AsNew, Keep.Update(4))

    private fun problems(
        name: String = "Invented bowl",
        items: List<DayItem> = listOf(eaten),
        keep: Keep = Keep.No,
    ) = ComposedMeal(name, items, keep).problems()

    @Test
    fun `a named meal of complete items has no problem`() {
        for (keep in keeps) assertEquals("$keep", emptySet<MealProblem>(), problems(keep = keep))
    }

    @Test
    fun `a blank name is a problem whatever is kept`() {
        for (keep in keeps) {
            for (name in listOf("", "  ", "\uFEFF")) {
                assertEquals("$keep", setOf(MealProblem.BlankName), problems(name = name, keep = keep))
            }
        }
    }

    @Test
    fun `a name has at most 200 characters as it is stored`() {
        assertEquals(emptySet<MealProblem>(), problems(name = " " + "a".repeat(MAX_NAME_LENGTH) + " "))
        assertEquals(setOf(MealProblem.NameTooLong), problems(name = "a".repeat(MAX_NAME_LENGTH + 1)))
    }

    @Test
    fun `a meal needs an item`() {
        assertEquals(setOf(MealProblem.NoIngredient), problems(items = emptyList()))
    }

    @Test
    fun `every problem is reported at once, with the index of its item`() {
        val items = listOf(eaten, eaten.copy(quantity = 0.0), item(Nutrient.ENERGY to 100.0, quantity = Double.NaN))

        val expected =
            setOf(
                MealProblem.BlankName,
                MealProblem.InvalidQuantity(1),
                MealProblem.InvalidQuantity(2),
                MealProblem.IncompleteFood(2),
            )

        assertEquals(expected, problems(name = "", items = items))
    }

    private val complete = food()

    @Test
    fun `items can be kept while each has a complete food with the same base`() {
        val other = eaten.copy(foodId = 2, base = FoodBase.PIECE)
        val foods = mapOf(1L to complete, 2L to food(base = FoodBase.PIECE).copy(id = 2))

        assertTrue(listOf(eaten, other, eaten).canBeKept(foods))
    }

    @Test
    fun `an archived food can still be kept`() {
        assertTrue(listOf(eaten).canBeKept(mapOf(1L to food(archivedAt = Instant.EPOCH))))
    }

    @Test
    fun `an item without its food cannot be kept`() {
        assertFalse(listOf(eaten, eaten.copy(foodId = null)).canBeKept(mapOf(1L to complete)))
        assertFalse(listOf(eaten).canBeKept(emptyMap()))
    }

    @Test
    fun `an item whose food changed its base cannot be kept, and can still be eaten`() {
        assertFalse(listOf(eaten).canBeKept(mapOf(1L to food(base = FoodBase.ML100))))
        assertEquals(emptySet<MealProblem>(), problems())
    }

    @Test
    fun `an item whose food is incomplete now cannot be kept, and can still be eaten`() {
        val incomplete = food(values = mapOf(Nutrient.ENERGY to 100.0))

        assertFalse(listOf(eaten).canBeKept(mapOf(1L to incomplete)))
        assertEquals(emptySet<MealProblem>(), problems())
    }
}
