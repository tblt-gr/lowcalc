package io.github.tbltgr.lowcalc.core.domain.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class ScannedNameTest {
    @Test
    fun `an ordinary name is kept as it is, accents, emoji and other scripts included`() {
        for (name in listOf(
            "Flocons d’essai",
            "Crème brûlée 100 %",
            "\u8c46\u8150",
            "Essai \uD83E\uDD5B \u2764\uFE0F",
        )) {
            assertEquals(name, cleanProductName(name))
        }
    }

    @Test
    fun `control and invisible characters become one space`() {
        val invisible =
            listOf(
                "\u0000",
                "\t",
                "\r\n",
                "\u007F",
                "\u0085",
                "\u00A0",
                "\u2028",
                "\u2029",
                "\u2800",
                "\u3164",
                // Half of a surrogate pair.
                "\uD800",
            )
        for (character in invisible) {
            val code = character.map { it.code.toString(16) }.toString()

            assertEquals(code, "Essai lait", cleanProductName("Essai${character}lait"))
            assertEquals(code, "Essai lait", cleanProductName("Essai $character$character lait"))
        }
    }

    @Test
    fun `format characters, and what cannot be stored, are removed`() {
        val removed =
            listOf(
                "\u00AD",
                "\u061C",
                "\u200B",
                "\u200D",
                "\u200E",
                "\u202E",
                "\u2060",
                "\u2066",
                "\uFEFF",
                // A tag character, outside the first plane.
                "\uDB40\uDC41",
                "\uFFFE",
                "\uFFFF",
            )
        for (character in removed) {
            val code = character.map { it.code.toString(16) }.toString()

            assertEquals(code, "chocolat", cleanProductName("choco${character}lat"))
            assertEquals(code, "choco lat", cleanProductName("choco $character$character lat"))
            assertEquals(code, null, cleanProductName(character))
        }
    }

    @Test
    fun `a name is trimmed`() {
        assertEquals("Essai", cleanProductName("  \u200B Essai \u202C\n "))
    }

    @Test
    fun `a name with nothing to see is none`() {
        for (name in listOf("", "   ", "\u200B\u200B", "\u202E \u202C", "\u3164", "\uFE0F", "\u0301\u0301")) {
            assertEquals(null, cleanProductName(name))
        }
    }

    @Test
    fun `a name has 200 characters at most`() {
        assertEquals("a".repeat(200), cleanProductName("a".repeat(200)))
        assertEquals("a".repeat(200), cleanProductName("a".repeat(201)))
        assertEquals("a".repeat(199), cleanProductName("a".repeat(199) + " b"))
    }

    @Test
    fun `no character is cut in two`() {
        // A surrogate pair, then a letter with its combining accent, each across the limit.
        for (last in listOf("\uD83E\uDD5B", "e\u0301")) {
            assertEquals("a".repeat(199), cleanProductName("a".repeat(199) + last))
            assertEquals("a".repeat(198) + last, cleanProductName("a".repeat(198) + last + "b"))
        }
    }
}
