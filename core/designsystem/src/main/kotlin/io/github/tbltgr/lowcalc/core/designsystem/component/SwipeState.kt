package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Where a swiped row is, in pixels, positive to the right. */
internal class SwipeState {
    /** Where the finger would put the row, if it could go anywhere. */
    private var position by mutableFloatStateOf(0f)
    private var settling: Job? = null

    /** Set by the layout: how far the row must be for each action to fire. */
    var startThreshold = 0f
    var endThreshold = 0f

    /** Where the row is: a side without action does not move, and the travel ends at [width]. */
    fun offset(
        width: Float,
        hasStart: Boolean,
        hasEnd: Boolean,
    ): Float = position.coerceIn(if (hasEnd) -width else 0f, if (hasStart) width else 0f)

    fun grab(offset: Float) {
        settling?.cancel()
        position = offset
    }

    fun drag(amount: Float) {
        position += amount
    }

    /** The action that a release at [offset] fires. */
    fun reached(
        offset: Float,
        start: RowAction?,
        end: RowAction?,
    ): RowAction? =
        when {
            offset >= startThreshold -> start
            offset <= -endThreshold -> end
            else -> null
        }

    /** Back to rest from [offset], at once when [animation] is null. */
    fun settle(
        scope: CoroutineScope,
        offset: Float,
        animation: AnimationSpec<Float>?,
    ) {
        settling?.cancel()
        position = offset
        if (animation == null) {
            position = 0f
        } else {
            settling =
                scope.launch {
                    animate(offset, 0f, animationSpec = animation) { value, _ -> position = value }
                }
        }
    }
}
