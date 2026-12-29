package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class LowCalcColors(
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val hairline: Color,
    val track: Color,
    val accent: Color,
    val onAccent: Color,
    val surplus: Color,
    val destructive: Color,
    /** Shades of the meals of a day, in order. */
    val meals: List<Color>,
)

val DarkColors =
    LowCalcColors(
        background = Color(0xFF151616),
        surface = Color(0xFF1F2120),
        textPrimary = Color(0xFFEDECE8),
        textSecondary = Color(0xFFA9AAA6),
        textMuted = Color(0xFF8E908C),
        hairline = Color(0xFFEDECE8).copy(alpha = 0.09f),
        track = Color(0xFF343736),
        accent = Color(0xFF93C4A5),
        onAccent = Color(0xFF0F1C14),
        surplus = Color(0xFFB98270),
        destructive = Color(0xFFE58A72),
        meals = listOf(Color(0xFF93C4A5), Color(0xFF558A6A), Color(0xFF345442), Color(0xFFC4C9C4)),
    )

val LightColors =
    LowCalcColors(
        background = Color(0xFFF1F1EF),
        surface = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF1C1D1C),
        textSecondary = Color(0xFF5A5D59),
        textMuted = Color(0xFF686B66),
        hairline = Color(0xFF1C1D1C).copy(alpha = 0.10f),
        track = Color(0xFFE3E4E0),
        accent = Color(0xFF2A6447),
        onAccent = Color(0xFFFFFFFF),
        surplus = Color(0xFFC08A78),
        destructive = Color(0xFFB23F2C),
        meals = listOf(Color(0xFF1F4B35), Color(0xFF6AA283), Color(0xFFBFDCCB), Color(0xFF8A918C)),
    )
