package id.rasi.forenprint.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import id.rasi.forenprint.data.model.EngineError
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.EnhancementResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Local image enhancement using documented OpenCV-equivalent operations
 * implemented with Android Bitmap APIs so the project builds without a
 * proprietary/native OpenCV binary. Operations: grayscale, mild denoise
 * (box blur + original mix), contrast stretch, binary threshold.
 * Does NOT invent ridges, inpaint, or super-resolve.
 */
class BitmapEnhancementEngine : ImageEnhancementEngine {
    override val engineVersion: String = "bitmap-opencv-compatible-1.0.0"

    override suspend fun enhance(originalPngOrJpeg: ByteArray): EngineResult<EnhancementResult> =
        withContext(Dispatchers.Default) {
            try {
                val src = BitmapFactory.decodeByteArray(originalPngOrJpeg, 0, originalPngOrJpeg.size)
                    ?: return@withContext EngineResult.Err(EngineError.InvalidInput("decode_failed"))
                val gray = toGrayscale(src)
                val denoised = mildDenoise(gray)
                val contrast = stretchContrast(denoised)
                val bw = threshold(contrast, 128)
                val cleanPng = toPng(contrast)
                val bwPng = toPng(bw)
                if (src != gray) src.recycle()
                EngineResult.Ok(
                    EnhancementResult(
                        cleanPng = cleanPng,
                        bwPng = bwPng,
                        engineVersion = engineVersion,
                        parameters = mapOf(
                            "grayscale" to "luma",
                            "denoise" to "box3_mix0.5",
                            "contrast" to "minmax_stretch",
                            "threshold" to "128",
                            "generative" to "false"
                        )
                    )
                )
            } catch (_: Exception) {
                EngineResult.Err(EngineError.ProcessingFailed("enhance_failed"))
            }
        }

    private fun toGrayscale(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint()
        val cm = ColorMatrix().apply { setSaturation(0f) }
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun mildDenoise(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var sum = 0
                var count = 0
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx in 0 until w && ny in 0 until h) {
                        sum += pixels[ny * w + nx] and 0xFF
                        count++
                    }
                }
                val avg = sum / count
                val orig = pixels[y * w + x] and 0xFF
                val mixed = ((orig + avg) / 2).coerceIn(0, 255)
                out[y * w + x] = (0xFF shl 24) or (mixed shl 16) or (mixed shl 8) or mixed
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun stretchContrast(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        var minV = 255
        var maxV = 0
        for (p in pixels) {
            val v = p and 0xFF
            minV = min(minV, v)
            maxV = max(maxV, v)
        }
        val range = (maxV - minV).coerceAtLeast(1)
        val out = IntArray(w * h)
        for (i in pixels.indices) {
            val v = pixels[i] and 0xFF
            val stretched = ((v - minV) * 255 / range).coerceIn(0, 255)
            out[i] = (0xFF shl 24) or (stretched shl 16) or (stretched shl 8) or stretched
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun threshold(src: Bitmap, t: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (i in pixels.indices) {
            val v = if ((pixels[i] and 0xFF) >= t) 255 else 0
            out[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun toPng(bitmap: Bitmap): ByteArray {
        val bos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
        return bos.toByteArray()
    }
}
