package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography

// Material components read their own theme. Every role is set from ours, so that none of the
// Material defaults shows. The constructor, unlike lightColorScheme(), has no default to fall back on.
internal fun materialColorScheme(
    colors: LowCalcColors,
    inverse: LowCalcColors,
) = ColorScheme(
    primary = colors.accent,
    onPrimary = colors.onAccent,
    primaryContainer = colors.accent,
    onPrimaryContainer = colors.onAccent,
    inversePrimary = inverse.accent,
    secondary = colors.accent,
    onSecondary = colors.onAccent,
    secondaryContainer = colors.track,
    onSecondaryContainer = colors.textPrimary,
    tertiary = colors.accent,
    onTertiary = colors.onAccent,
    tertiaryContainer = colors.track,
    onTertiaryContainer = colors.textPrimary,
    background = colors.background,
    onBackground = colors.textPrimary,
    surface = colors.surface,
    onSurface = colors.textPrimary,
    surfaceVariant = colors.track,
    onSurfaceVariant = colors.textSecondary,
    // Tonal elevation then leaves a surface unchanged.
    surfaceTint = colors.surface,
    inverseSurface = colors.textPrimary,
    inverseOnSurface = colors.background,
    error = colors.destructive,
    onError = colors.surface,
    errorContainer = colors.surface,
    onErrorContainer = colors.destructive,
    outline = colors.textMuted,
    outlineVariant = colors.hairline,
    // Components dim what is behind them with this colour: the near-black of the dark theme.
    scrim = DarkColors.background,
    surfaceBright = colors.surface,
    surfaceDim = colors.background,
    surfaceContainer = colors.surface,
    surfaceContainerHigh = colors.surface,
    surfaceContainerHighest = colors.surface,
    surfaceContainerLow = colors.surface,
    surfaceContainerLowest = colors.surface,
    primaryFixed = colors.accent,
    primaryFixedDim = colors.accent,
    onPrimaryFixed = colors.onAccent,
    onPrimaryFixedVariant = colors.onAccent,
    secondaryFixed = colors.track,
    secondaryFixedDim = colors.track,
    onSecondaryFixed = colors.textPrimary,
    onSecondaryFixedVariant = colors.textPrimary,
    tertiaryFixed = colors.track,
    tertiaryFixedDim = colors.track,
    onTertiaryFixed = colors.textPrimary,
    onTertiaryFixedVariant = colors.textPrimary,
)

internal fun materialTypography(typography: LowCalcTypography) =
    Typography(
        displayLarge = typography.figure,
        displayMedium = typography.figure,
        displaySmall = typography.figure,
        headlineLarge = typography.figure,
        headlineMedium = typography.figure,
        headlineSmall = typography.figure,
        titleLarge = typography.title,
        titleMedium = typography.title,
        titleSmall = typography.body,
        bodyLarge = typography.bodyRegular,
        bodyMedium = typography.bodyRegular,
        bodySmall = typography.label,
        labelLarge = typography.body,
        labelMedium = typography.label,
        labelSmall = typography.caption,
    )

internal fun materialShapes(shapes: LowCalcShapes) =
    Shapes(
        extraSmall = shapes.control,
        small = shapes.control,
        medium = shapes.surface,
        large = shapes.surface,
        extraLarge = shapes.sheet,
    )
