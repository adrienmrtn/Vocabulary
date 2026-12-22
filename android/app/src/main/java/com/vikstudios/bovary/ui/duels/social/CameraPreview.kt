package com.vikstudios.bovary.ui.duels.social

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.PlanarYUVLuminanceSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import java.util.concurrent.Executors

/** What the camera sees; `onCode` gets the text of each QR code, on the main thread. */
@Composable
internal fun CameraPreview(modifier: Modifier = Modifier, onUnavailable: () -> Unit, onCode: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val found by rememberUpdatedState(onCode)
    val view = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // Clipped by the rounded frame, which a surface view would ignore.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    LaunchedEffect(owner) {
        val reader = Executors.newSingleThreadExecutor()
        var provider: ProcessCameraProvider? = null
        try {
            provider = ProcessCameraProvider.awaitInstance(context)
            val preview = Preview.Builder().build().apply { surfaceProvider = view.surfaceProvider }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(reader) { frame ->
                val text = frame.use(::codeIn)
                if (text != null) view.post { found(text) }
            }
            val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA
            else CameraSelector.DEFAULT_FRONT_CAMERA
            provider.unbindAll()
            provider.bindToLifecycle(owner, selector, preview, analysis)
            awaitCancellation()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            onUnavailable()
        } finally {
            provider?.unbindAll()
            reader.shutdown()
        }
    }
    AndroidView({ view }, modifier)
}

/** The brightness plane of a frame is all a QR code needs; which way up does not matter. */
private fun codeIn(frame: ImageProxy): String? {
    val plane = frame.planes[0]
    // The last row can come without its padding: the array has room for it.
    val bytes = ByteArray(plane.rowStride * frame.height)
    plane.buffer.get(bytes, 0, minOf(plane.buffer.remaining(), bytes.size))
    return FriendCode.read(PlanarYUVLuminanceSource(bytes, plane.rowStride, frame.height, 0, 0, frame.width, frame.height, false))
}
