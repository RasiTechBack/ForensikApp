package id.rasi.forenprint.engine

import android.content.Context
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.lifecycle.LifecycleOwner
import id.rasi.forenprint.data.model.AiSummaryResult
import id.rasi.forenprint.data.model.AiTask
import id.rasi.forenprint.data.model.ComparisonResult
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.EnhancementResult
import id.rasi.forenprint.data.model.QualityResult
import java.io.File

interface CaptureProvider {
    suspend fun bindPreview(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: androidx.camera.core.Preview.SurfaceProvider
    ): EngineResult<ImageCapture>

    suspend fun takePicture(imageCapture: ImageCapture, outputFile: File): EngineResult<File>
    fun unbind()
}

interface ImageEnhancementEngine {
    val engineVersion: String
    suspend fun enhance(originalPngOrJpeg: ByteArray): EngineResult<EnhancementResult>
}

interface QualityEvaluator {
    suspend fun evaluate(imageBytes: ByteArray): EngineResult<QualityResult>
}

interface ComparisonEngine {
    val engineVersion: String
    suspend fun compare(
        imageA: ByteArray,
        imageB: ByteArray,
        scaleVerified: Boolean,
        isDemo: Boolean
    ): EngineResult<ComparisonResult>
}

interface AiSummaryRepository {
    suspend fun summarize(
        task: AiTask,
        locale: String,
        facts: Map<String, Any?>
    ): EngineResult<AiSummaryResult>
}

interface ReportExporter {
    suspend fun exportPdf(
        reportId: String,
        sampleIds: List<String>,
        observations: String,
        limitations: String,
        hashes: List<String>,
        includeImages: Boolean,
        imageBytes: List<ByteArray>,
        aiSummary: String?
    ): EngineResult<Uri>
}

interface ConsentRepository {
    suspend fun grant(purpose: String): EngineResult<String>
    suspend fun revoke(consentId: String): EngineResult<Unit>
}

/**
 * Contactless biometric capture SDK adapter placeholder.
 * Not bundled — no proprietary binary without license review.
 */
interface ContactlessCaptureAdapter {
    val isAvailable: Boolean
    suspend fun capture(): EngineResult<ByteArray>
}

class UnavailableContactlessAdapter : ContactlessCaptureAdapter {
    override val isAvailable: Boolean = false
    override suspend fun capture(): EngineResult<ByteArray> =
        EngineResult.Err(id.rasi.forenprint.data.model.EngineError.NotAvailable(
            "Contactless SDK not integrated. Use CameraX capture or Photo Picker."
        ))
}
