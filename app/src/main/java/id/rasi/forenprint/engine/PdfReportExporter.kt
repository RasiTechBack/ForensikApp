package id.rasi.forenprint.engine

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import id.rasi.forenprint.data.model.EngineError
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.secure.SecureFileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PdfReportExporter(
    private val context: Context,
    private val secureFileStore: SecureFileStore
) : ReportExporter {
    override suspend fun exportPdf(
        reportId: String,
        sampleIds: List<String>,
        observations: String,
        limitations: String,
        hashes: List<String>,
        includeImages: Boolean,
        imageBytes: List<ByteArray>,
        aiSummary: String?
    ): EngineResult<Uri> = withContext(Dispatchers.IO) {
        try {
            val doc = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 points
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true }
            val bodyPaint = Paint().apply { textSize = 11f }
            val smallPaint = Paint().apply { textSize = 9f }
            var y = 48f
            canvas.drawText("ForenPrint — Laporan Pemeriksaan", 40f, y, titlePaint)
            y += 24f
            val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            canvas.drawText("Nomor: $reportId", 40f, y, bodyPaint); y += 16f
            canvas.drawText("Tanggal: $date", 40f, y, bodyPaint); y += 16f
            canvas.drawText("ID sampel (pseudonim): ${sampleIds.joinToString()}", 40f, y, bodyPaint); y += 20f
            canvas.drawText("Observasi:", 40f, y, bodyPaint); y += 14f
            for (line in wrap(observations, 80)) {
                canvas.drawText(line, 40f, y, bodyPaint); y += 14f
            }
            y += 8f
            canvas.drawText("Batasan:", 40f, y, bodyPaint); y += 14f
            for (line in wrap(limitations, 80)) {
                canvas.drawText(line, 40f, y, bodyPaint); y += 14f
            }
            y += 8f
            canvas.drawText("Hash integritas (SHA-256):", 40f, y, bodyPaint); y += 14f
            hashes.forEach {
                canvas.drawText(it.take(64), 40f, y, smallPaint); y += 12f
            }
            if (!aiSummary.isNullOrBlank()) {
                y += 8f
                canvas.drawText("Ringkasan AI (draf, perlu review):", 40f, y, bodyPaint); y += 14f
                for (line in wrap(aiSummary, 80)) {
                    canvas.drawText(line, 40f, y, smallPaint); y += 12f
                }
            }
            canvas.drawText("Halaman 1", 520f, 820f, smallPaint)
            doc.finishPage(page)

            if (includeImages && imageBytes.isNotEmpty()) {
                imageBytes.take(2).forEachIndexed { idx, bytes ->
                    val info = PdfDocument.PageInfo.Builder(595, 842, idx + 2).create()
                    val p = doc.startPage(info)
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        val maxW = 500f
                        val scale = maxW / bmp.width
                        val dw = maxW
                        val dh = bmp.height * scale
                        p.canvas.drawBitmap(
                            bmp,
                            null,
                            android.graphics.RectF(40f, 40f, 40f + dw, 40f + dh),
                            null
                        )
                    }
                    p.canvas.drawText("Lampiran ${idx + 1}", 40f, 820f, smallPaint)
                    doc.finishPage(p)
                }
            }

            val outFile = File(context.cacheDir, "$reportId.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()
            // Also store encrypted copy reference name
            secureFileStore.saveEncrypted("reports/$reportId.pdf", outFile.readBytes())
            val uri = FileProvider.getUriForFile(
                context,
                context.packageName + ".fileprovider",
                outFile
            )
            EngineResult.Ok(uri)
        } catch (_: Exception) {
            EngineResult.Err(EngineError.ProcessingFailed("pdf_export_failed"))
        }
    }

    private fun wrap(text: String, width: Int): List<String> {
        if (text.isBlank()) return listOf("-")
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.length + word.length + 1 > width) {
                lines += current.toString()
                current = StringBuilder(word)
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }
}
