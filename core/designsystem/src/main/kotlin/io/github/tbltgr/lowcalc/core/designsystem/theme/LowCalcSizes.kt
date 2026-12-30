package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Fixed dimensions of elements, as opposed to the gaps between them. */
@Immutable
data class LowCalcSizes(
    val touchTarget: Dp,
    val headerHeight: Dp,
    val rowMinHeight: Dp,
    val navHeight: Dp,
    val icon: Dp,
    val iconSmall: Dp,
    /** Thickness of the line under the active tab. */
    val indicator: Dp,
    /** Thickness of the line that separates surfaces. */
    val hairline: Dp,
    /** How far a row is dragged, at least, for its action to fire. */
    val swipeThreshold: Dp,
)

internal val Sizes =
    LowCalcSizes(
        touchTarget = 48.dp,
        headerHeight = 60.dp,
        rowMinHeight = 60.dp,
        navHeight = 64.dp,
        icon = 20.dp,
        iconSmall = 16.dp,
        indicator = 2.dp,
        hairline = 1.dp,
        swipeThreshold = 96.dp,
    )
