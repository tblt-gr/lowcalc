package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import kotlinx.coroutines.delay

/**
 * [content], which ignores touches for the time of a double tap after [view] changes: the second tap was meant
 * for what has just left, as between two screens of the app.
 */
@Composable
fun SettledTouches(
    view: Any,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var settled by remember { mutableStateOf<Any?>(view) }
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    LaunchedEffect(view) {
        if (settled != view) {
            // Gone back to before it settled, [view] has still just changed.
            settled = null
            delay(doubleTap)
        }
        settled = view
    }
    val ignored by rememberUpdatedState(settled != view)
    Box(
        modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (ignored) event.changes.forEach { it.consume() }
                }
            }
        },
    ) {
        content()
    }
}
