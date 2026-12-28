package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalLowCalcColors = staticCompositionLocalOf<LowCalcColors> { missingTheme() }
private val LocalLowCalcTypography = staticCompositionLocalOf<LowCalcTypography> { missingTheme() }
private val LocalLowCalcSpacing = staticCompositionLocalOf<LowCalcSpacing> { missingTheme() }
private val LocalLowCalcSizes = staticCompositionLocalOf<LowCalcSizes> { missingTheme() }
private val LocalLowCalcShapes = staticCompositionLocalOf<LowCalcShapes> { missingTheme() }
private val LocalLowCalcMotion = staticCompositionLocalOf<LowCalcMotion> { missingTheme() }

private fun missingTheme(): Nothing = error("No LowCalcTheme above this composable")

/** The only access to the visual values of the app, inside [LowCalcTheme]. */
object LowCalcTheme {
    val colors: LowCalcColors
        @Composable @ReadOnlyComposable
        get() = LocalLowCalcColors.current

    val typography: LowCalcTypography
        @Composable @ReadOnlyComposable
        get() = LocalLowCalcTypography.current

    val spacing: LowCalcSpacing
        @Composable @ReadOnlyComposable
        get() = LocalLowCalcSpacing.current

    val sizes: LowCalcSizes
        @Composable @ReadOnlyComposable
        get() = LocalLowCalcSizes.current

    val shapes: LowCalcShapes
        @Composable @ReadOnlyComposable
        get() = LocalLowCalcShapes.current

    val motion: LowCalcMotion
        @Composable @ReadOnlyComposable
        get() = LocalLowCalcMotion.current
}

@Composable
fun LowCalcTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(
        LocalLowCalcColors provides colors,
        LocalLowCalcTypography provides Typography,
        LocalLowCalcSpacing provides Spacing,
        LocalLowCalcSizes provides Sizes,
        LocalLowCalcShapes provides Shapes,
        LocalLowCalcMotion provides systemMotion(),
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme(colors, inverse = if (darkTheme) LightColors else DarkColors),
            typography = materialTypography(Typography),
            shapes = materialShapes(Shapes),
        ) {
            // MaterialTheme leaves the content colour black, whatever the theme.
            CompositionLocalProvider(LocalContentColor provides colors.textPrimary, content = content)
        }
    }
}
