package id.rasi.forenprint.data.model

enum class FingerPosition {
    THUMB_R, INDEX_R, MIDDLE_R, RING_R, LITTLE_R,
    THUMB_L, INDEX_L, MIDDLE_L, RING_L, LITTLE_L,
    UNKNOWN
}

enum class QualityState { UNKNOWN, LOW, ACCEPTABLE }

enum class ScaleState { UNKNOWN, UNVERIFIED, CALIBRATED }

enum class ComparisonState { VISUAL_ONLY, INCONCLUSIVE, EXPERIMENTAL_SCORE }

enum class AiTask { SUMMARY, QUALITY_TIPS, EXPLAIN_TERM, REPORT_DRAFT, LIMITATIONS }

data class HomeSummary(
    val samples: Int,
    val inspections: Int,
    val comparisons: Int,
    val reports: Int
)

data class EnhancementResult(
    val cleanPng: ByteArray,
    val bwPng: ByteArray,
    val engineVersion: String,
    val parameters: Map<String, String>
)

data class QualityResult(
    val state: QualityState,
    val reasons: List<String>,
    val width: Int,
    val height: Int,
    val blurMetric: Double?
)

data class ComparisonResult(
    val state: ComparisonState,
    val notes: String,
    val rawScore: Double? = null,
    val engineVersion: String,
    val isDemo: Boolean = false
)

data class AiSummaryResult(
    val summary: String,
    val observations: List<String>,
    val limitations: List<String>,
    val suggestions: List<String>,
    val fromLocalFallback: Boolean
)

sealed class EngineError(message: String) : Exception(message) {
    class NotAvailable(message: String) : EngineError(message)
    class InvalidInput(message: String) : EngineError(message)
    class ProcessingFailed(message: String) : EngineError(message)
    class ConsentRequired(message: String) : EngineError(message)
    class Rejected(message: String) : EngineError(message)
    class Network(message: String) : EngineError(message)
}

sealed class EngineResult<out T> {
    data class Ok<T>(val value: T) : EngineResult<T>()
    data class Err(val error: EngineError) : EngineResult<Nothing>()
}
