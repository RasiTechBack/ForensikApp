package id.rasi.forenprint.engine

import id.rasi.forenprint.data.model.ComparisonResult
import id.rasi.forenprint.data.model.ComparisonState
import id.rasi.forenprint.data.model.EngineResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Educational visual side-by-side helper only.
 * Never performs biometric matching, scoring, or identity decisions.
 */
class VisualComparisonEngine : ComparisonEngine {
    override val engineVersion: String = "visual-edu-1.0.0"

    override suspend fun compare(
        imageA: ByteArray,
        imageB: ByteArray,
        scaleVerified: Boolean,
        isDemo: Boolean
    ): EngineResult<ComparisonResult> = withContext(Dispatchers.Default) {
        // Always educational / inconclusive for identity — even if scale were calibrated.
        EngineResult.Ok(
            ComparisonResult(
                state = ComparisonState.INCONCLUSIVE,
                notes = "Pemeriksaan visual edukatif saja. Tidak ada pencocokan biometrik, skor kecocokan, atau keputusan identitas.",
                rawScore = null,
                engineVersion = engineVersion,
                isDemo = isDemo
            )
        )
    }
}
