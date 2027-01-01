package io.github.tbltgr.lowcalc.feature.foods

import androidx.camera.core.CameraState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val Open = CameraStatus(CameraState.Type.OPEN, failed = false, critical = false)
private val Waiting = CameraStatus(CameraState.Type.PENDING_OPEN, failed = false, critical = false)
private val Opening = CameraStatus(CameraState.Type.OPENING, failed = false, critical = false)

// Taken by another app, or disconnected: CameraX says it may come back.
private val Busy = CameraStatus(CameraState.Type.PENDING_OPEN, failed = true, critical = false)
private val Retrying = CameraStatus(CameraState.Type.OPENING, failed = true, critical = false)
private val Broken = CameraStatus(CameraState.Type.CLOSING, failed = true, critical = true)

/** When a camera that does not open is given up. */
@OptIn(ExperimentalCoroutinesApi::class)
class CameraHealthTest {
    private val status = MutableStateFlow(Waiting)
    private val shown = MutableStateFlow(true)

    private fun TestScope.watch(): () -> Boolean {
        val watch = backgroundScope.launch { awaitUnusable(status, shown) }
        runCurrent()
        return {
            runCurrent()
            watch.isCompleted
        }
    }

    private fun TestScope.after(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    @Test
    fun aCriticalErrorGivesUpAtOnce() =
        runTest {
            val givenUp = watch()

            status.value = Broken

            assertTrue(givenUp())
        }

    @Test
    fun aCameraThatStaysTakenIsGivenUpAfterFiveSeconds() =
        runTest {
            val givenUp = watch()
            status.value = Busy

            after(4_999)
            assertFalse(givenUp())
            after(1)

            assertTrue(givenUp())
        }

    @Test
    fun aNewTryThatFailsDoesNotStartTheWaitAgain() =
        runTest {
            val givenUp = watch()
            status.value = Busy
            after(3_000)
            status.value = Retrying
            after(1_000)
            status.value = Busy

            after(1_000)

            assertTrue(givenUp())
        }

    // Android 10 to 12L: CameraX tries a busy camera again for half an hour, without ever waiting for it.
    @Test
    fun aCameraThatIsOnlyEverTriedAgainIsGivenUp() =
        runTest {
            val givenUp = watch()
            status.value = Retrying

            after(5_000)

            assertTrue(givenUp())
        }

    @Test
    fun aSlowCameraWithoutAnErrorIsKept() =
        runTest {
            val givenUp = watch()
            status.value = Opening

            after(60_000)

            assertFalse(givenUp())
        }

    @Test
    fun aCameraThatOpensInTimeIsKept() =
        runTest {
            val givenUp = watch()
            status.value = Busy
            after(3_000)

            status.value = Open
            after(60_000)

            assertFalse(givenUp())
        }

    @Test
    fun aCameraThatOnlyWaitsIsKept() =
        runTest {
            val givenUp = watch()

            after(60_000)

            assertFalse(givenUp())
        }

    @Test
    fun theWaitStartsAgainWhenTheAppComesBack() =
        runTest {
            val givenUp = watch()
            status.value = Busy
            after(3_000)
            shown.value = false
            after(60_000)
            assertFalse(givenUp())

            shown.value = true
            after(4_999)
            assertFalse(givenUp())
            after(1)

            assertTrue(givenUp())
        }
}
