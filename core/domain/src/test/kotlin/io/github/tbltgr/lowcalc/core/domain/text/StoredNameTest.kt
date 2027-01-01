package io.github.tbltgr.lowcalc.core.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

private val SURROGATES = 0xD800..0xDFFF

/** The white space that `docs/backup-format.md` lists. */
private val WHITE_SPACE =
    listOf(0x9..0xD, 0x1C..0x20, 0xA0..0xA0, 0x1680..0x1680, 0x2000..0x200A) +
        listOf(0x2028..0x2029, 0x202F..0x202F, 0x205F..0x205F, 0x3000..0x3000)

class StoredNameTest {
    @Test
    fun `what the database would change or drop is removed wherever it is`() {
        for (unit in listOf("\uFEFF", "\uFFFE", "\uFFFF", "\uD800", "\uDBFF", "\uDC00", "\uDFFF")) {
            val code = unit.first().code.toString(16)

            assertEquals(code, "ab", storedName("${unit}a$unit${unit}b$unit"))
            assertEquals(code, "a b", storedName("a $unit b").replace("  ", " "))
        }
    }

    @Test
    fun `a pair of surrogates is a character, and halves do not make one once something is removed`() {
        assertEquals("a\uD83E\uDD5B", storedName("a\uD83E\uDD5B"))
        assertEquals("a", storedName("\uD83E\uFEFFa\uDD5B"))
        assertEquals("", storedName("\uD83E\uFFFE\uDD5B"))
    }

    @Test
    fun `it is trimmed once they are removed`() {
        assertEquals("Flocons  d’avoine", storedName("\uFEFF \u00A0Flocons  d’avoine\u3000\uFFFF "))
        // Kept: characters that are not white space, and everything inside.
        assertEquals("\u200B\u0000a\nb\u0085\u180E", storedName(" \u200B\u0000a\nb\u0085\u180E "))
    }

    @Test
    fun `of one code unit, nothing is left for white space and what is removed, and only for them`() {
        val removed = SURROGATES.toList() + 0xFEFF + 0xFFFE + 0xFFFF
        val expected = (WHITE_SPACE.flatten() + removed).toSortedSet()

        val empty = (0..0xFFFF).filter { storedName(it.toChar().toString()).isEmpty() }

        assertEquals(expected.toList(), empty)
    }
}

private fun List<IntRange>.flatten() = flatMap { it.toList() }
