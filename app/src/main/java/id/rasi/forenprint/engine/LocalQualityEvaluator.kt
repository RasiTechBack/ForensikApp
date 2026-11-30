package id.rasi.forenprint.engine

import android.graphics.BitmapFactory
import id.rasi.forenprint.data.model.EngineError
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.QualityResult
import id.rasi.forenprint.data.model.QualityState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Heuristic quality gate only — not a certified forensic NFIQ score.
 * Returns UNKNOWN/LOW/ACCEPTABLE with factual reasons; never invents DPI.
 */
class LocalQualityEvaluator : QualityEvaluator {
    override suspend fun evaluate(imageBytes: ByteArray): EngineResult<QualityResult> =
        withContext(Dispatchers.Default) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) {
                return@withContext EngineResult.Err(EngineError.InvalidInput("invalid_image"))
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = when {
                    w * h > 4_000_000 -> 4
                    w * h > 1_000_000 -> 2
                    else -> 1
                }
            }
            val bmp = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, options)
                ?: return@withContext EngineResult.Err(EngineError.InvalidInput("decode_failed"))
            val blur = estimateLaplacianVariance(bmp)
            val reasons = mutableListOf<String>()
            if (w < 200 || h < 200) reasons += "resolusi_rendah"
            if (blur != null && blur < 40.0) reasons += "kemungkinan_blur"
            val mean = meanLuma(bmp)
            if (mean < 40) reasons += "pencahayaan_gelap"
            if (mean > 220) reasons += "pencahayaan_terang_berlebih"
            val state = when {
                reasons.isNotEmpty() && (w < 200 || (blur != null && blur < 25.0)) -> QualityState.LOW
                reasons.isEmpty() -> QualityState.ACCEPTABLE
                else -> QualityState.LOW
            }
            EngineResult.Ok(
                QualityResult(
                    state = state,
                    reasons = reasons.ifEmpty { listOf("tidak_ada_indikator_buruk_sederhana") },
                    width = w,
                    height = h,
                    blurMetric = blur
                )
            )
        }

    private fun estimateLaplacianVariance(bmp: android.graphics.Bitmap): Double? {
        val w = bmp.width
        val h = bmp.height
        if (w < 3 || h < 3) return null
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        fun luma(x: Int, y: Int) = pixels[y * w + x] and 0xFF
        var sum = 0.0
        var sumSq = 0.0
        var n = 0
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val lap = abs(
                    -4 * luma(x, y) + luma(x - 1, y) + luma(x + 1, y) + luma(x, y - 1) + luma(x, y + 1)
                ).toDouble()
                sum += lap
                sumSq += lap * lap
                n++
            }
        }
        if (n == 0) return null
        val mean = sum / n
        return (sumSq / n) - (mean * mean)
    }

    private fun meanLuma(bmp: android.graphics.Bitmap): Double {
        val w = bmp.width
        val h = bmp.height
        val step = maxOf(1, (w * h) / 5000)
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        var sum = 0L
        var n = 0
        var i = 0
        while (i < pixels.size) {
            sum += pixels[i] and 0xFF
            n++
            i += step
        }
        return if (n == 0) 0.0 else sum.toDouble() / n
    }
}
