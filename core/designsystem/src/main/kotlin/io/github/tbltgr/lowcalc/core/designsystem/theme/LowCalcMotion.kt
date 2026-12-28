package io.github.tbltgr.lowcalc.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale

/** Durations in milliseconds, all zero when system animations are off. */
@Immutable
data class LowCalcMotion(
    val shortMillis: Int,
    val mediumMillis: Int,
    val longMillis: Int,
    val easing: Easing,
)

private val Motion =
    LowCalcMotion(
        shortMillis = 160,
        mediumMillis = 200,
        longMillis = 240,
        easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f),
    )

private val NoMotion = Motion.copy(shortMillis = 0, mediumMillis = 0, longMillis = 0)

@Composable
internal fun systemMotion(): LowCalcMotion {
    // Compose follows the system animator scale here, and recomposes the readers when it changes.
    // A scale other than zero is left to Compose, which applies it to the durations itself.
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor
    return if (scale == 0f) NoMotion else Motion
}
