package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/** What is wrong with a field or a choice, under it, announced as it appears. Nothing while [error] is null. */
@Composable
internal fun FieldError(
    error: String?,
    modifier: Modifier = Modifier,
) {
    if (error == null) return
    Text(
        text = error,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = LowCalcTheme.spacing.xxs)
                .semantics { liveRegion = LiveRegionMode.Polite },
        color = LowCalcTheme.colors.destructive,
        style = LowCalcTheme.typography.label,
    )
}

/**
 * While [focused], keeps the whole of what it is set on in view: when the focus comes, as the keyboard rises and
 * takes height away, and when [change] adds an error below.
 */
@Composable
internal fun Modifier.keptInView(
    focused: Boolean,
    change: Any?,
): Modifier {
    val view = remember { BringIntoViewRequester() }
    val keyboard = if (focused) WindowInsets.ime.getBottom(LocalDensity.current) else 0
    LaunchedEffect(focused, keyboard, change) {
        if (!focused) return@LaunchedEffect
        // Laid out first, with what has just appeared.
        withFrameNanos {}
        view.bringIntoView()
    }
    return bringIntoViewRequester(view)
}
