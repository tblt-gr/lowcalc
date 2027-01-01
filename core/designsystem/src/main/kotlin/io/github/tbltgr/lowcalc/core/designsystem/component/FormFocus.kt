package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.launch

/**
 * The places of a form, to give them the focus, and the one that has it. A place is named by a value of [T],
 * which is kept through the death of the process.
 */
@Stable
class FormFocus<T : Any> internal constructor(
    focused: MutableState<T?>,
) {
    private var focused by focused
    private val requesters = mutableMapOf<T, FocusRequester>()
    private val views = mutableMapOf<T, BringIntoViewRequester>()

    internal fun requester(target: T): FocusRequester = requesters.getOrPut(target) { FocusRequester() }

    internal fun view(target: T): BringIntoViewRequester = views.getOrPut(target) { BringIntoViewRequester() }

    /** Keeps track of the place that has the focus. */
    internal fun follow(
        target: T,
        hasFocus: Boolean,
    ) {
        if (hasFocus) {
            focused = target
        } else if (focused == target) {
            focused = null
        }
    }

    /** Gives the focus to [target], if it has a place on screen. */
    fun request(target: T) {
        requesters[target]?.requestFocus()
    }

    /** Scrolls [target] into view, which giving it the focus does not do when it has it already. */
    suspend fun show(target: T) {
        views[target]?.bringIntoView()
    }
}

/** For the place of [target] in the form of [focus]. */
fun <T : Any> Modifier.formPlace(
    focus: FormFocus<T>,
    target: T,
): Modifier =
    focusRequester(focus.requester(target))
        .bringIntoViewRequester(focus.view(target))
        .onFocusChanged { focus.follow(target, it.hasFocus) }

/**
 * Gives the focus back after a rotation or the death of the process, where the cursor was, and gives it to
 * [attention], the place that has something to say, then calls [onAttend].
 */
@Composable
fun <T : Any> rememberFormFocus(
    attention: T?,
    onAttend: () -> Unit,
): FormFocus<T> {
    val focused = rememberSaveable { mutableStateOf<T?>(null) }
    val focus = remember { FormFocus(focused) }
    // Read before the places, which have not the focus yet, say so.
    val restored = remember { focused.value }
    val attended by rememberUpdatedState(onAttend)
    val scope = rememberCoroutineScope()
    LaunchedEffect(focus) { restored?.let(focus::request) }
    LaunchedEffect(attention) {
        if (attention == null) return@LaunchedEffect
        // Composed first, with what has just appeared.
        withFrameNanos {}
        focus.request(attention)
        // Apart from this effect, which ends as soon as the attention is answered.
        scope.launch { focus.show(attention) }
        attended()
    }
    return focus
}
