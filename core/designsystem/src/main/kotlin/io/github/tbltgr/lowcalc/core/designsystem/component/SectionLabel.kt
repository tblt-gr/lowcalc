package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** Name of the section below it. The screen sets the space that separates two sections. */
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.padding(bottom = LowCalcTheme.spacing.xs).semantics { heading() },
        color = LowCalcTheme.colors.textSecondary,
        style = LowCalcTheme.typography.label,
    )
}
