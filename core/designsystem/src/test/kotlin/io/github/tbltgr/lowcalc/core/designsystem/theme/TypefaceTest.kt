package io.github.tbltgr.lowcalc.core.designsystem.theme

import android.app.Application
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphIntrinsics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 37])
class TypefaceTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()

    @Test
    fun eachWeightOfTheVariableFileIsApplied() {
        val widths =
            with(Typography) { listOf(bodyRegular, body, body.copy(fontWeight = title.fontWeight)) }
                .map { width("Fromage blanc et fruits", it) }

        assertTrue("Widths do not grow with the weight: $widths", widths[0] < widths[1] && widths[1] < widths[2])
    }

    // In this font a tabular comma or period is as wide as a figure: far too wide inside a sentence.
    @Test
    fun textKeepsItsNaturalPunctuation() {
        with(Typography) { listOf(figure, title, body, bodyRegular, label, caption) }.forEach { style ->
            listOf(",", ".", ":", ";").forEach { mark ->
                assertTrue(
                    "Wide \"$mark\" at ${style.fontSize}",
                    width(mark.repeat(10), style) < width("0".repeat(10), style) / 2,
                )
            }
        }
    }

    @Test
    fun tabularDigitsGivesEveryDigitTheSameWidth() {
        styles().forEach { style ->
            assertNotEquals(width("1111111111", style), width("0000000000", style), 0.01f)
            assertEquals(
                width(tabularDigits("1111111111"), style),
                width(tabularDigits("0000000000"), style),
                0.01f,
            )
        }
    }

    @Test
    fun tabularDigitsLeavesPunctuationAndSpacesAsTheyAre() {
        styles().forEach { style ->
            listOf(",", ".", " ", "\u202F").forEach { mark ->
                val marks = mark.repeat(10)
                assertEquals(width(marks, style), width(tabularDigits(marks), style), 0.01f)
            }
        }
        assertEquals("1\u202F040,08 g", tabularDigits("1\u202F040,08 g").text)
        assertEquals(
            listOf("1", "040", "08"),
            tabularDigits("1\u202F040,08 g").run { spanStyles.map { text.substring(it.start, it.end) } },
        )
    }

    private fun styles() = with(Typography) { listOf(figure, title, body, bodyRegular, label, caption) }

    private fun width(
        text: String,
        style: TextStyle,
    ) = width(AnnotatedString(text), style)

    private fun width(
        text: AnnotatedString,
        style: TextStyle,
    ) = ParagraphIntrinsics(
        text = text.text,
        style = style,
        annotations = text.spanStyles,
        placeholders = emptyList(),
        softWrap = false,
        defaultLocaleList = LocaleList("fr-FR"),
        density = Density(context),
        fontFamilyResolver = createFontFamilyResolver(context),
    ).maxIntrinsicWidth
}
