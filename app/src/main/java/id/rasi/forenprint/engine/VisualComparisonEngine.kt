package id.rasi.forenprint.engine

import id.rasi.forenprint.data.model.ComparisonResult
import id.rasi.forenprint.data.model.ComparisonState
import id.rasi.forenprint.data.model.EngineResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Default comparison path: visual inspection support only.
 * SourceAFIS / biometric adapters are experimental and not enabled unless
 * scale and input requirements are validated separately.
 */
class VisualComparisonEngine : ComparisonEngine {
    override val engineVersion: String = "visual-1.0.0"

    override suspend fun compare(
        imageA: ByteArray,
        imageB: ByteArray,
        scaleVerified: Boolean,
        isDemo: Boolean
    ): EngineResult<ComparisonResult> = withContext(Dispatchers.Default) {
        val state = if (!scaleVerified) ComparisonState.INCONCLUSIVE else ComparisonState.VISUAL_ONLY
        EngineResult.Ok(
            ComparisonResult(
                state = state,
                notes = if (state == ComparisonState.INCONCLUSIVE) {
                    "Skala/DPI tidak terverifikasi. Hasil mesin biometrik tidak dijalankan. Lakukan pemeriksaan visual."
                } else {
                    "Siap untuk pemeriksaan visual berdampingan. Tidak ada keputusan identitas otomatis."
                },
                rawScore = null,
                engineVersion = engineVersion,
                isDemo = isDemo
            )
        )
    }
}

/**
 * Experimental SourceAFIS adapter stub — NOT active by default.
 * Returns INCONCLUSIVE until calibrated scale and licensed integration are verified.
 */
class SourceAfisComparisonAdapter : ComparisonEngine {
    override val engineVersion: String = "sourceafis-adapter-stub-0.0.0"

    override suspend fun compare(
        imageA: ByteArray,
        imageB: ByteArray,
        scaleVerified: Boolean,
        isDemo: Boolean
    ): EngineResult<ComparisonResult> = EngineResult.Ok(
        ComparisonResult(
            state = ComparisonState.INCONCLUSIVE,
            notes = "Adapter SourceAFIS eksperimental tidak aktif: skala/input belum divalidasi pada build ini.",
            rawScore = null,
            engineVersion = engineVersion,
            isDemo = isDemo
        )
    )
}
