package io.github.tbltgr.lowcalc.feature.foods

import android.content.Context
import android.util.Log
import android.util.Size
import android.view.View
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import zxingcpp.BarcodeReader
import java.util.concurrent.Executors
import kotlin.coroutines.resume

private const val TAG = "CameraPreview"

/** The size of the frames read. */
private val FRAME = Size(1280, 720)

/**
 * The view of the back camera, whose frames are read until a code is found. The camera is released when this
 * leaves the screen or fails, and CameraX closes it while the app is in the background.
 */
@Composable
internal fun CameraPreview(
    onCode: (String) -> Unit,
    onFailure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val found by rememberUpdatedState(onCode)
    val failed by rememberUpdatedState(onFailure)
    val view =
        remember(context) {
            // A texture, which Compose can clip and draw over.
            PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
        }
    LaunchedEffect(view, owner) { readCodes(context, owner, view, { found(it) }, { failed() }) }
    AndroidView(factory = { view }, modifier = modifier)
}

/** Runs until cancelled. */
private suspend fun readCodes(
    context: Context,
    owner: LifecycleOwner,
    view: PreviewView,
    onCode: (String) -> Unit,
    onFailure: () -> Unit,
) {
    val frames = Executors.newSingleThreadExecutor()
    val main = ContextCompat.getMainExecutor(context)
    try {
        val reader = barcodeReader()
        val analyzer =
            CodeAnalyzer(
                read = reader::codes,
                onCode = { code -> main.execute { onCode(code) } },
                onFailure = { main.execute(onFailure) },
            )
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder().build()
        preview.setSurfaceProvider(view.surfaceProvider)
        val analysis = imageAnalysis()
        analysis.setAnalyzer(frames, analyzer)
        // The view port is that of the view once it has its size.
        view.awaitLayout()
        val useCases = visibleUseCases(view, preview, analysis)
        val camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, useCases)
        try {
            val shown = owner.lifecycle.currentStateFlow.map { it.isAtLeast(Lifecycle.State.STARTED) }
            awaitUnusable(camera.cameraInfo.cameraState.statuses(owner), shown)
            onFailure()
            awaitCancellation()
        } finally {
            analysis.clearAnalyzer()
            provider.unbind(preview, analysis)
        }
    } catch (cause: CancellationException) {
        throw cause
    } catch (cause: Exception) {
        // No back camera, or one that does not open.
        Log.e(TAG, "The camera cannot be used", cause)
        onFailure()
    } finally {
        frames.shutdown()
    }
}

private suspend fun View.awaitLayout() = suspendCancellableCoroutine { waiting -> doOnLayout { waiting.resume(Unit) } }

private fun LiveData<CameraState>.statuses(owner: LifecycleOwner): Flow<CameraStatus> =
    callbackFlow {
        val observer =
            Observer<CameraState> {
                trySend(
                    CameraStatus(
                        open = it.type == CameraState.Type.OPEN,
                        pendingOpen = it.type == CameraState.Type.PENDING_OPEN,
                        failed = it.error != null,
                        critical = it.error?.type == CameraState.ErrorType.CRITICAL,
                    ),
                )
            }
        observe(owner, observer)
        awaitClose { removeObserver(observer) }
    }

/**
 * [useCases] limited to what [view] shows, so that no code is read from outside the screen. Each frame then
 * has that part as its crop rectangle, which is all zxing-cpp reads.
 */
internal fun visibleUseCases(
    view: PreviewView,
    vararg useCases: UseCase,
): UseCaseGroup {
    val group = UseCaseGroup.Builder()
    // None for a view without a size, which shows nothing.
    view.viewPort?.let(group::setViewPort)
    useCases.forEach(group::addUseCase)
    return group.build()
}

private fun imageAnalysis(): ImageAnalysis {
    val size = ResolutionStrategy(FRAME, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
    val resolution =
        ResolutionSelector
            .Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(size)
            .build()
    return ImageAnalysis.Builder().setResolutionSelector(resolution).build()
}

// The four formats of a product, so that no other decoder sees an image: see ADR 0003.
private fun barcodeReader() =
    BarcodeReader(
        BarcodeReader.Options(
            formats =
                setOf(
                    BarcodeReader.Format.EAN_13,
                    BarcodeReader.Format.EAN_8,
                    BarcodeReader.Format.UPC_A,
                    BarcodeReader.Format.UPC_E,
                ),
            // A package held on its side.
            tryRotate = true,
        ),
    )

private fun BarcodeReader.codes(frame: ImageProxy): List<ReadCode> =
    read(frame).mapNotNull { result -> result.text?.let { ReadCode(it, result.format.name) } }
