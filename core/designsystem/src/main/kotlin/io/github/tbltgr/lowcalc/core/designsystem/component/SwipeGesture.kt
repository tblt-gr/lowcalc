package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange

/**
 * Horizontal drags, kept to the end once claimed. detectHorizontalDragGestures consumes only the
 * events that move sideways: a parent pager or list takes the drag over at the first one that does
 * not, as when a finger stops or drifts.
 */
internal suspend fun PointerInputScope.detectClaimedSwipe(
    onStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
    onCancel: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    // Until then, and if a parent takes the gesture first, taps and vertical scrolls are left alone.
    var pastSlop = 0f
    val claim =
        awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
            change.consume()
            pastSlop = over
        } ?: return@awaitEachGesture
    onStart()
    onDrag(pastSlop)

    var pointer = claim.id
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointer }
        if (change == null || change.isConsumed) {
            onCancel()
            break
        }
        val lifted = change.changedToUpIgnoreConsumed()
        if (!lifted) onDrag(change.positionChange().x)
        // Every change, moved or not: one left free is enough for a parent to take over.
        event.changes.forEach { it.consume() }
        if (lifted) {
            // Another finger on the row carries the drag on.
            val other = event.changes.firstOrNull { it.pressed }
            if (other == null) {
                onRelease()
                break
            }
            pointer = other.id
        }
    }
}
