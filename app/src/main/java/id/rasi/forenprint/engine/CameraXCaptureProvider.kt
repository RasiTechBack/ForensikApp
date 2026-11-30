package id.rasi.forenprint.engine

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import id.rasi.forenprint.data.model.EngineError
import id.rasi.forenprint.data.model.EngineResult
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume

class CameraXCaptureProvider : CaptureProvider {
    @Volatile private var cameraProvider: ProcessCameraProvider? = null
    @Volatile private var imageCapture: ImageCapture? = null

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
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                cont.resume(EngineResult.Ok(capture))
            } catch (e: Exception) {
                cont.resume(EngineResult.Err(EngineError.ProcessingFailed("camera_bind_failed")))
            }
        }, ContextCompat.getMainExecutor(context))
    }

    override suspend fun takePicture(
        imageCapture: ImageCapture,
        outputFile: File
    ): EngineResult<File> = suspendCancellableCoroutine { cont ->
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

    override fun unbind() {
        cameraProvider?.unbindAll()
        imageCapture = null
    }
}
