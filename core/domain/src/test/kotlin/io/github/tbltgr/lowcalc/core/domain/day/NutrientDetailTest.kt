package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.nutrition.Nutrient
import io.github.tbltgr.lowcalc.core.domain.nutrition.NutrientTotal
import org.junit.Assert.assertEquals
import org.junit.Test

private const val EXACT = 1e-12

class NutrientDetailTest {
    private fun fiber(
        grams: Double,
        name: String,
        foodId: Long? = null,
    ) = item(Nutrient.FIBER to grams, name = name, foodId = foodId)

    private fun unknown(
        name: String,
        foodId: Long? = null,
    ) = item(name = name, foodId = foodId)

    private fun detail(vararg items: DayItem) = day(slot("Matin", *items)).detail(Nutrient.FIBER)

    @Test
    fun `a food eaten in two meals counts once, with its two amounts`() {
        val day =
            day(
                slot("Matin", fiber(2.0, "Invented bread", foodId = 1), fiber(3.0, "Invented pear", foodId = 2)),
                slot("Soir", fiber(2.5, "Invented bread", foodId = 1)),
            )

        val detail = day.detail(Nutrient.FIBER)

        assertEquals(listOf(FoodAmount("Invented bread", 4.5), FoodAmount("Invented pear", 3.0)), detail.top)
        assertEquals(NutrientTotal(7.5, 0), detail.total)
        assertEquals(0, detail.unknownFoods)
    }

    @Test
    fun `a renamed food is one food, under the name of the last`() {
        val detail = detail(fiber(2.0, "Invented loaf", foodId = 1), fiber(2.0, "Invented bread", foodId = 1))

        assertEquals(listOf(FoodAmount("Invented bread", 4.0)), detail.top)
    }

    @Test
    fun `two foods of the same name stay two`() {
        val detail = detail(fiber(2.0, "Invented bread", foodId = 1), fiber(3.0, "Invented bread", foodId = 2))

        assertEquals(listOf(FoodAmount("Invented bread", 3.0), FoodAmount("Invented bread", 2.0)), detail.top)
    }

    @Test
    fun `an item with a food and one without stay two, even under the same name`() {
        val detail = detail(fiber(2.0, "Invented bread", foodId = 1), fiber(3.0, "Invented bread"))

        assertEquals(listOf(FoodAmount("Invented bread", 3.0), FoodAmount("Invented bread", 2.0)), detail.top)
    }

    @Test
    fun `without a food, items of the same normalised name are the same food`() {
        val detail = detail(fiber(2.0, "Pâté inventé"), fiber(3.0, "  pate  INVENTE "))

        assertEquals(listOf(FoodAmount("  pate  INVENTE ", 5.0)), detail.top)
    }

    @Test
    fun `at most 5 foods, the largest first`() {
        val items = (1..6).map { fiber(it.toDouble(), "Invented food $it", foodId = it.toLong()) }

        val detail = detail(*items.toTypedArray())

        val expected = (6 downTo 2).map { FoodAmount("Invented food $it", it.toDouble()) }
        assertEquals(expected, detail.top)
        assertEquals(NutrientTotal(21.0, 0), detail.total)
    }

    @Test
    fun `equal amounts come by normalised name`() {
        val detail = detail(fiber(1.0, "Figue"), fiber(1.0, "éclair"), fiber(1.0, "Datte"))

        assertEquals(listOf("Datte", "éclair", "Figue"), detail.top.map { it.name })
    }

    @Test
    fun `a food whose amount displays as 0 is left out`() {
        val detail = detail(fiber(0.5, "Invented leaf"), fiber(0.4, "Invented trace"), fiber(0.0, "Invented oil"))

        assertEquals(listOf(FoodAmount("Invented leaf", 0.5)), detail.top)
        assertEquals(0.9, detail.total.value!!, EXACT)
    }

    @Test
    fun `salt is displayed to a tenth, so a tenth of a gram is kept`() {
        val day = day(slot("Matin", item(Nutrient.SALT to 0.1), item(Nutrient.SALT to 0.04, name = "Invented trace")))

        assertEquals(listOf(FoodAmount("Invented rice", 0.1)), day.detail(Nutrient.SALT).top)
    }

    @Test
    fun `the amounts of a food are summed before they are rounded`() {
        val detail = detail(fiber(0.4, "Invented trace"), fiber(0.4, "Invented trace"), fiber(0.4, "Invented trace"))

        assertEquals(1.2, detail.top.single().amount, EXACT)
    }

    @Test
    fun `with every value unknown, the total has no value`() {
        val detail = detail(unknown("Invented bread"), unknown("Invented pear"))

        assertEquals(NutrientDetail(NutrientTotal(null, 2), emptyList(), unknownFoods = 2), detail)
    }

    @Test
    fun `an unknown food eaten twice is one food`() {
        val detail = detail(unknown("Invented bread", foodId = 1), unknown("Invented loaf", foodId = 1))

        assertEquals(1, detail.unknownFoods)
        assertEquals(NutrientTotal(null, 2), detail.total)
    }

    @Test
    fun `a food known in one meal and not in another counts its known amount and as unknown`() {
        val detail = detail(fiber(2.0, "Invented bread", foodId = 1), unknown("Invented bread", foodId = 1))

        assertEquals(NutrientDetail(NutrientTotal(2.0, 1), listOf(FoodAmount("Invented bread", 2.0)), 1), detail)
    }

    @Test
    fun `a day without food has a total of 0 and no food`() {
        assertEquals(NutrientDetail(NutrientTotal(0.0, 0), emptyList(), 0), day(slot("Matin")).detail(Nutrient.FIBER))
    }
}
