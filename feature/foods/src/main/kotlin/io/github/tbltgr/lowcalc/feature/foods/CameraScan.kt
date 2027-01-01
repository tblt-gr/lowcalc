package io.github.tbltgr.lowcalc.feature.foods

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/** The camera of the phone, read with zxing-cpp: see ADR 0003. */
object CameraBarcodeScanner : BarcodeScanner {
    @Composable
    override fun Scan(onResult: (ScanResult) -> Unit) {
        CameraScan(
            onResult = onResult,
            preview = { modifier ->
                CameraPreview(
                    onCode = { onResult(ScanResult.Code(it)) },
                    onFailure = { onResult(ScanResult.Unavailable) },
                    modifier = modifier,
                )
            },
        )
    }
}

/**
 * The camera screen, which asks for the permission at each scan that lacks it: Android then asks the user as
 * long as it allows it, and refuses at once after that. [preview] is the view of the camera, once allowed.
 */
@Composable
internal fun CameraScan(
    onResult: (ScanResult) -> Unit,
    preview: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val answer by rememberUpdatedState(onResult)
    val present = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    // Kept through a rotation, while the system asks, and no longer.
    var asked by rememberSaveable { mutableStateOf(false) }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { given ->
            // Answered: taken back later, as a permission given for one time is, it is asked again.
            asked = false
            if (given) granted = true else answer(ScanResult.Refused)
        }
    LaunchedEffect(Unit) {
        if (!present) {
            answer(ScanResult.Unavailable)
        } else if (!granted && !asked) {
            asked = true
            permission.launch(Manifest.permission.CAMERA)
        }
    }
    CameraScreen(onClose = { answer(ScanResult.Cancelled) }, modifier = modifier) { fill ->
        if (present && granted) preview(fill)
    }
}
