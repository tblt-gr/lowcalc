package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import io.github.tbltgr.lowcalc.core.designsystem.theme.LowCalcTheme

// A field, its steps and its error at a large text size, counted in touch targets.
private const val LEAST_TARGETS = 4

/**
 * What the header and the footer take of the composer, as they are measured wherever they are. The footer
 * reports to [footerPlace].
 */
@Stable
internal class ComposerRoom(
    private val footerView: BringIntoViewRequester,
) {
    var header by mutableIntStateOf(0)
    private var footer by mutableIntStateOf(0)

    /** Whether a composer [height] high has too little left for a field: its header and buttons then scroll. */
    @Composable
    fun isShort(height: Dp): Boolean {
        val least = LowCalcTheme.sizes.touchTarget * LEAST_TARGETS
        return with(LocalDensity.current) { height.roundToPx() - header - footer < least.roundToPx() }
    }

    val footerPlace: Modifier =
        Modifier.bringIntoViewRequester(footerView).onSizeChanged { footer = it.height }
}

/**
 * A new failure, said in the footer, brings it into view. The one already shown does not, when the composer comes
 * back from the picker or from a rotation.
 */
@Composable
internal fun rememberComposerRoom(failures: Int): ComposerRoom {
    val footerView = remember { BringIntoViewRequester() }
    val room = remember { ComposerRoom(footerView) }
    // The count last shown: a success sets it back to 0, and the next failure is new again.
    var shown by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(failures) {
        val newer = failures > shown
        // Measured with its message first, then placed where that leaves it.
        if (newer) repeat(2) { withFrameNanos {} }
        shown = failures
        if (newer) footerView.bringIntoView()
    }
    return room
}
