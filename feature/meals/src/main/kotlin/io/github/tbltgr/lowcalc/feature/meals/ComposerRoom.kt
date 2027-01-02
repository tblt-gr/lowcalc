package io.github.tbltgr.lowcalc.feature.meals

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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

/** A new failure, said in the footer, brings it into view. */
@Composable
internal fun rememberComposerRoom(failures: Int): ComposerRoom {
    val footerView = remember { BringIntoViewRequester() }
    val room = remember { ComposerRoom(footerView) }
    LaunchedEffect(failures) {
        if (failures == 0) return@LaunchedEffect
        // Measured with its message first, then placed where that leaves it.
        repeat(2) { withFrameNanos {} }
        footerView.bringIntoView()
    }
    return room
}
