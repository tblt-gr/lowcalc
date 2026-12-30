package io.github.tbltgr.lowcalc.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FiguresTest {
    @Test
    fun anUnknownValueIsADashAndZeroIsZero() {
        assertEquals("–", formatFigure(null))
        assertEquals("–", formatFigure(null, decimals = 2))
        assertEquals("0", formatFigure(0.0))
    }

    @Test
    fun decimalsAreWrittenAfterACommaAsManyAsAsked() {
        assertEquals("40,08", formatFigure(40.08, decimals = 2))
        assertEquals("40,00", formatFigure(40.0, decimals = 2))
        assertEquals("0,5", formatFigure(0.5, decimals = 1))
        assertEquals("-3,2", formatFigure(-3.2, decimals = 1))
    }

    @Test
    fun thousandsAreSeparatedByANarrowNoBreakSpace() {
        assertEquals("999", formatFigure(999.0))
        assertEquals("1\u202F000", formatFigure(1000.0))
        assertEquals("12\u202F345\u202F678,5", formatFigure(12345678.5, decimals = 1))
        assertEquals("-1\u202F000", formatFigure(-1000.0))
    }

    @Test
    fun zeroIsNeverNegative() {
        assertEquals("0", formatFigure(-0.0))
        assertEquals("0", formatFigure(-0.4))
        assertEquals("0,0", formatFigure(-0.0, decimals = 1))
    }

    @Test
    fun aValueThatIsNotANumberIsUnknown() {
        assertEquals("–", formatFigure(Double.NaN))
        assertEquals("–", formatFigure(Double.POSITIVE_INFINITY))
    }

    @Test
    fun theLocaleOfThePhoneChangesNothing() {
        val before = Locale.getDefault()
        try {
            listOf("en-US", "de-CH", "ar-EG").forEach { tag ->
                Locale.setDefault(Locale.forLanguageTag(tag))
                assertEquals(tag, "1\u202F234,50", formatFigure(1234.5, decimals = 2))
            }
        } finally {
            Locale.setDefault(before)
        }
    }
}
