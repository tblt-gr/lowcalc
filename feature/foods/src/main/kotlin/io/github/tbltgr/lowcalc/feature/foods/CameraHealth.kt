package io.github.tbltgr.lowcalc.feature.foods

import androidx.camera.core.CameraState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.runningFold

/** How long a camera that fails is waited for. */
private const val PATIENCE_MILLIS = 5_000L

/** What CameraX says of the camera, as far as giving it up depends on it. */
internal data class CameraStatus(
    val state: CameraState.Type,
    val failed: Boolean,
    val critical: Boolean,
)

private enum class Verdict { KEEP, WAIT, GIVE_UP }

/**
 * Returns when the camera is not to be waited for any longer. That is at once after a critical error. After
 * another, as when another app holds the camera, CameraX waits or tries again, for a long time or for ever: it
 * is given up after a few seconds, counted while the screen is [shown].
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal suspend fun awaitUnusable(
    status: Flow<CameraStatus>,
    shown: Flow<Boolean>,
) {
    combine(status, shown, ::Pair)
        .runningFold(Verdict.KEEP) { verdict, (camera, visible) ->
            when {
                camera.critical -> Verdict.GIVE_UP

                !visible || camera.state == CameraState.Type.OPEN -> Verdict.KEEP

                // Whatever the state: before Android 13, CameraX tries again without ever waiting.
                camera.failed -> Verdict.WAIT

                // A new try under way: the wait goes on.
                else -> verdict
            }
        }.distinctUntilChanged()
        .mapLatest { verdict ->
            if (verdict == Verdict.WAIT) delay(PATIENCE_MILLIS)
            verdict != Verdict.KEEP
        }.first { it }
}
