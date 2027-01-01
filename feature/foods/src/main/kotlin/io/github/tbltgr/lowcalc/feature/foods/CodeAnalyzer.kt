package io.github.tbltgr.lowcalc.feature.foods

import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import io.github.tbltgr.lowcalc.core.domain.food.isBarcode

private const val TAG = "CodeAnalyzer"

/** One code seen on a frame. */
internal data class ReadCode(
    val text: String,
    val format: String,
)

/**
 * Accepts a code once two frames in a row give the same text and format, as one frame can be misread: see
 * ADR 0003. It answers once, by [onCode] or [onFailure], and closes every frame.
 */
internal class CodeAnalyzer(
    private val read: (ImageProxy) -> List<ReadCode>,
    private val onCode: (String) -> Unit,
    private val onFailure: () -> Unit,
) : ImageAnalysis.Analyzer {
    private var previous = emptyList<ReadCode>()
    private var over = false

    override fun analyze(image: ImageProxy) {
        image.use {
            if (over) return
            val codes =
                try {
                    read(it).filter { code -> isBarcode(code.text) }
                } catch (cause: RuntimeException) {
                    Log.e(TAG, "A frame cannot be read", cause)
                    over = true
                    onFailure()
                    return
                }
            codes.firstOrNull { code -> code in previous }?.let { code ->
                over = true
                onCode(code.text)
            }
            previous = codes
        }
    }
}
