package io.github.tbltgr.lowcalc.feature.foods

import org.junit.Assert.assertEquals
import org.junit.Test

private const val SUFFIX = " (copie)"

// The room that the suffix leaves for the name.
private const val ROOM = 192

class FoodFormCopyNameTest {
    private fun copyOf(name: String) = copyName(name) { "$it$SUFFIX" }

    @Test
    fun aNameThatFitsIsKeptWhole() {
        assertEquals("Riz$SUFFIX", copyOf(" Riz "))
        assertEquals("a".repeat(ROOM) + SUFFIX, copyOf("a".repeat(ROOM)))
    }

    @Test
    fun aLongerNameIsCutForTheWholeToKeepWithinTwoHundred() {
        val copy = copyOf("a".repeat(200))

        assertEquals("a".repeat(ROOM) + SUFFIX, copy)
        assertEquals(200, copy.length)
    }

    // A pear is two UTF-16 units: half of it would be no character.
    @Test
    fun aCharacterIsNeverCutInTwo() {
        val start = "a".repeat(ROOM - 1)

        assertEquals(start + SUFFIX, copyOf(start + "\uD83C\uDF50" + "b"))
        // An accent written after its letter goes with it.
        assertEquals(start + SUFFIX, copyOf(start + "e\u0301" + "b"))
        // Two people and a child, joined into one picture.
        assertEquals(start + SUFFIX, copyOf(start + "\uD83D\uDC69\u200D\uD83D\uDC67" + "b"))
    }

    @Test
    fun noSpaceIsLeftBeforeTheSuffix() {
        assertEquals("a".repeat(ROOM - 1) + SUFFIX, copyOf("a".repeat(ROOM - 1) + " bcd"))
    }
}
