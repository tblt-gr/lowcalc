package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.food.COMPLETE
import io.github.tbltgr.lowcalc.core.domain.food.limitFor
import io.github.tbltgr.lowcalc.core.domain.nutrition.FoodBase
import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.NutrientTotal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import kotlin.math.nextUp

private const val EXACT = 1e-12

class MealTotalsTest {
    private fun energy(
        kcal: Double,
        base: FoodBase = FoodBase.G100,
    ) = food(base = base, values = mapOf(Nutrient.ENERGY to kcal))

    private fun salted(grams: Double) = MealIngredient(food(values = mapOf(Nutrient.SALT to grams)), 100.0)

    private val unsalted = MealIngredient(food(), 100.0)

    @Test
    fun `an ingredient is worth its food for its quantity, as the base says`() {
        val cases = listOf(FoodBase.G100 to 80.0, FoodBase.ML100 to 80.0, FoodBase.PIECE to 0.8)

        for ((base, quantity) in cases) {
            val ingredient = MealIngredient(energy(380.0, base), quantity)

            assertEquals("$base", 304.0, ingredient.nutrients[Nutrient.ENERGY]!!, EXACT)
        }
    }

    @Test
    fun `an unknown value of a food stays unknown in the ingredient`() {
        assertEquals(null, unsalted.nutrients[Nutrient.SALT])
    }

    @Test
    fun `an ingredient without a valid quantity can be held but has no nutrients`() {
        val notANumber = listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)

        for (quantity in notANumber + listOf(0.0, -1.0, MAX_QUANTITY.nextUp(), 1e307)) {
            val ingredient = MealIngredient(food(), quantity)

            assertThrows("$quantity", IllegalArgumentException::class.java) { ingredient.nutrients }
        }
    }

    @Test
    fun `80 g at 380 kcal per 100 g plus 2 pieces at 90 kcal each total 484 kcal`() {
        val meal =
            listOf(
                MealIngredient(energy(380.0), 80.0),
                MealIngredient(energy(90.0, FoodBase.PIECE), 2.0),
            )
        val expected = 380.0 * 80 / 100 + 90.0 * 2

        assertEquals(484.0, expected, 0.0)
        assertEquals(NutrientTotal(expected, 0), meal.total(Nutrient.ENERGY))
    }

    @Test
    fun `an unknown value is left out of the total and counted`() {
        val meal = listOf(salted(1.0), unsalted, salted(0.5))

        assertEquals(NutrientTotal(1.5, 1), meal.total(Nutrient.SALT))
    }

    @Test
    fun `a total with no known value has no value`() {
        assertEquals(NutrientTotal(null, 2), listOf(unsalted, unsalted).total(Nutrient.SALT))
    }

    @Test
    fun `a total with no ingredient is 0`() {
        assertEquals(NutrientTotal(0.0, 0), emptyList<MealIngredient>().total(Nutrient.SALT))
    }

    @Test
    fun `no ingredient is rounded before the sum`() {
        // 0.4 kcal and 0.04 g of salt each: both would be shown, and summed, as 0 if rounded first.
        val small = MealIngredient(food(values = mapOf(Nutrient.ENERGY to 4.0, Nutrient.SALT to 0.4)), 10.0)
        val meal = listOf(small, small, small)

        assertEquals(1.2, meal.total(Nutrient.ENERGY).value!!, EXACT)
        assertEquals(0.12, meal.total(Nutrient.SALT).value!!, EXACT)
    }

    @Test
    fun `at the maximum quantity and values, 1 000 ingredients have a finite total`() {
        val values = Nutrient.entries.associateWith { FoodBase.PIECE.limitFor(it) }
        val meal = List(1000) { MealIngredient(food(FoodBase.PIECE, values), MAX_QUANTITY) }

        for (nutrient in Nutrient.entries) {
            assertEquals("$nutrient", NutrientTotal(1e13, 0), meal.total(nutrient))
        }
    }

    @Test
    fun `an archived food keeps counting`() {
        val meal = listOf(MealIngredient(food(values = COMPLETE, archivedAt = Instant.EPOCH), 200.0))

        assertEquals(NutrientTotal(200.0, 0), meal.total(Nutrient.ENERGY))
    }
}
