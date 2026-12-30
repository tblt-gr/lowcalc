package io.github.tbltgr.lowcalc.core.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class NormalizeNameTest {
    private fun assertNormalizes(vararg cases: Pair<String, String>) {
        for ((name, expected) in cases) {
            assertEquals("'$name'", expected, normalizeName(name))
        }
    }

    @Test
    fun `a name is trimmed, in lower case, without accents and with single spaces`() {
        assertNormalizes(
            "  Œufs   Brouillés " to "oeufs brouilles",
            "CRÈME Brûlée à l'Ancienne" to "creme brulee a l'ancienne",
            "Maïs, pêche et façon Noël" to "mais, peche et facon noel",
            "Yaourt 0 % (x4)" to "yaourt 0 % (x4)",
            "" to "",
            "   " to "",
        )
    }

    @Test
    fun `decomposed accents are removed too`() {
        assertNormalizes(
            "Pure\u0301e" to "puree",
            "E\u0301CRAS\u00C9" to "ecrase",
        )
    }

    @Test
    fun `ligatures and the typographic apostrophe are spelled out`() {
        assertNormalizes(
            "œuf ŒUF" to "oeuf oeuf",
            "Ex æquo ÆQUO" to "ex aequo aequo",
            "\u01FD" to "ae",
            "Huile d\u2019olive" to "huile d'olive",
        )
    }

    @Test
    fun `tabs, line breaks and no-break spaces are spaces`() {
        assertNormalizes(
            "\u00A0Pain\u00A0\u00A0complet\u202F" to "pain complet",
            "pain\t\ncomplet" to "pain complet",
            "pain\u2007 \u3000complet" to "pain complet",
        )
    }

    @Test
    fun `the language of the phone changes nothing`() {
        val previous = Locale.getDefault()
        try {
            // Turkish lowers I to a dotless i.
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))

            assertNormalizes("RIZ ITALIEN" to "riz italien", "\u0130LE" to "ile")
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `a normalised name is left as it is`() {
        val once = normalizeName("  Bœuf   à l’Étouffée \u0130 ")

        assertEquals(once, normalizeName(once))
    }

    @Test
    fun `marks that are not accents are kept`() {
        // The voicing mark changes the syllable: ga is not ka.
        assertNormalizes("\u304C" to "\u304B\u3099")
    }
}
