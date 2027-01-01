package io.github.tbltgr.lowcalc.feature.foods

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

/** The places of the form, to give them the focus, and the one that has it. */
@Stable
internal class FormFocus(
    focused: MutableState<FormTarget?>,
) {
    private var focused by focused
    private val requesters = FormTarget.entries.associateWith { FocusRequester() }
    private val views = FormTarget.entries.associateWith { BringIntoViewRequester() }

    fun requester(target: FormTarget): FocusRequester = requesters.getValue(target)

    fun view(target: FormTarget): BringIntoViewRequester = views.getValue(target)

    /** Keeps track of the place that has the focus. */
    fun follow(
        target: FormTarget,
        hasFocus: Boolean,
    ) {
        if (hasFocus) {
            focused = target
        } else if (focused == target) {
            focused = null
        }
    }

    /** Gives the focus to [target], which is on screen. */
    fun request(target: FormTarget) {
        requester(target).requestFocus()
    }

    /** Scrolls [target] into view, which giving it the focus does not do when it has it already. */
    suspend fun show(target: FormTarget) = view(target).bringIntoView()
}

/** For the place of [target] in the form of [focus]. */
internal fun Modifier.formPlace(
    focus: FormFocus,
    target: FormTarget,
): Modifier =
    focusRequester(focus.requester(target))
        .bringIntoViewRequester(focus.view(target))
        .onFocusChanged { focus.follow(target, it.hasFocus) }

/**
 * Gives the focus back after a rotation or the death of the process, where the cursor was, and gives it to
 * [attention], the place that has something to say, then calls [onAttend].
 */
@Composable
internal fun rememberFormFocus(
    attention: FormTarget?,
    onAttend: () -> Unit,
): FormFocus {
    val focused = rememberSaveable { mutableStateOf<FormTarget?>(null) }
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
