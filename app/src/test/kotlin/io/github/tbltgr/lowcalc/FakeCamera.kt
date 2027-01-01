package io.github.tbltgr.lowcalc

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import io.github.tbltgr.lowcalc.feature.foods.BarcodeScanner
import io.github.tbltgr.lowcalc.feature.foods.ScanResult

/** A camera that reads what a test says. */
internal class FakeCamera : BarcodeScanner {
    var answer: (ScanResult) -> Unit = { error("The camera is not open") }

    @Composable
    override fun Scan(onResult: (ScanResult) -> Unit) {
        SideEffect { answer = onResult }
        Text("Fausse caméra")
    }
}
