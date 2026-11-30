package id.rasi.forenprint.data.model

data class MinutiaHint(
    val type: String,
    val xNorm: Float,
    val yNorm: Float,
    val note: String
)

data class AnalyzeResult(
    val summary: String,
    val quality: String,
    val ridgeClarity: String,
    val observations: List<String>,
    val minutiaeHints: List<MinutiaHint>,
    val limitations: List<String>,
    val suggestions: List<String>,
    val featureTags: List<String>,
    val vectorSvg: String?,
    val matchHints: List<String>,
    val fromLocalFallback: Boolean
)

data class CompareAiResult(
    val summary: String,
    val conclusion: String,
    val pairs: List<String>,
    val limitations: List<String>
)

data class LocalMatch(
    val sampleId: String,
    val personLabel: String?,
    val personNotes: String?,
    val score: Float,
    val featureTags: List<String>
)
