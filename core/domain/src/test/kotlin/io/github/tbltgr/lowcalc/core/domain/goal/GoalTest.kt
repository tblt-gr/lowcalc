package io.github.tbltgr.lowcalc.core.domain.goal

import io.github.tbltgr.lowcalc.core.domain.goal.GoalProblem.BlankName
import io.github.tbltgr.lowcalc.core.domain.goal.GoalProblem.NameTooLong
import org.junit.Assert.assertEquals
import org.junit.Test

class GoalTest {
    private val settings = GoalSettings(adjustment = 0.0, proteinPerKg = 2.0, fatPerKg = 1.0)

    // One character, two UTF-16 units.
    private val apple = "\uD83C\uDF4E"

    private fun problems(name: String) = GoalDraft(name, settings).problems()

    @Test
    fun `a goal needs a name that is not blank once stored`() {
        assertEquals(emptySet<GoalProblem>(), problems("Sèche"))
        for (name in listOf("", "   ", "\uFEFF \uFFFF", "\uD800")) {
            assertEquals("'$name'", setOf(BlankName), problems(name))
        }
    }

    @Test
    fun `a name has at most 40 UTF-16 units once stored`() {
        assertEquals(40, MAX_GOAL_NAME_LENGTH)
        assertEquals(emptySet<GoalProblem>(), problems("a".repeat(40)))
        assertEquals(emptySet<GoalProblem>(), problems("  ${"a".repeat(40)}\uFEFF  "))
        assertEquals(setOf(NameTooLong), problems("a".repeat(41)))
        assertEquals(emptySet<GoalProblem>(), problems(apple.repeat(20)))
        assertEquals(setOf(NameTooLong), problems(apple.repeat(20) + "a"))
    }

    @Test
    fun `a copy takes the first free number from 2`() {
        assertEquals("Sèche 2", copiedGoalName("Sèche", listOf("Sèche")))
        assertEquals("Sèche 3", copiedGoalName("Sèche", listOf("Sèche", "Sèche 2")))
        assertEquals("Sèche 2", copiedGoalName("Sèche", listOf("Sèche", "Sèche 3")))
        assertEquals("Prise de masse 2", copiedGoalName("Prise de masse", emptyList()))
    }

    @Test
    fun `the final number of a name is replaced, not followed by another`() {
        assertEquals("Sèche 3", copiedGoalName("Sèche 2", listOf("Sèche", "Sèche 2")))
        assertEquals("Sèche 2", copiedGoalName("Sèche 7", listOf("Sèche 7")))
        assertEquals("Sèche 2", copiedGoalName("Sèche 1", listOf("Sèche 1")))
        // The name itself is taken, even when the list leaves it out.
        assertEquals("Sèche 3", copiedGoalName("Sèche 2", emptyList()))
    }

    @Test
    fun `a final number of several digits is replaced whole`() {
        assertEquals("Sèche 2", copiedGoalName("Sèche 12", listOf("Sèche 12")))
        assertEquals("Sèche 11", copiedGoalName("Sèche 10", (2..10).map { "Sèche $it" }))
    }

    @Test
    fun `a no-break space separates a final number too`() {
        for (space in listOf("\u00A0", "\u202F")) {
            assertEquals("U+${space[0].code.toString(16)}", "Sèche 2", copiedGoalName("Sèche${space}7", emptyList()))
        }
    }

    @Test
    fun `digits that are part of a word or the whole name are not a final number`() {
        assertEquals("Bloc B12 2", copiedGoalName("Bloc B12", emptyList()))
        assertEquals("2030 2", copiedGoalName("2030", emptyList()))
    }

    @Test
    fun `the base of a long name is cut so that the copy has at most 40 units`() {
        val name = "a".repeat(40)
        val second = "a".repeat(38) + " 2"

        assertEquals(second, copiedGoalName(name, listOf(name)))
        assertEquals("a".repeat(38) + " 3", copiedGoalName(name, listOf(name, second)))
        assertEquals("a".repeat(38) + " 3", copiedGoalName(second, listOf(name, second)))
        val upToNine = (2..9).map { "a".repeat(38) + " $it" }
        assertEquals("a".repeat(37) + " 10", copiedGoalName(name, upToNine))
    }

    @Test
    fun `a cut keeps neither half a character nor a double space`() {
        assertEquals("a" + apple.repeat(18) + " 2", copiedGoalName("a" + apple.repeat(19), emptyList()))
        assertEquals("a".repeat(37) + " 2", copiedGoalName("a".repeat(37) + " bc", emptyList()))
    }

    @Test
    fun `a cut keeps no part of a character made of several code points`() {
        // A flag of two code points, then a letter with its combining accent, each across the limit.
        val flag = "\uD83C\uDDEB\uD83C\uDDF7"
        assertEquals("a".repeat(36) + " 2", copiedGoalName("a".repeat(36) + flag, emptyList()))
        assertEquals("a".repeat(37) + " 2", copiedGoalName("a".repeat(37) + "e\u0301b", emptyList()))
        // Nothing of a single character longer than the room can stay.
        assertEquals("2", copiedGoalName("e" + "\u0301".repeat(39), emptyList()))
    }
}
