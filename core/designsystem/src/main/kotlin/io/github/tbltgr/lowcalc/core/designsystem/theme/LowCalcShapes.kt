package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

@Immutable
data class LowCalcShapes(
    val surface: CornerBasedShape,
    val control: CornerBasedShape,
    /** Top corners only: a sheet sits on the bottom edge. */
    val sheet: CornerBasedShape,
    val bar: CornerBasedShape,
)

internal val Shapes =
    LowCalcShapes(
        surface = RoundedCornerShape(8.dp),
        control = RoundedCornerShape(6.dp),
        sheet = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
        bar = RoundedCornerShape(1.dp),
    )
