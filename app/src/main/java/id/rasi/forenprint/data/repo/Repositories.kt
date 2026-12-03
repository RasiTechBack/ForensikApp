package id.rasi.forenprint.data.repo

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import id.rasi.forenprint.data.db.AuditDao
import id.rasi.forenprint.data.db.AuditEventEntity
import id.rasi.forenprint.data.db.ComparisonDao
import id.rasi.forenprint.data.db.ComparisonEntity
import id.rasi.forenprint.data.db.ConsentDao
import id.rasi.forenprint.data.db.ConsentEntity
import id.rasi.forenprint.data.db.ReportDao
import id.rasi.forenprint.data.db.ReportEntity
import id.rasi.forenprint.data.db.SampleDao
import id.rasi.forenprint.data.db.SampleEntity
import id.rasi.forenprint.data.db.SubjectDao
import id.rasi.forenprint.data.db.SubjectEntity
import id.rasi.forenprint.data.model.AiSummaryResult
import id.rasi.forenprint.data.model.AiTask
import id.rasi.forenprint.data.model.ComparisonState
import id.rasi.forenprint.data.model.EngineError
import id.rasi.forenprint.data.model.EngineResult
import id.rasi.forenprint.data.model.FingerPosition
import id.rasi.forenprint.data.model.HomeSummary
import id.rasi.forenprint.data.model.QualityState
import id.rasi.forenprint.data.model.ScaleState
import id.rasi.forenprint.data.secure.SecureFileStore
import id.rasi.forenprint.engine.AiSummaryRepository
import id.rasi.forenprint.engine.ConsentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class AuditRepository(private val auditDao: AuditDao) {
    suspend fun log(action: String, resourceType: String) {
        auditDao.insert(
            AuditEventEntity(
                id = UUID.randomUUID().toString(),
                action = action,
                resourceType = resourceType,
                timestamp = System.currentTimeMillis()
            )
        )
    }
}

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    /**
     * Seed proxy URL / AI toggle from BuildConfig — never stores API keys.
     * Debug builds always refresh away from emulator-only loopback (10.0.2.2)
     * so physical devices use the compiled HTTPS proxy URL.
     */
    fun applyBuildDefaultsIfNeeded() {
        val proxy = id.rasi.forenprint.BuildConfig.AI_PROXY_BASE_URL
        val stored = prefs.getString(KEY_PROXY, "") ?: ""
        val staleLoopback = stored.contains("10.0.2.2") || stored.contains("127.0.0.1")
        if (proxy.isNotBlank() && (stored.isBlank() || staleLoopback)) {
            setProxyBaseUrl(proxy)
        }
        if (!prefs.contains(KEY_AI)) {
            setAiEnabled(id.rasi.forenprint.BuildConfig.AI_ENABLED_DEFAULT)
        }
        prefs.edit().putBoolean(KEY_SEEDED, true).apply()
    }

    fun isAiEnabled(): Boolean = prefs.getBoolean(KEY_AI, id.rasi.forenprint.BuildConfig.AI_ENABLED_DEFAULT)
    fun setAiEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_AI, enabled).apply()
    fun proxyBaseUrl(): String {
        // Debug: prefer BuildConfig so phone APK tracks the current public proxy tunnel.
        if (id.rasi.forenprint.BuildConfig.DEBUG) {
            val builtIn = id.rasi.forenprint.BuildConfig.AI_PROXY_BASE_URL
            if (builtIn.isNotBlank()) return builtIn
        }
        val stored = prefs.getString(KEY_PROXY, "") ?: ""
        return stored.ifBlank { id.rasi.forenprint.BuildConfig.AI_PROXY_BASE_URL }
    }
    fun setProxyBaseUrl(url: String) = prefs.edit().putString(KEY_PROXY, url).apply()
    companion object {
        private const val KEY_AI = "ai_enabled"
        private const val KEY_PROXY = "ai_proxy_base_url_dev_only"
        private const val KEY_SEEDED = "ai_defaults_seeded_v2"
    }
}

class ConsentRepositoryImpl(
    private val consentDao: ConsentDao,
    private val subjectDao: SubjectDao,
    private val sampleDao: SampleDao,
    private val secureFileStore: SecureFileStore,
    private val auditRepository: AuditRepository
) : ConsentRepository {
    override suspend fun grant(purpose: String): EngineResult<String> = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        consentDao.upsert(ConsentEntity(id, purpose, System.currentTimeMillis(), null))
        auditRepository.log("consent_granted", "consent")
        EngineResult.Ok(id)
    }

    override suspend fun revoke(consentId: String): EngineResult<Unit> = withContext(Dispatchers.IO) {
        val consent = consentDao.get(consentId)
            ?: return@withContext EngineResult.Err(EngineError.InvalidInput("consent_missing"))
        consentDao.update(consent.copy(revokedAt = System.currentTimeMillis()))
        // Related samples/files should be deleted by caller using subject linkage.
        subjectDao.deleteByConsent(consentId)
        auditRepository.log("consent_revoked", "consent")
        EngineResult.Ok(Unit)
    }

    suspend fun createSubject(consentId: String, label: String?): SubjectEntity {
        val id = "SUB-" + UUID.randomUUID().toString().take(8).uppercase()
        val entity = SubjectEntity(
            id = id,
            labelEncrypted = label?.takeIf { it.isNotBlank() }?.let { secureFileStore.encryptField(it) },
            consentId = consentId,
            createdAt = System.currentTimeMillis()
        )
        subjectDao.upsert(entity)
        return entity
    }
}

class SampleRepository(
    private val sampleDao: SampleDao,
    private val secureFileStore: SecureFileStore,
    private val auditRepository: AuditRepository
) {
    suspend fun saveOriginal(
        bytes: ByteArray,
        fingerPosition: FingerPosition,
        subjectId: String?,
        isSynthetic: Boolean,
        qualityState: QualityState,
        qualityReasons: List<String>,
        width: Int,
        height: Int
    ): SampleEntity = withContext(Dispatchers.IO) {
        val id = "SMP-" + UUID.randomUUID().toString().take(8).uppercase()
        val hash = secureFileStore.sha256(bytes)
        val ref = secureFileStore.saveEncrypted("$id/original.bin", bytes)
        val entity = SampleEntity(
            id = id,
            subjectId = subjectId,
            fingerPosition = fingerPosition,
            capturedAt = System.currentTimeMillis(),
            originalRef = ref,
            processedRef = null,
            bwRef = null,
            qualityState = qualityState,
            qualityReasons = qualityReasons.joinToString(";"),
            sha256Original = hash,
            engineVersion = null,
            scaleState = ScaleState.UNVERIFIED,
            isSynthetic = isSynthetic,
            width = width,
            height = height,
            aiSummary = null,
            featureTags = null,
            vectorSvg = null,
            personLabel = null,
            personNotes = null
        )
        sampleDao.upsert(entity)
        auditRepository.log("sample_saved", "sample")
        entity
    }

    suspend fun saveWithAi(
        bytes: ByteArray,
        fingerPosition: FingerPosition,
        qualityState: QualityState,
        qualityReasons: List<String>,
        width: Int,
        height: Int,
        aiSummary: String?,
        featureTags: List<String>,
        vectorSvg: String?,
        bwBytes: ByteArray?,
        personLabel: String? = null,
        personNotes: String? = null
    ): SampleEntity = withContext(Dispatchers.IO) {
        val saved = saveOriginal(
            bytes = bytes,
            fingerPosition = fingerPosition,
            subjectId = null,
            isSynthetic = false,
            qualityState = qualityState,
            qualityReasons = qualityReasons,
            width = width,
            height = height
        )
        var updated = saved.copy(
            aiSummary = aiSummary,
            featureTags = featureTags.joinToString(","),
            vectorSvg = vectorSvg,
            personLabel = personLabel,
            personNotes = personNotes,
            engineVersion = "openai-vision"
        )
        if (bwBytes != null) {
            val bwRef = secureFileStore.saveEncrypted("${saved.id}/bw.png", bwBytes)
            updated = updated.copy(bwRef = bwRef, processedRef = bwRef)
        }
        sampleDao.update(updated)
        auditRepository.log("sample_ai_saved", "sample")
        updated
    }

    suspend fun updatePerson(sampleId: String, label: String?, notes: String?): SampleEntity? =
        withContext(Dispatchers.IO) {
            val existing = sampleDao.get(sampleId) ?: return@withContext null
            val updated = existing.copy(personLabel = label, personNotes = notes)
            sampleDao.update(updated)
            updated
        }

    /** Local tag overlap match against saved records (not biometric AFIS). */
    suspend fun findLocalMatch(tags: List<String>, minScore: Float = 0.35f): id.rasi.forenprint.data.model.LocalMatch? =
        withContext(Dispatchers.IO) {
            if (tags.isEmpty()) return@withContext null
            val needle = tags.map { it.lowercase().trim() }.filter { it.isNotBlank() }.toSet()
            if (needle.isEmpty()) return@withContext null
            var best: id.rasi.forenprint.data.model.LocalMatch? = null
            for (s in sampleDao.getAll().filter { !it.isSynthetic && !it.featureTags.isNullOrBlank() }) {
                val have = s.featureTags!!.split(',').map { it.lowercase().trim() }.filter { it.isNotBlank() }.toSet()
                if (have.isEmpty()) continue
                val inter = needle.intersect(have).size.toFloat()
                val union = needle.union(have).size.toFloat().coerceAtLeast(1f)
                val score = inter / union
                if (score >= minScore && (best == null || score > best!!.score)) {
                    best = id.rasi.forenprint.data.model.LocalMatch(
                        sampleId = s.id,
                        personLabel = s.personLabel,
                        personNotes = s.personNotes,
                        score = score,
                        featureTags = have.toList()
                    )
                }
            }
            best
        }

    suspend fun attachProcessed(sampleId: String, clean: ByteArray, bw: ByteArray, engineVersion: String): SampleEntity? =
        withContext(Dispatchers.IO) {
            val existing = sampleDao.get(sampleId) ?: return@withContext null
            val cleanRef = secureFileStore.saveEncrypted("$sampleId/clean.png", clean)
            val bwRef = secureFileStore.saveEncrypted("$sampleId/bw.png", bw)
            val updated = existing.copy(
                processedRef = cleanRef,
                bwRef = bwRef,
                engineVersion = engineVersion
            )
            sampleDao.update(updated)
            auditRepository.log("sample_processed", "sample")
            updated
        }

    suspend fun get(id: String) = sampleDao.get(id)
    fun observeAll(): Flow<List<SampleEntity>> = sampleDao.observeAll()
    suspend fun getAll() = sampleDao.getAll()
    suspend fun readOriginal(sample: SampleEntity) = secureFileStore.readDecrypted(sample.originalRef)
    suspend fun readProcessed(sample: SampleEntity) = sample.processedRef?.let { secureFileStore.readDecrypted(it) }
    suspend fun readBw(sample: SampleEntity) = sample.bwRef?.let { secureFileStore.readDecrypted(it) }
    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        val s = sampleDao.get(id) ?: return@withContext
        secureFileStore.delete(s.originalRef)
        s.processedRef?.let { secureFileStore.delete(it) }
        s.bwRef?.let { secureFileStore.delete(it) }
        sampleDao.delete(id)
        auditRepository.log("sample_deleted", "sample")
    }

    /** Removes demo/synthetic fixtures so the educational app never presents seeded data as real. */
    suspend fun purgeSyntheticSamples() = withContext(Dispatchers.IO) {
        sampleDao.getSynthetic().forEach { delete(it.id) }
    }

    suspend fun homeSummary(comparisonCount: Int, reportCount: Int): HomeSummary = withContext(Dispatchers.IO) {
        HomeSummary(
            samples = sampleDao.count(),
            inspections = sampleDao.countProcessed(),
            comparisons = comparisonCount,
            reports = reportCount
        )
    }
}

class ArchiveRepository(
    private val sampleDao: SampleDao,
    private val subjectDao: SubjectDao
) {
    fun observeSamples() = sampleDao.observeAll()
    suspend fun search(query: String, finger: FingerPosition?): List<SampleEntity> {
        val base = if (query.isBlank()) sampleDao.getAll() else sampleDao.searchById(query)
        return if (finger == null || finger == FingerPosition.UNKNOWN) base else base.filter { it.fingerPosition == finger }
    }
    suspend fun subjectLabel(subjectId: String?, store: SecureFileStore): String? {
        if (subjectId == null) return null
        return store.decryptField(subjectDao.get(subjectId)?.labelEncrypted)
    }
}

class ComparisonRepository(
    private val comparisonDao: ComparisonDao,
    private val auditRepository: AuditRepository
) {
    fun observeAll() = comparisonDao.observeAll()
    suspend fun count() = comparisonDao.count()
    suspend fun save(
        sampleAId: String,
        sampleBId: String,
        state: ComparisonState,
        notes: String?,
        engineVersion: String,
        isDemo: Boolean,
        encryptNotes: (String) -> String
    ): ComparisonEntity {
        val entity = ComparisonEntity(
            id = "CMP-" + UUID.randomUUID().toString().take(8).uppercase(),
            sampleAId = sampleAId,
            sampleBId = sampleBId,
            state = state,
            notesEncrypted = notes?.takeIf { it.isNotBlank() }?.let(encryptNotes),
            createdAt = System.currentTimeMillis(),
            engineVersion = engineVersion,
            isDemo = isDemo
        )
        comparisonDao.upsert(entity)
        auditRepository.log("comparison_saved", "comparison")
        return entity
    }
}

class ReportRepository(
    private val reportDao: ReportDao,
    private val auditRepository: AuditRepository
) {
    fun observeAll() = reportDao.observeAll()
    suspend fun count() = reportDao.count()
    suspend fun create(sampleId: String?, comparisonId: String?, title: String, fileRef: String?): ReportEntity {
        val entity = ReportEntity(
            id = "RPT-" + UUID.randomUUID().toString().take(8).uppercase(),
            comparisonId = comparisonId,
            sampleId = sampleId,
            createdAt = System.currentTimeMillis(),
            fileRef = fileRef,
            aiSummary = null,
            title = title
        )
        reportDao.upsert(entity)
        auditRepository.log("report_created", "report")
        return entity
    }
    suspend fun updateAiSummary(id: String, summary: String?) {
        val existing = reportDao.get(id) ?: return
        reportDao.update(existing.copy(aiSummary = summary))
    }
    suspend fun get(id: String) = reportDao.get(id)
}

class AiSummaryRepositoryImpl(
    private val settingsRepository: SettingsRepository
) : AiSummaryRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    override suspend fun summarize(
        task: AiTask,
        locale: String,
        facts: Map<String, Any?>
    ): EngineResult<AiSummaryResult> = withContext(Dispatchers.IO) {
        if (!settingsRepository.isAiEnabled()) {
            return@withContext EngineResult.Ok(localFallback(task, facts))
        }
        val base = settingsRepository.proxyBaseUrl().trim().trimEnd('/')
        if (base.isBlank()) {
            return@withContext EngineResult.Ok(localFallback(task, facts))
        }
        val allowed = setOf(
            "blurStatus", "lightingCategory", "widthPx", "heightPx",
            "processingMethod", "inspectionStatus", "limitationsPreset"
        )
        val cleanFacts = JSONObject()
        facts.forEach { (k, v) ->
            if (k in allowed && v != null) cleanFacts.put(k, v)
        }
        val bodyJson = JSONObject()
            .put("task", task.name)
            .put("locale", locale)
            .put("facts", cleanFacts)
        return@withContext try {
            val req = Request.Builder()
                .url("$base/v1/summary")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use EngineResult.Ok(localFallback(task, facts))
                }
                val text = resp.body?.string().orEmpty()
                val json = JSONObject(text)
                val summary = json.optString("summary")
                if (summary.isBlank()) return@use EngineResult.Ok(localFallback(task, facts))
                EngineResult.Ok(
                    AiSummaryResult(
                        summary = summary,
                        observations = json.optJSONArray("observations").toStringList(),
                        limitations = json.optJSONArray("limitations").toStringList(),
                        suggestions = json.optJSONArray("suggestions").toStringList(),
                        fromLocalFallback = false
                    )
                )
            }
        } catch (_: Exception) {
            EngineResult.Ok(localFallback(task, facts))
        }
    }

    private fun localFallback(task: AiTask, facts: Map<String, Any?>): AiSummaryResult {
        val summary = when (task) {
            AiTask.SUMMARY -> "Ringkasan lokal berdasarkan fakta nonidentifying yang tersedia."
            AiTask.QUALITY_TIPS -> "Periksa fokus, pencahayaan merata, dan framing. Ulangi foto jika blur."
            AiTask.EXPLAIN_TERM -> "Istilah forensik dijelaskan secara edukatif; bukan keputusan identitas."
            AiTask.REPORT_DRAFT -> "Draf narasi lokal: pemeriksaan visual citra edukatif tanpa klaim identitas."
            AiTask.LIMITATIONS -> "Prototipe lokal, bukan AFIS resmi, bukan bukti hukum."
        }
        return AiSummaryResult(
            summary = summary,
            observations = listOfNotNull(facts["inspectionStatus"]?.toString()),
            limitations = listOf(
                "Bukan AFIS resmi",
                "Bukan alat pembuktian hukum",
                "Skala/DPI tidak diverifikasi kecuali dikalibrasi"
            ),
            suggestions = listOf("Gunakan pencahayaan merata", "Hindari blur", "Simpan foto asli tanpa mengubah piksel"),
            fromLocalFallback = true
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
