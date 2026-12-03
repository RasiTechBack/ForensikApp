package id.rasi.forenprint.data.repo

import id.rasi.forenprint.data.model.AnalyzeResult
import id.rasi.forenprint.data.model.CompareAiResult
import id.rasi.forenprint.data.model.EngineError
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.MinutiaHint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import android.util.Base64
import java.util.concurrent.TimeUnit

class OpenAiAnalyzeRepository(
    private val settingsRepository: SettingsRepository
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun analyze(
        imageBytes: ByteArray,
        mimeType: String = "image/jpeg",
        locale: String = "id",
        generateVector: Boolean = true
    ): EngineResult<AnalyzeResult> = withContext(Dispatchers.IO) {
        val base = settingsRepository.proxyBaseUrl().trim().trimEnd('/')
        if (base.isBlank()) {
            return@withContext EngineResult.Ok(localFallback())
        }
        val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
        val body = JSONObject()
            .put("locale", if (locale.startsWith("en")) "en" else "id")
            .put("mimeType", mimeType)
            .put("imageBase64", b64)
            .put("generateVector", generateVector)
        return@withContext try {
            val req = Request.Builder()
                .url("$base/v1/analyze")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use EngineResult.Ok(localFallback())
                val json = JSONObject(resp.body?.string().orEmpty())
                EngineResult.Ok(parseAnalyze(json, fromLocal = false))
            }
        } catch (_: Exception) {
            EngineResult.Ok(localFallback())
        }
    }

    suspend fun compareAi(
        items: List<CompareItem>,
        locale: String = "id"
    ): EngineResult<CompareAiResult> = withContext(Dispatchers.IO) {
        val base = settingsRepository.proxyBaseUrl().trim().trimEnd('/')
        if (base.isBlank()) {
            return@withContext EngineResult.Err(EngineError.NotAvailable("AI proxy unavailable"))
        }
        val arr = JSONArray()
        items.take(5).forEach { item ->
            val o = JSONObject()
                .put("id", item.id)
            item.featureTags?.let { tags ->
                o.put("featureTags", JSONArray(tags))
            }
            item.summary?.let { o.put("summary", it) }
            item.imageBytes?.let { bytes ->
                o.put("imageBase64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                o.put("mimeType", item.mimeType)
            }
            arr.put(o)
        }
        val body = JSONObject()
            .put("locale", if (locale.startsWith("en")) "en" else "id")
            .put("items", arr)
        return@withContext try {
            val req = Request.Builder()
                .url("$base/v1/compare-ai")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use EngineResult.Err(EngineError.Network("AI compare failed"))
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val pairs = json.optJSONArray("pairs")
                val pairNotes = mutableListOf<String>()
                if (pairs != null) {
                    for (i in 0 until pairs.length()) {
                        val p = pairs.opt(i)
                        pairNotes += when (p) {
                            is JSONObject -> "${p.optString("a")}-${p.optString("b")}: ${p.optString("note")}"
                            else -> p.toString()
                        }
                    }
                }
                EngineResult.Ok(
                    CompareAiResult(
                        summary = json.optString("summary", "INCONCLUSIVE"),
                        conclusion = json.optString("conclusion", "INCONCLUSIVE"),
                        pairs = pairNotes,
                        limitations = json.optJSONArray("limitations").toStringList()
                    )
                )
            }
        } catch (e: Exception) {
            EngineResult.Err(EngineError.Network(e.message ?: "compare failed"))
        }
    }

    data class CompareItem(
        val id: String,
        val featureTags: List<String>? = null,
        val summary: String? = null,
        val imageBytes: ByteArray? = null,
        val mimeType: String = "image/jpeg"
    )

    private fun parseAnalyze(json: JSONObject, fromLocal: Boolean): AnalyzeResult {
        val hints = mutableListOf<MinutiaHint>()
        val arr = json.optJSONArray("minutiaeHints")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                hints += MinutiaHint(
                    type = o.optString("type", "unknown"),
                    xNorm = o.optDouble("xNorm", 0.5).toFloat(),
                    yNorm = o.optDouble("yNorm", 0.5).toFloat(),
                    note = o.optString("note")
                )
            }
        }
        return AnalyzeResult(
            summary = json.optString("summary"),
            quality = json.optString("quality", "unknown"),
            ridgeClarity = json.optString("ridgeClarity"),
            observations = json.optJSONArray("observations").toStringList(),
            minutiaeHints = hints,
            limitations = json.optJSONArray("limitations").toStringList(),
            suggestions = json.optJSONArray("suggestions").toStringList(),
            featureTags = json.optJSONArray("featureTags").toStringList(),
            vectorSvg = json.optString("vectorSvg").ifBlank { null },
            matchHints = json.optJSONArray("matchHints").toStringList(),
            fromLocalFallback = fromLocal
        )
    }

    private fun localFallback(): AnalyzeResult = AnalyzeResult(
        summary = "Proxy AI tidak terjangkau. Aktifkan backend OpenAI untuk analisis lengkap.",
        quality = "unknown",
        ridgeClarity = "belum dievaluasi online",
        observations = emptyList(),
        minutiaeHints = emptyList(),
        limitations = listOf("Butuh koneksi ke proxy AI", "Bukan AFIS resmi"),
        suggestions = listOf("Pastikan proxy AI HTTPS terjangkau dari HP (bukan 10.0.2.2)"),
        featureTags = emptyList(),
        vectorSvg = null,
        matchHints = emptyList(),
        fromLocalFallback = true
    )

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
