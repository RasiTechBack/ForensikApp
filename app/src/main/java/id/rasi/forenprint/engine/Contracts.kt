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

    /** Enable close-up / macro AF + mild zoom for fingerprint distance. */
    fun enableMacroCloseUp(meteringPointFactory: androidx.camera.core.MeteringPointFactory) {}

    /** Tap-to-focus at normalized preview coordinates (0..1). */
    fun focusAt(meteringPointFactory: androidx.camera.core.MeteringPointFactory, x: Float, y: Float) {}

    fun focusCenter(meteringPointFactory: androidx.camera.core.MeteringPointFactory) {}

    /** Torch for ridge lighting; returns false if unsupported. */
    fun setTorch(enabled: Boolean): Boolean = false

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

