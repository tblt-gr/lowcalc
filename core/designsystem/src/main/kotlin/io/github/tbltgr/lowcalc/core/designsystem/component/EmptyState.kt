package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** What a screen or list shows when it has nothing: the fact, then what to do. */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = LowCalcTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            style = LowCalcTheme.typography.body,
        )
        Text(
            text = message,
            color = LowCalcTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            style = LowCalcTheme.typography.bodyRegular,
        )
    }
}
