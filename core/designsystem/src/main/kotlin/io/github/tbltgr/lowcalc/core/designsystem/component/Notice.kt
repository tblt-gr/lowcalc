package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** A single sentence where a list would be. */
@Composable
fun Notice(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xl),
        color = LowCalcTheme.colors.textPrimary,
        textAlign = TextAlign.Center,
        style = LowCalcTheme.typography.body,
    )
}
