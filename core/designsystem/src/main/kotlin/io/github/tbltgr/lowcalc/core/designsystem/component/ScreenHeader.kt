package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** Title of a screen, with an optional action at the end. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = LowCalcTheme.sizes.headerHeight)
                .padding(
                    start = LowCalcTheme.spacing.md,
                    top = LowCalcTheme.spacing.xxs,
                    end = LowCalcTheme.spacing.xs,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            // On the title, not the row: one line stays where it is, several keep clear of the content.
            modifier = Modifier.weight(1f).padding(vertical = LowCalcTheme.spacing.xs).semantics { heading() },
            color = LowCalcTheme.colors.textPrimary,
            style = LowCalcTheme.typography.title,
        )
        action()
    }
}
