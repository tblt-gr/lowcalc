package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.runtime.Composable

/** What a scan ends on. */
sealed interface ScanResult {
    /** An EAN-13, EAN-8, UPC-A or UPC-E, in the form the reader gives it: see ADR 0003. */
    data class Code(
        val code: String,
    ) : ScanResult

    data object Cancelled : ScanResult

    /** No permission to use the camera. */
    data object Refused : ScanResult

    /** No camera, or it does not open. */
    data object Unavailable : ScanResult
}

/** The screen that reads a barcode. It is shown until it has its one answer. */
fun interface BarcodeScanner {
    @Composable
    fun Scan(onResult: (ScanResult) -> Unit)
}
