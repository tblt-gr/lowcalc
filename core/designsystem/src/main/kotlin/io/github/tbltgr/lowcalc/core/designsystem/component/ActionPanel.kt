package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** The fill behind a row on the side of [action]. */
@Composable
internal fun actionColor(action: RowAction?): Color =
    if (action?.destructive == true) LowCalcTheme.colors.destructive else LowCalcTheme.colors.track

/** Icon and label of an action. TalkBack has the action on the row instead. */
@Composable
internal fun ActionPanel(
    action: RowAction,
    modifier: Modifier = Modifier,
) {
    val color = if (action.destructive) LowCalcTheme.colors.surface else LowCalcTheme.colors.textPrimary
    Column(
        modifier =
            modifier
                .clearAndSetSemantics {}
                .padding(horizontal = LowCalcTheme.spacing.md, vertical = LowCalcTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(LowCalcTheme.spacing.xxs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(action.icon),
            contentDescription = null,
            modifier = Modifier.size(LowCalcTheme.sizes.icon),
            tint = color,
        )
        Text(text = action.label, color = color, textAlign = TextAlign.Center, style = LowCalcTheme.typography.label)
    }
}
