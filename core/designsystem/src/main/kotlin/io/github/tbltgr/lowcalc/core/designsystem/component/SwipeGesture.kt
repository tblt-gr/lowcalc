package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.unit.IntSize

/**
 * Calls [onPress] when a finger lands on a [SwipeableRow] below, before any ancestor acts on it.
 * Compose gives a touch to a pager or a list that is still moving before the row under it: this is
 * where such a parent can see to it that the drag does not move it.
 */
fun Modifier.onRowPressed(onPress: () -> Unit): Modifier = this then RowPressListenerElement(onPress)

/** Tells the nearest [onRowPressed] above that a finger has landed. */
internal fun Modifier.reportsPress(): Modifier = this then RowPressElement

private object RowPressKey

private class RowPressListenerNode(
    var onPress: () -> Unit,
) : Modifier.Node(),
    TraversableNode {
    override val traverseKey: Any = RowPressKey
}

private data class RowPressListenerElement(
    private val onPress: () -> Unit,
) : ModifierNodeElement<RowPressListenerNode>() {
    override fun create() = RowPressListenerNode(onPress)

    override fun update(node: RowPressListenerNode) {
        node.onPress = onPress
    }
}

private class RowPressNode :
    Modifier.Node(),
    PointerInputModifierNode {
    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        // A pager consumes the down it takes, and is heard all the same.
        if (pass != PointerEventPass.Initial || pointerEvent.changes.none { it.changedToDownIgnoreConsumed() }) return
        (findNearestAncestor(RowPressKey) as? RowPressListenerNode)?.onPress?.invoke()
    }

    override fun onCancelPointerInput() = Unit
}

private data object RowPressElement : ModifierNodeElement<RowPressNode>() {
    override fun create() = RowPressNode()

    override fun update(node: RowPressNode) = Unit
}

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
