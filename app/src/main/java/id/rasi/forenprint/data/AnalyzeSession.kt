package id.rasi.forenprint.data

import id.rasi.forenprint.data.model.AnalyzeResult
import id.rasi.forenprint.data.model.LocalMatch

/**
 * In-memory handoff between Camera → Result (single process).
 */
object AnalyzeSession {
    @Volatile var lastImageBytes: ByteArray? = null
    @Volatile var lastMime: String = "image/jpeg"
    @Volatile var lastAnalyze: AnalyzeResult? = null
    @Volatile var lastMatch: LocalMatch? = null
    @Volatile var lastSampleId: String? = null
    @Volatile var lastBwPng: ByteArray? = null

    fun clear() {
        lastImageBytes = null
        lastAnalyze = null
        lastMatch = null
        lastSampleId = null
        lastBwPng = null
    }
}
