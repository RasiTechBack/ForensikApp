package id.rasi.forenprint.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import id.rasi.forenprint.data.model.ComparisonState
import id.rasi.forenprint.data.model.FingerPosition
import id.rasi.forenprint.data.model.QualityState
import id.rasi.forenprint.data.model.ScaleState

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey val id: String,
    val labelEncrypted: String?,
    val consentId: String,
    val createdAt: Long
)

@Entity(tableName = "consents")
data class ConsentEntity(
    @PrimaryKey val id: String,
    val purpose: String,
    val grantedAt: Long,
    val revokedAt: Long?
)

@Entity(tableName = "samples")
data class SampleEntity(
    @PrimaryKey val id: String,
    val subjectId: String?,
    val fingerPosition: FingerPosition,
    val capturedAt: Long,
    val originalRef: String,
    val processedRef: String?,
    val bwRef: String?,
    val qualityState: QualityState,
    val qualityReasons: String?,
    val sha256Original: String,
    val engineVersion: String?,
    val scaleState: ScaleState,
    val isSynthetic: Boolean,
    val width: Int,
    val height: Int,
    /** AI analysis JSON / summary text */
    val aiSummary: String? = null,
    /** Comma-separated feature tags for local matching */
    val featureTags: String? = null,
    /** SVG vector from AI (may be large; kept local only) */
    val vectorSvg: String? = null,
    /** Person display label (local) */
    val personLabel: String? = null,
    /** Free-form person notes (local, not NIK) */
    val personNotes: String? = null
)

@Entity(tableName = "comparisons")
data class ComparisonEntity(
    @PrimaryKey val id: String,
    val sampleAId: String,
    val sampleBId: String,
    val state: ComparisonState,
    val notesEncrypted: String?,
    val createdAt: Long,
    val engineVersion: String,
    val isDemo: Boolean
)

@Entity(tableName = "reports")
data class ReportEntity(
    @PrimaryKey val id: String,
    val comparisonId: String?,
    val sampleId: String?,
    val createdAt: Long,
    val fileRef: String?,
    val aiSummary: String?,
    val title: String
)

@Entity(tableName = "audit_events")
data class AuditEventEntity(
    @PrimaryKey val id: String,
    val action: String,
    val resourceType: String,
    val timestamp: Long
)
