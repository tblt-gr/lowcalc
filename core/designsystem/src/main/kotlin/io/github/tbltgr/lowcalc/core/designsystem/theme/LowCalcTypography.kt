package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import io.github.tbltgr.lowcalc.core.designsystem.R

@Immutable
data class LowCalcTypography(
    val figure: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val bodyRegular: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
)

// One variable file: each weight is a setting of its weight axis, not a file of its own.
private val SchibstedGrotesk =
    FontFamily(
        listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map { weight ->
            Font(
                resId = R.font.schibsted_grotesk,
                weight = weight,
                variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
            )
        },
    )

private fun style(
    size: TextUnit,
    weight: FontWeight,
) = TextStyle(
    fontFamily = SchibstedGrotesk,
    fontSize = size,
    fontWeight = weight,
)

internal val Typography =
    LowCalcTypography(
        figure = style(30.sp, FontWeight.SemiBold),
        title = style(18.sp, FontWeight.SemiBold),
        body = style(15.sp, FontWeight.Medium),
        bodyRegular = style(15.sp, FontWeight.Normal),
        label = style(13.sp, FontWeight.Normal),
        caption = style(11.sp, FontWeight.Normal),
    )

private val Digits = Regex("[0-9]+")

/**
 * For figures that line up in a column: every digit takes the same width. Only the digits, since
 * in this font the tabular feature widens `,` `.` `:` and `;` to the width of a digit too.
 */
fun tabularDigits(text: String): AnnotatedString =
    buildAnnotatedString {
        append(text)
        Digits.findAll(text).forEach {
            addStyle(SpanStyle(fontFeatureSettings = "tnum"), it.range.first, it.range.last + 1)
        }
    }
