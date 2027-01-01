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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.tbltgr.lowcalc.core.designsystem.R
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

/**
 * What is wrong with a field or a choice, under it, announced as it appears with the [label] of what it is about,
 * for several may appear at once. Nothing while [error] is null.
 */
@Composable
internal fun FieldError(
    error: String?,
    label: String,
    modifier: Modifier = Modifier,
) {
    if (error == null) return
    val spoken = stringResource(R.string.field_error_spoken, label, error)
    Text(
        text = error,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = LowCalcTheme.spacing.xxs)
                .semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = spoken
                },
        color = LowCalcTheme.colors.destructive,
        style = LowCalcTheme.typography.label,
    )
}

/**
 * While [focused], keeps the whole of what it is set on in view: when the focus comes, as the keyboard rises and
 * takes height away, when [change] adds an error below, and when what appears or goes above moves it among its
 * siblings. Scrolling moves them all, and is left alone.
 */
@Composable
internal fun Modifier.keptInView(
    focused: Boolean,
    change: Any?,
): Modifier {
    val view = remember { BringIntoViewRequester() }
    val keyboard = if (focused) WindowInsets.ime.getBottom(LocalDensity.current) else 0
    var end by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(focused, keyboard, change, end) {
        if (!focused) return@LaunchedEffect
        // Laid out first, with what has just appeared.
        withFrameNanos {}
        view.bringIntoView()
    }
    return onPlaced { end = it.positionInParent().y + it.size.height }.bringIntoViewRequester(view)
}
