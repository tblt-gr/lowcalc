package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/** A drag of [fraction] of the width, to the right when positive, one step each [millis]. */
internal data class Drag(
    val fraction: Float,
    val millis: Long,
)

internal val Short = listOf(Drag(0.15f, 16), Drag(-0.15f, 16))
internal val Long = listOf(Drag(0.8f, 16), Drag(-0.8f, 16), Drag(3f, 16), Drag(-3f, 16))
internal val Flung = listOf(Drag(0.2f, 1), Drag(-0.2f, 1), Drag(0.8f, 1), Drag(-0.8f, 1))

// A tenth in from the edge the drag leaves, so that a long one ends outside the screen.
internal fun TouchInjectionScope.start(fraction: Float) =
    Offset(if (fraction > 0) width * 0.1f else width * 0.9f, centerY)

internal fun TouchInjectionScope.distance(fraction: Float) = Offset(width * fraction, 0f)

/** Moves by [delta] in steps under the touch slop, as a finger does. */
internal fun TouchInjectionScope.creep(
    delta: Offset,
    millis: Long = 16,
    pointer: Int = 0,
) {
    val step = viewConfiguration.touchSlop / 2
    val steps = ceil(max(abs(delta.x), abs(delta.y)) / step).toInt().coerceAtLeast(1)
    repeat(steps) {
        updatePointerBy(pointer, delta / steps.toFloat())
        move(millis)
    }
}

/** What a finger does on the way: a step without any movement, then steps of a pixel up and down. */
internal fun TouchInjectionScope.hesitate() {
    move()
    moveBy(Offset(0f, 1f))
    move()
    moveBy(Offset(0f, -1f))
}
