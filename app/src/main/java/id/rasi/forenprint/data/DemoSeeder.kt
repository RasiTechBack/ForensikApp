package id.rasi.forenprint.data

import android.content.Context
import id.rasi.forenprint.data.model.FingerPosition
import id.rasi.forenprint.data.model.QualityState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads clearly labeled synthetic demo fixtures from assets.
 * Never mixed into production identity claims.
 */
object DemoSeeder {
    suspend fun ensureSyntheticSamples(container: AppContainer, context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            if (container.sampleRepository.getAll().any { it.isSynthetic }) return@withContext
            val names = listOf(
                "demo/sample_original_demo.png",
                "demo/sample_grayscale_demo.png",
                "demo/sample_bw_demo.png"
            )
            for ((index, assetName) in names.withIndex()) {
                val bytes = runCatching { context.assets.open(assetName).use { it.readBytes() } }.getOrNull() ?: continue
                val quality = container.qualityEvaluator.evaluate(bytes)
                val q = (quality as? id.rasi.forenprint.data.model.EngineResult.Ok)?.value
                container.sampleRepository.saveOriginal(
                    bytes = bytes,
                    fingerPosition = FingerPosition.INDEX_R,
                    subjectId = null,
                    isSynthetic = true,
                    qualityState = q?.state ?: QualityState.UNKNOWN,
                    qualityReasons = (q?.reasons ?: listOf("demo_fixture")) + "synthetic_demo",
                    width = q?.width ?: 0,
                    height = q?.height ?: 0
                )
                // only need one primary demo for registration flows; keep first
                if (index == 0) break
            }
        }
    }
}
