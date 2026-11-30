package id.rasi.forenprint.data

import android.content.Context
import id.rasi.forenprint.data.db.ForenPrintDatabase
import id.rasi.forenprint.data.repo.AiSummaryRepositoryImpl
import id.rasi.forenprint.data.repo.ArchiveRepository
import id.rasi.forenprint.data.repo.AuditRepository
import id.rasi.forenprint.data.repo.ComparisonRepository
import id.rasi.forenprint.data.repo.ConsentRepositoryImpl
import id.rasi.forenprint.data.repo.OpenAiAnalyzeRepository
import id.rasi.forenprint.data.repo.ReportRepository
import id.rasi.forenprint.data.repo.SampleRepository
import id.rasi.forenprint.data.repo.SettingsRepository
import id.rasi.forenprint.data.secure.SecureFileStore
import id.rasi.forenprint.engine.BitmapEnhancementEngine
import id.rasi.forenprint.engine.CameraXCaptureProvider
import id.rasi.forenprint.engine.LocalQualityEvaluator
import id.rasi.forenprint.engine.PdfReportExporter
import id.rasi.forenprint.engine.VisualComparisonEngine

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: ForenPrintDatabase = ForenPrintDatabase.get(appContext)
    val secureFileStore = SecureFileStore(appContext)
    val settingsRepository = SettingsRepository(appContext)
    val auditRepository = AuditRepository(database.auditDao())
    val consentRepository = ConsentRepositoryImpl(database.consentDao(), database.subjectDao(), database.sampleDao(), secureFileStore, auditRepository)
    val sampleRepository = SampleRepository(database.sampleDao(), secureFileStore, auditRepository)
    val archiveRepository = ArchiveRepository(database.sampleDao(), database.subjectDao())
    val comparisonRepository = ComparisonRepository(database.comparisonDao(), auditRepository)
    val reportRepository = ReportRepository(database.reportDao(), auditRepository)
    val captureProvider = CameraXCaptureProvider()
    val enhancementEngine = BitmapEnhancementEngine()
    val qualityEvaluator = LocalQualityEvaluator()
    val comparisonEngine = VisualComparisonEngine()
    val reportExporter = PdfReportExporter(appContext, secureFileStore)
    val aiSummaryRepository = AiSummaryRepositoryImpl(settingsRepository)
    val openAiAnalyzeRepository = OpenAiAnalyzeRepository(settingsRepository)
}
