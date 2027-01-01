package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** Says that an operation did not go through, once [failures], counted since the last success, is not 0. */
@Composable
fun FailureLine(
    message: String,
    failures: Int,
    modifier: Modifier = Modifier,
) {
    if (failures == 0) return
    // A screen reader announces the message when it appears: each failure makes a new one.
    key(failures) {
        Text(
            text = message,
            modifier =
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = LowCalcTheme.spacing.md)
                    .padding(top = LowCalcTheme.spacing.xs)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            color = LowCalcTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            style = LowCalcTheme.typography.caption,
        )
    }
}
