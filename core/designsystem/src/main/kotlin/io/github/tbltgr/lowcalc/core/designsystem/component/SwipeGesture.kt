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
 *
 * Calls [onRowGone] when such a row leaves the screen under a finger: the row no longer keeps the
 * drag, which the parent would take up. After a cancelled gesture, it may also be called for a finger
 * long gone: the parent checks that the gesture under way is one that [onPress] told it of.
 */
fun Modifier.onRowPressed(
    onRowGone: () -> Unit = {},
    onPress: () -> Unit,
): Modifier = this then RowPressListenerElement(onPress, onRowGone)

/** Tells the nearest [onRowPressed] above that a finger has landed. */
internal fun Modifier.reportsPress(): Modifier = this then RowPressElement

private object RowPressKey

private class RowPressListenerNode(
    var onPress: () -> Unit,
    var onRowGone: () -> Unit,
) : Modifier.Node(),
    TraversableNode {
    override val traverseKey: Any = RowPressKey
}

private data class RowPressListenerElement(
    private val onPress: () -> Unit,
    private val onRowGone: () -> Unit,
) : ModifierNodeElement<RowPressListenerNode>() {
    override fun create() = RowPressListenerNode(onPress, onRowGone)

    override fun update(node: RowPressListenerNode) {
        node.onPress = onPress
        node.onRowGone = onRowGone
    }
}

private class RowPressNode :
    Modifier.Node(),
    PointerInputModifierNode {
    // The listener told of the finger on the row, until it is lifted.
    private var pressed: RowPressListenerNode? = null

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Initial) return
        // A pager consumes the down it takes, and is heard all the same.
        if (pointerEvent.changes.any { it.changedToDownIgnoreConsumed() }) {
            pressed = findNearestAncestor(RowPressKey) as? RowPressListenerNode
            pressed?.onPress?.invoke()
        }
        if (pointerEvent.changes.none { it.pressed }) pressed = null
    }

    // Not forgotten here: this also comes just before a row that goes is detached.
    override fun onCancelPointerInput() = Unit

    override fun onDetach() {
        pressed?.onRowGone?.invoke()
        pressed = null
    }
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
