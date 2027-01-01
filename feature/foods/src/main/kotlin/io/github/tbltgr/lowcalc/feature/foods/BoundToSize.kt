package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay

// Longer than between two steps of an animation, that of a keyboard for instance.
private const val STILL_MILLIS = 200L

/**
 * Runs [bind] once the size of [content], which takes the modifier given to it, no longer changes, and again
 * for another size: what the camera reads is fixed when it is bound. [bind] is cancelled for a new size and
 * when this leaves the screen.
 */
@Composable
internal fun BoundToSize(
    key: Any,
    bind: suspend () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val current by rememberUpdatedState(bind)
    LaunchedEffect(key, size) {
        // A view without a size shows nothing.
        if (size == IntSize.Zero) return@LaunchedEffect
        delay(STILL_MILLIS)
        current()
    }
    content(Modifier.onSizeChanged { size = it })
}
