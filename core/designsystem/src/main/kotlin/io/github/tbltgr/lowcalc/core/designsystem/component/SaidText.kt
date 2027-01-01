package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.focusable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** A sentence of a form, announced as it appears, which can be given the focus. */
@Composable
fun SaidText(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite }.focusable(),
        color = LowCalcTheme.colors.textPrimary,
        style = LowCalcTheme.typography.bodyRegular,
    )
}
