package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ContrastTest {
    private val themes = mapOf("dark" to DarkColors, "light" to LightColors)

    @Test
    fun formulaMatchesTheWcagBounds() {
        assertEquals(21.0, contrast(Color.White, Color.Black), 0.001)
        assertEquals(1.0, contrast(Color.White, Color.White), 0.001)
    }

    @Test
    fun textColoursReachTheMinimumOnBackgroundAndSurface() {
        themes.forEach { (theme, colors) ->
            val texts =
                mapOf(
                    "textPrimary" to colors.textPrimary,
                    "textSecondary" to colors.textSecondary,
                    "textMuted" to colors.textMuted,
                    "accent" to colors.accent,
                    "destructive" to colors.destructive,
                )
            val fills = mapOf("background" to colors.background, "surface" to colors.surface)
            texts.forEach { (textName, text) ->
                fills.forEach { (fillName, fill) -> assertReadable("$theme $textName on $fillName", text, fill) }
            }
        }
    }

    @Test
    fun onAccentReachesTheMinimumOnAccent() {
        themes.forEach { (theme, colors) ->
            assertReadable("$theme onAccent on accent", colors.onAccent, colors.accent)
        }
    }

    @Test
    fun textOnAFillOfItsOwnReachesTheMinimum() {
        themes.forEach { (theme, colors) ->
            // The neutral action behind a row, the button that dismisses a sheet.
            assertReadable("$theme textPrimary on track", colors.textPrimary, colors.track)
            // The destructive action and button.
            assertReadable("$theme surface on destructive", colors.surface, colors.destructive)
        }
    }

    // The undo message, in the colours of the Material theme that it takes.
    @Test
    fun invertedTextReachesTheMinimum() {
        listOf("dark" to (DarkColors to LightColors), "light" to (LightColors to DarkColors)).forEach { (theme, pair) ->
            val scheme = materialColorScheme(pair.first, inverse = pair.second)
            val fill = scheme.inverseSurface
            assertReadable("$theme inverseOnSurface on inverseSurface", scheme.inverseOnSurface, fill)
            assertReadable("$theme inversePrimary on inverseSurface", scheme.inversePrimary, fill)
        }
    }

    @Test
    fun eachThemeHasFourMealShades() {
        themes.values.forEach { assertEquals(4, it.meals.size) }
    }

    private fun assertReadable(
        pair: String,
        text: Color,
        fill: Color,
    ) {
        assertEquals("$pair: a translucent colour has no contrast of its own", 1f, text.alpha)
        val ratio = contrast(text, fill)
        println("$pair ${"%.2f".format(ratio)}")
        assertTrue("$pair is $ratio:1", ratio >= MINIMUM)
    }

    // https://www.w3.org/TR/WCAG22/#dfn-contrast-ratio
    private fun contrast(
        first: Color,
        second: Color,
    ): Double {
        val (darker, lighter) = listOf(luminance(first), luminance(second)).sorted()
        return (lighter + FLARE) / (darker + FLARE)
    }

    private fun luminance(color: Color): Double =
        0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)

    private fun linear(channel: Float): Double =
        if (channel <= 0.04045f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    private companion object {
        const val MINIMUM = 4.5
        const val FLARE = 0.05
    }
}
