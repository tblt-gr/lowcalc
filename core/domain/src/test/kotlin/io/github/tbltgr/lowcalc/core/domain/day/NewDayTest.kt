package io.github.tbltgr.lowcalc.core.domain.day

import io.github.tbltgr.lowcalc.core.domain.meal.MealIngredient
import io.github.tbltgr.lowcalc.core.domain.meal.SavedMeal
import io.github.tbltgr.lowcalc.core.domain.meal.food
import io.github.tbltgr.lowcalc.core.domain.schema.SchemaSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class NewDayTest {
    private val porridge =
        SavedMeal(4, "Invented porridge", listOf(MealIngredient(food(), 60.0)), archivedAt = null)
    private val schema =
        listOf(SchemaSlot(2, "Matin", porridge), SchemaSlot(1, "Midi", null), SchemaSlot(3, "Soir", porridge))

    private val filled =
        listOf(
            DaySlot("Matin", added = false, meal = porridge.toDayMeal()),
            DaySlot("Midi", added = false, meal = null),
            DaySlot("Soir", added = false, meal = porridge.toDayMeal()),
        )

    @Test
    fun `from today on, each slot holds a copy of its default meal`() {
        for (date in listOf(DATE, DATE.plusDays(1), DATE.plusYears(1))) {
            assertEquals(Day(date, TARGETS, filled), newDay(date, DATE, TARGETS, schema))
        }
    }

    @Test
    fun `on a past date every slot is empty`() {
        val empty = filled.map { it.copy(meal = null) }

        for (date in listOf(DATE.minusDays(1), DATE.minusYears(1))) {
            assertEquals(Day(date, TARGETS, empty), newDay(date, DATE, TARGETS, schema))
        }
    }

    @Test
    fun `a schema without slot gives a day without slot`() {
        assertEquals(Day(DATE, TARGETS, emptyList()), newDay(DATE, DATE, TARGETS, emptyList()))
    }

    @Test
    fun `changing the schema afterwards changes no day built from it`() {
        val slots = schema.toMutableList()
        val day = newDay(DATE, DATE, TARGETS, slots)

        slots.clear()

        assertEquals(filled, day.slots)
    }
}
