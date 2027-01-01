package io.github.tbltgr.lowcalc.feature.foods

import android.graphics.Rect
import androidx.camera.core.ImageInfo
import androidx.camera.core.ImageProxy
import io.github.tbltgr.lowcalc.screenshot.SCREENSHOT_SDK
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val EAN = "3000000000017"

/** A frame that only says whether it was closed. */
private class Frame : ImageProxy {
    var closed = 0

    override fun close() {
        closed++
    }

    override val cropRect: Rect get() = error("Not read by the analyzer")

    override fun setCropRect(rect: Rect?) = error("Not read by the analyzer")

    override val format: Int get() = error("Not read by the analyzer")

    override val height: Int get() = error("Not read by the analyzer")

    override val width: Int get() = error("Not read by the analyzer")

    override fun getPlanes(): Array<ImageProxy.PlaneProxy> = error("Not read by the analyzer")

    override fun getImageInfo(): ImageInfo = error("Not read by the analyzer")

    override fun getImage() = null
}

// Robolectric for the log of a frame that cannot be read.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [SCREENSHOT_SDK])
class CodeAnalyzerTest {
    private val codes = mutableListOf<String>()
    private var failures = 0
    private val frames = ArrayDeque<List<ReadCode>>()
    private val analyzer =
        CodeAnalyzer({ frames.removeFirst() }, { codes += it }, { failures++ })

    private fun see(vararg reads: List<ReadCode>): List<Frame> =
        reads.map { read ->
            frames.add(read)
            Frame().also(analyzer::analyze)
        }

    private fun one(
        text: String = EAN,
        format: String = "EAN_13",
    ) = listOf(ReadCode(text, format))

    @Test
    fun aCodeSeenOnOneFrameIsNotEnough() {
        see(one())

        assertEquals(emptyList<String>(), codes)
    }

    @Test
    fun twoFramesInARowWithTheSameCodeGiveIt() {
        see(one(), one())

        assertEquals(listOf(EAN), codes)
    }

    @Test
    fun aFrameWithoutACodeOrWithAnotherOneBreaksTheRow() {
        see(one(), emptyList(), one(), one("4000000000000"), one(), one(EAN, "EAN_8"), one())

        assertEquals(emptyList<String>(), codes)
    }

    @Test
    fun oneAmongSeveralOfAFrameCounts() {
        see(one("4000000000000") + one(), one() + one("5000000000000"))

        assertEquals(listOf(EAN), codes)
    }

    @Test
    fun theCodeIsGivenOnceHoweverManyFramesFollow() {
        see(one(), one(), one(), one("4000000000000"), one("4000000000000"))

        assertEquals(listOf(EAN), codes)
    }

    @Test
    fun aTextThatIsNoBarcodeIsLeftOut() {
        see(one("ABC"), one("ABC"))

        assertEquals(emptyList<String>(), codes)
    }

    @Test
    fun everyFrameIsClosedOnce() {
        val seen = see(one(), one(), one(), emptyList())

        assertEquals(listOf(1, 1, 1, 1), seen.map { it.closed })
    }

    @Test
    fun aFrameThatCannotBeReadIsClosedAndReportedOnce() {
        val analyzer = CodeAnalyzer({ error("broken reader") }, { codes += it }, { failures++ })
        val seen = listOf(Frame(), Frame()).onEach(analyzer::analyze)

        assertEquals(listOf(1, 1), seen.map { it.closed })
        assertEquals(1, failures)
        assertEquals(emptyList<String>(), codes)
    }
}
