package io.github.tbltgr.lowcalc.feature.foods

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect

internal const val FAKE_CAMERA = "Fausse caméra"

/** A camera that reads nothing until the test gives it an answer. */
internal class FakeScanner : BarcodeScanner {
    private var answer: ((ScanResult) -> Unit)? = null

    /** How many times the camera was opened, and how many of those are over. */
    var opened = 0
    var closed = 0

    @Composable
    override fun Scan(onResult: (ScanResult) -> Unit) {
        SideEffect { answer = onResult }
        DisposableEffect(Unit) {
            opened++
            onDispose { closed++ }
        }
        Text(FAKE_CAMERA)
    }

    fun answer(result: ScanResult) = checkNotNull(answer)(result)
}
