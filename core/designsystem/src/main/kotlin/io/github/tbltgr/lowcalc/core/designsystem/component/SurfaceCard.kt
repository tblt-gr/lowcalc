package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** A surface set apart by its fill and a hairline, never a shadow. Its content has no padding. */
@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = LowCalcTheme.shapes.surface
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(LowCalcTheme.colors.surface)
                .border(LowCalcTheme.sizes.hairline, LowCalcTheme.colors.hairline, shape),
        content = content,
    )
}
