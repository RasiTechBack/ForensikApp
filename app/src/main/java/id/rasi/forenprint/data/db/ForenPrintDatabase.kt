package id.rasi.forenprint.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        SubjectEntity::class,
        ConsentEntity::class,
        SampleEntity::class,
        ComparisonEntity::class,
        ReportEntity::class,
        AuditEventEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ForenPrintDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun consentDao(): ConsentDao
    abstract fun sampleDao(): SampleDao
    abstract fun comparisonDao(): ComparisonDao
    abstract fun reportDao(): ReportDao
    abstract fun auditDao(): AuditDao

    companion object {
        @Volatile private var instance: ForenPrintDatabase? = null

        fun get(context: Context): ForenPrintDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ForenPrintDatabase::class.java,
                    "forenprint.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
