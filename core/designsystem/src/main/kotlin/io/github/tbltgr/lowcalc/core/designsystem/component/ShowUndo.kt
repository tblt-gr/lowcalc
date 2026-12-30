package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.util.WeakHashMap

// The message of each host, shown or waiting for its turn. Only touched on the main thread.
private val pending = WeakHashMap<SnackbarHostState, Deferred<SnackbarResult>>()

/**
 * Shows [message] with a button to undo, in the [UndoHost] of this state, and returns true if the
 * button was tapped. It replaces at once the message asked before it, which then returns false.
 */
suspend fun SnackbarHostState.showUndo(
    message: String,
    undoLabel: String,
): Boolean {
    val host = this
    return coroutineScope {
        // Indefinite: the host that displays it times it, with the accessibility settings.
        val shown =
            async(start = CoroutineStart.LAZY) {
                showSnackbar(message, undoLabel, duration = SnackbarDuration.Indefinite)
            }
        // showSnackbar alone would wait behind the message on screen.
        pending.put(host, shown)?.cancel()
        try {
            shown.await() == SnackbarResult.ActionPerformed
        } catch (replaced: CancellationException) {
            // Unless the caller itself is cancelled.
            ensureActive()
            false
        } finally {
            pending.remove(host, shown)
        }
    }
}
