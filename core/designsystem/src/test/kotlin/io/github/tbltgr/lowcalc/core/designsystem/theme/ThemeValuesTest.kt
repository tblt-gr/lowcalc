package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The values the design was approved with. */
@RunWith(RobolectricTestRunner::class)
class ThemeValuesTest {
    @Test
    fun darkColours() {
        assertEquals(
            "151616 1f2120 edece8 a9aaa6 8e908c 343736 93c4a5 0f1c14 b98270 e58a72 93c4a5 558a6a 345442 c4c9c4",
            DarkColors.opaqueHex(),
        )
        assertEquals(Color(0xFFEDECE8).copy(alpha = 0.09f), DarkColors.hairline)
    }

    @Test
    fun lightColours() {
        assertEquals(
            "f1f1ef ffffff 1c1d1c 5a5d59 686b66 e3e4e0 2a6447 ffffff c08a78 b23f2c 1f4b35 6aa283 bfdccb 8a918c",
            LightColors.opaqueHex(),
        )
        assertEquals(Color(0xFF1C1D1C).copy(alpha = 0.10f), LightColors.hairline)
    }

    @Test
    fun typeScale() {
        val styles = with(Typography) { listOf(figure, title, body, bodyRegular, label, caption) }

        assertEquals(
            listOf("30/600", "18/600", "15/500", "15/400", "13/400", "11/400"),
            styles.map { "${it.fontSize.value.toInt()}/${it.fontWeight?.weight}" },
        )
        assertEquals(List(styles.size) { null }, styles.map { it.fontFeatureSettings })
    }

    @Test
    fun dimensions() {
        val spacing = with(Spacing) { listOf(xxs, xs, sm, md, lg, xl, xxl) }
        val sizes =
            with(Sizes) {
                listOf(touchTarget, headerHeight, rowMinHeight, navHeight, icon, indicator, swipeThreshold, shortScreen)
            }

        assertEquals(listOf(4, 8, 12, 16, 20, 24, 32), spacing.map { it.value.toInt() })
        assertEquals(listOf(48, 60, 60, 64, 20, 2, 96, 400), sizes.map { it.value.toInt() })
        assertEquals(1, Sizes.hairline.value.toInt())
        assertEquals(16.sp, Sizes.figureIcon)
    }

    @Test
    fun radii() {
        val radii = with(Shapes) { listOf(surface, control, sheet, bar) }.map { it.radii() }

        assertEquals(listOf("8 8 8 8", "6 6 6 6", "10 10 0 0", "1 1 1 1"), radii)
    }

    // Points of cubic-bezier(.2, .8, .2, 1): a linear easing would give 0.25 and 0.5.
    @Test
    fun easing() {
        val easing = readInTheme(dark = true) { LowCalcTheme.motion.easing }

        assertEquals(0.7673f, easing.transform(0.25f), 0.001f)
        assertEquals(0.9461f, easing.transform(0.5f), 0.001f)
    }

    private fun LowCalcColors.opaqueHex(): String {
        val colours =
            listOf(
                background,
                surface,
                textPrimary,
                textSecondary,
                textMuted,
                track,
                accent,
                onAccent,
                surplus,
                destructive,
            ) + meals
        return colours.joinToString(" ") { "%06x".format(it.toArgb() and 0xFFFFFF) }
    }
}
