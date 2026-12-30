package io.github.tbltgr.lowcalc.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.TouchInjectionScope

/** A drag of [fraction] of the width in [millis], to the right when positive. */
internal data class Drag(
    val fraction: Float,
    val millis: Long,
)

internal val Short = listOf(Drag(0.15f, 600), Drag(-0.15f, 600))
internal val Long = listOf(Drag(0.8f, 600), Drag(-0.8f, 600), Drag(3f, 600), Drag(-3f, 600))
internal val Flung = listOf(Drag(0.2f, 40), Drag(-0.2f, 40), Drag(0.8f, 60), Drag(-0.8f, 60))

// A tenth in from the edge the drag leaves, so that a long one ends outside the screen.
internal fun TouchInjectionScope.start(fraction: Float) =
    Offset(if (fraction > 0) width * 0.1f else width * 0.9f, centerY)

internal fun TouchInjectionScope.distance(fraction: Float) = Offset(width * fraction, 0f)
