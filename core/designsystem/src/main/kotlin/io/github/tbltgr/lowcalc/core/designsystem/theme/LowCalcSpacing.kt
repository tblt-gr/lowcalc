package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Gaps and paddings, on a 4 dp grid. */
@Immutable
data class LowCalcSpacing(
    val xxs: Dp,
    val xs: Dp,
    val sm: Dp,
    val md: Dp,
    val lg: Dp,
    val xl: Dp,
    val xxl: Dp,
)

internal val Spacing =
    LowCalcSpacing(xxs = 4.dp, xs = 8.dp, sm = 12.dp, md = 16.dp, lg = 20.dp, xl = 24.dp, xxl = 32.dp)
