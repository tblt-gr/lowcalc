package io.github.tbltgr.lowcalc.core.domain.schema

import org.junit.Assert.assertEquals
import org.junit.Test

class SlotNameTest {
    private fun problem(
        name: String,
        vararg others: String,
    ) = slotNameProblem(name, others.toList())

    @Test
    fun `a name that no other slot has is accepted`() {
        assertEquals(null, problem("Goûter", "Dîner"))
    }

    @Test
    fun `a name that is empty once stored is blank`() {
        for (name in listOf("", "   ", "\u00A0", "\uFEFF", " \uD800 ")) {
            assertEquals(name, SlotNameProblem.BLANK, problem(name))
        }
    }

    @Test
    fun `a name has at most 40 characters as it is stored`() {
        assertEquals(null, problem("a".repeat(MAX_SLOT_NAME_LENGTH)))
        assertEquals(null, problem("  " + "a".repeat(40) + "\uFEFF "))
        assertEquals(SlotNameProblem.TOO_LONG, problem("a".repeat(41)))
    }

    @Test
    fun `the characters of a name are counted in UTF-16 units`() {
        // An apple, one code point made of two units.
        val apple = "\uD83C\uDF4E"

        assertEquals(null, problem(apple.repeat(20)))
        assertEquals(SlotNameProblem.TOO_LONG, problem(apple.repeat(21)))
    }

    @Test
    fun `names are the same whatever their case, accents and spaces`() {
        assertEquals(SlotNameProblem.TAKEN, problem("  diner ", "Dîner"))
        assertEquals(SlotNameProblem.TAKEN, problem("DÎNER", "Collation", "diner"))
        assertEquals(SlotNameProblem.TAKEN, problem("En\u00A0 cas", "En cas"))
    }

    @Test
    fun `a name is compared as it is stored`() {
        assertEquals(SlotNameProblem.TAKEN, problem("Dî\uFEFFner", "Dîner"))
    }
}
