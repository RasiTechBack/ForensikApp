package id.rasi.forenprint.engine

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.util.Log
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.MeteringPointFactory
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceOrientedMeteringPointFactory
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.common.util.concurrent.ListenableFuture
import id.rasi.forenprint.data.model.EngineError
import id.rasi.forenprint.data.model.EngineResult
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.min

/**
 * CameraX capture tuned for close-up fingerprint scanning:
 * MACRO AF when supported, continuous center re-focus, mild zoom, tap-to-focus.
 */
@OptIn(ExperimentalCamera2Interop::class)
class CameraXCaptureProvider : CaptureProvider {
    @Volatile private var cameraProvider: ProcessCameraProvider? = null
    @Volatile private var imageCapture: ImageCapture? = null
    @Volatile private var camera: Camera? = null

    override suspend fun bindPreview(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider
    ): EngineResult<ImageCapture> = suspendCancellableCoroutine { cont ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                provider.unbindAll()

                val preview = Preview.Builder().build().also { it.setSurfaceProvider(surfaceProvider) }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .build()
                imageCapture = capture

                val selector = closeUpBackCameraSelector(provider)
                val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                camera = cam
                applyCloseUpCaptureOptions(cam)
                cont.resume(EngineResult.Ok(capture))
            } catch (e: Exception) {
                Log.w(TAG, "camera_bind_failed", e)
                cont.resume(EngineResult.Err(EngineError.ProcessingFailed("camera_bind_failed")))
            }
        }, ContextCompat.getMainExecutor(context))
    }

    override fun enableMacroCloseUp(meteringPointFactory: MeteringPointFactory) {
        val cam = camera ?: return
        applyCloseUpCaptureOptions(cam)
        applyPreferredZoom(cam)
        focusCenter(meteringPointFactory)
    }

    override fun focusAt(meteringPointFactory: MeteringPointFactory, x: Float, y: Float) {
        val cam = camera ?: return
        val point = meteringPointFactory.createPoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        val action = FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
        )
            .setAutoCancelDuration(8, TimeUnit.SECONDS)
            .build()
        runCatching { cam.cameraControl.startFocusAndMetering(action) }
    }

    override fun focusCenter(meteringPointFactory: MeteringPointFactory) {
        focusAt(meteringPointFactory, 0.5f, 0.5f)
    }

    override fun setTorch(enabled: Boolean): Boolean {
        val cam = camera ?: return false
        return runCatching {
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(enabled)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    override suspend fun takePicture(
        imageCapture: ImageCapture,
        outputFile: File
    ): EngineResult<File> {
        camera?.let { cam ->
            runCatching {
                val point = SurfaceOrientedMeteringPointFactory(1f, 1f).createPoint(0.5f, 0.5f)
                val action = FocusMeteringAction.Builder(
                    point,
                    FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                )
                    .disableAutoCancel()
                    .build()
                awaitListenable(cam.cameraControl.startFocusAndMetering(action))
            }
        }
        return suspendCancellableCoroutine { cont ->
            val options = ImageCapture.OutputFileOptions.Builder(outputFile).build()
            val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
            imageCapture.takePicture(
                options,
                executor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        executor.shutdown()
                        cont.resume(EngineResult.Ok(outputFile))
                    }
                    override fun onError(exception: ImageCaptureException) {
                        executor.shutdown()
                        cont.resume(EngineResult.Err(EngineError.ProcessingFailed("capture_failed")))
                    }
                }
            )
        }
    }

    override fun unbind() {
        runCatching { camera?.cameraControl?.enableTorch(false) }
        cameraProvider?.unbindAll()
        imageCapture = null
        camera = null
    }

    private fun applyCloseUpCaptureOptions(cam: Camera) {
        val afMode = preferredAfMode(cam)
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, afMode)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            .build()
        runCatching {
            Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(options)
            Log.i(TAG, "close-up AF mode=$afMode")
        }.onFailure { err ->
            Log.w(TAG, "close-up AF options rejected; using CameraX defaults", err)
        }
    }

    private fun preferredAfMode(cam: Camera): Int {
        val modes = runCatching {
            Camera2CameraInfo.from(cam.cameraInfo)
                .getCameraCharacteristic(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
        }.getOrNull()
        if (modes != null && modes.contains(CaptureRequest.CONTROL_AF_MODE_MACRO)) {
            return CaptureRequest.CONTROL_AF_MODE_MACRO
        }
        if (modes != null && modes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)) {
            return CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        }
        if (modes != null && modes.contains(CaptureRequest.CONTROL_AF_MODE_AUTO)) {
            return CaptureRequest.CONTROL_AF_MODE_AUTO
        }
        return CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
    }

    private fun closeUpBackCameraSelector(provider: ProcessCameraProvider): CameraSelector {
        val preferred = CameraSelector.Builder()
            .requireLensFacing(CameraSelector.LENS_FACING_BACK)
            .addCameraFilter { infos ->
                if (infos.isEmpty()) return@addCameraFilter infos
                val ranked = infos.sortedByDescending { info ->
                    runCatching {
                        Camera2CameraInfo.from(info)
                            .getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
                            ?: 0f
                    }.getOrDefault(0f)
                }
                listOf(ranked.first())
            }
            .build()
        return if (provider.hasCamera(preferred)) preferred else CameraSelector.DEFAULT_BACK_CAMERA
    }

    private fun applyPreferredZoom(cam: Camera) {
        val zoom = cam.cameraInfo.zoomState.value ?: return
        val minZ = zoom.minZoomRatio
        val maxZ = zoom.maxZoomRatio
        val target = min(2.0f, max(1.6f, minZ)).coerceIn(minZ, maxZ)
        runCatching { cam.cameraControl.setZoomRatio(target) }
            .onFailure { runCatching { cam.cameraControl.setLinearZoom(0.2f) } }
    }

    private suspend fun <T> awaitListenable(future: ListenableFuture<T>): T =
        suspendCancellableCoroutine { cont ->
            future.addListener(
                {
                    try {
                        if (cont.isActive) cont.resume(future.get())
                    } catch (e: Exception) {
                        if (cont.isActive) cont.resumeWithException(e)
                    }
                },
                { runnable -> runnable.run() }
            )
            cont.invokeOnCancellation { future.cancel(true) }
        }

    companion object {
        private const val TAG = "ForenPrintCamera"
    }
}
