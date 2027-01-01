package io.github.tbltgr.lowcalc.core.designsystem.component

import android.os.SystemClock
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager

// Later than this, or than the accessibility timeout when it is longer, a screen that comes back no
// longer shows the message.
private const val OFFERED_MILLIS = 10_000L

// How often the messages were dropped. A Compose state, so that one on screen goes at once.
private var drops by mutableIntStateOf(0)

/**
 * Drops every pending message of [UndoOffer]: called when the data is replaced, as the id that a
 * message holds may then be that of something else.
 */
fun dropPendingUndos() {
    drops++
}

/**
 * Something just done to the item [id], which a message offers to undo. Made when it is done, and
 * not a data class: each instance is a message of its own.
 */
class UndoableItem(
    val id: Long,
    val name: String,
) {
    internal val doneAt = SystemClock.elapsedRealtime()

    private val doneAfter = drops

    internal val isDropped get() = drops != doneAfter
}

/**
 * Shows [message] with a button to undo [item], in a host of its own, while both are there. [onUndo]
 * is the button, [onClose] a message that goes by itself. A screen that leaves, for a recreation or
 * another tab, keeps the item: the message is shown again when it comes back, unless the item was
 * made more than 10 s before, or more than the accessibility timeout when that is longer, in which
 * case it closes.
 */
@Composable
fun UndoOffer(
    item: UndoableItem?,
    message: String?,
    undoLabel: String,
    onUndo: (UndoableItem) -> Unit,
    onClose: (UndoableItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = remember { SnackbarHostState() }
    val undo by rememberUpdatedState(onUndo)
    val close by rememberUpdatedState(onClose)
    val accessibility = LocalAccessibilityManager.current
    if (item != null && message != null) {
        val dropped = item.isDropped
        LaunchedEffect(item, dropped) {
            val offered = maxOf(OFFERED_MILLIS, accessibility.undoMillis())
            val stale = dropped || SystemClock.elapsedRealtime() - item.doneAt > offered
            if (!stale && host.showUndo(message, undoLabel)) undo(item) else close(item)
        }
    }
    UndoHost(host, modifier)
}
