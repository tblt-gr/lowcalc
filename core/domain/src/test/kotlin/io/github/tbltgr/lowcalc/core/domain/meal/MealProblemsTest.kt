package io.github.tbltgr.lowcalc.core.domain.meal

import io.github.tbltgr.lowcalc.core.domain.food.COMPLETE
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class MealProblemsTest {
    private val none = emptySet<MealProblem>()
    private val oats = MealIngredient(food(), 80.0)

    private fun draft(
        vararg ingredients: MealIngredient,
        name: String = "Invented breakfast",
    ) = SavedMealDraft(name, ingredients.toList())

    @Test
    fun `a meal with a name and an ingredient has no problem`() {
        assertEquals(none, draft(oats).problems())
    }

    @Test
    fun `a blank name is refused`() {
        // The last two are a no-break space and a narrow no-break space.
        for (name in listOf("", "   ", "\t\n", "\u00A0", " \u202F ")) {
            assertEquals("'$name'", setOf(MealProblem.BlankName), draft(oats, name = name).problems())
        }
    }

    @Test
    fun `a meal without an ingredient is refused`() {
        assertEquals(setOf(MealProblem.NoIngredient), draft().problems())
    }

    @Test
    fun `a quantity that is not a finite number above 0 is refused at its place`() {
        val refused = listOf(0.0, -0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)

        for (quantity in refused) {
            assertEquals(
                "$quantity",
                setOf(MealProblem.InvalidQuantity(1)),
                draft(oats, oats.copy(quantity = quantity)).problems(),
            )
        }
    }

    @Test
    fun `any finite quantity above 0 is accepted`() {
        for (quantity in listOf(Double.MIN_VALUE, 0.5, 2000.0)) {
            assertEquals("$quantity", none, draft(oats.copy(quantity = quantity)).problems())
        }
    }

    @Test
    fun `an incomplete food is refused at its place`() {
        for (nutrient in COMPLETE.keys) {
            val incomplete = MealIngredient(food(values = COMPLETE - nutrient), 80.0)

            assertEquals("$nutrient", setOf(MealProblem.IncompleteFood(1)), draft(oats, incomplete).problems())
        }
    }

    @Test
    fun `every problem is reported at once, with the place of each ingredient`() {
        val incomplete = food(values = emptyMap())

        assertEquals(
            setOf(
                MealProblem.BlankName,
                MealProblem.InvalidQuantity(0),
                MealProblem.IncompleteFood(2),
                MealProblem.InvalidQuantity(3),
                MealProblem.IncompleteFood(3),
            ),
            draft(
                oats.copy(quantity = Double.NaN),
                oats,
                MealIngredient(incomplete, 80.0),
                MealIngredient(incomplete, 0.0),
                name = " ",
            ).problems(),
        )
        assertEquals(
            setOf(MealProblem.BlankName, MealProblem.NoIngredient),
            draft(name = "").problems(),
        )
    }

    @Test
    fun `a food may appear twice`() {
        assertEquals(none, draft(oats, oats).problems())
    }

    @Test
    fun `an archived food may stay in a meal`() {
        assertEquals(none, draft(MealIngredient(food(archivedAt = Instant.EPOCH), 80.0)).problems())
    }
}
