package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.food
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrients
import org.junit.Assert.assertEquals
import org.junit.Test

class CopiesTest {
    @Test
    fun `an ingredient is copied with the values of its food`() {
        val food = food(base = FoodBase.ML100, values = mapOf(Nutrient.ENERGY to 42.0, Nutrient.SALT to 0.0))

        val copy = MealIngredient(food.copy(id = 7, name = "Invented drink"), 250.0).toDayItem()

        val expected = Nutrients(mapOf(Nutrient.ENERGY to 42.0, Nutrient.SALT to 0.0))
        assertEquals(DayItem("Invented drink", FoodBase.ML100, 250.0, expected, foodId = 7), copy)
    }

    @Test
    fun `a meal is copied with its name, its id and its ingredients in their order`() {
        val first = MealIngredient(food().copy(id = 1, name = "Invented oats"), 50.0)
        val second = MealIngredient(food().copy(id = 2, name = "Invented milk"), 200.0)
        val saved = SavedMeal(id = 4, name = "Invented bowl", ingredients = listOf(first, second), archivedAt = null)

        val expected = DayMeal("Invented bowl", listOf(first.toDayItem(), second.toDayItem()), savedMealId = 4)

        assertEquals(expected, saved.toDayMeal())
    }

    @Test
    fun `changing a food or a meal afterwards changes no value of the copy`() {
        val values = mutableMapOf(Nutrient.ENERGY to 100.0)
        val food = food(values = values)
        val ingredients = mutableListOf(MealIngredient(food, 80.0))
        val saved = SavedMeal(id = 4, name = "Invented bowl", ingredients = ingredients, archivedAt = null)
        val copy = saved.toDayMeal()

        values[Nutrient.ENERGY] = 500.0
        values[Nutrient.SALT] = 2.0
        ingredients += MealIngredient(food, 10.0)

        val item = DayItem("Invented muesli", FoodBase.G100, 80.0, Nutrients(mapOf(Nutrient.ENERGY to 100.0)), 1)
        assertEquals(DayMeal("Invented bowl", listOf(item), savedMealId = 4), copy)
    }
}
