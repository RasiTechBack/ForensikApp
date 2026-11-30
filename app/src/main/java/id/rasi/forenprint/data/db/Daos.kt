package id.rasi.forenprint.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import id.rasi.forenprint.data.model.FingerPosition
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: SubjectEntity)
    @Query("SELECT * FROM subjects WHERE id = :id") suspend fun get(id: String): SubjectEntity?
    @Query("DELETE FROM subjects WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM subjects WHERE consentId = :consentId") suspend fun deleteByConsent(consentId: String)
}

@Dao
interface ConsentDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: ConsentEntity)
    @Query("SELECT * FROM consents WHERE id = :id") suspend fun get(id: String): ConsentEntity?
    @Update suspend fun update(entity: ConsentEntity)
    @Query("DELETE FROM consents WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface SampleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: SampleEntity)
    @Query("SELECT * FROM samples WHERE id = :id") suspend fun get(id: String): SampleEntity?
    @Query("SELECT * FROM samples ORDER BY capturedAt DESC") fun observeAll(): Flow<List<SampleEntity>>
    @Query("SELECT * FROM samples ORDER BY capturedAt DESC") suspend fun getAll(): List<SampleEntity>
    @Query("SELECT * FROM samples WHERE id LIKE '%' || :q || '%' ORDER BY capturedAt DESC") suspend fun searchById(q: String): List<SampleEntity>
    @Query("SELECT * FROM samples WHERE fingerPosition = :pos ORDER BY capturedAt DESC") suspend fun filterByFinger(pos: FingerPosition): List<SampleEntity>
    @Query("SELECT COUNT(*) FROM samples") suspend fun count(): Int
    @Query("SELECT COUNT(*) FROM samples WHERE processedRef IS NOT NULL") suspend fun countProcessed(): Int
    @Query("DELETE FROM samples WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM samples WHERE subjectId = :subjectId") suspend fun deleteBySubject(subjectId: String)
    @Query("SELECT * FROM samples WHERE isSynthetic = 1") suspend fun getSynthetic(): List<SampleEntity>
    @Update suspend fun update(entity: SampleEntity)
}

@Dao
interface ComparisonDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: ComparisonEntity)
    @Query("SELECT * FROM comparisons ORDER BY createdAt DESC") fun observeAll(): Flow<List<ComparisonEntity>>
    @Query("SELECT COUNT(*) FROM comparisons") suspend fun count(): Int
    @Query("SELECT * FROM comparisons WHERE id = :id") suspend fun get(id: String): ComparisonEntity?
}

@Dao
interface ReportDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(entity: ReportEntity)
    @Query("SELECT * FROM reports ORDER BY createdAt DESC") fun observeAll(): Flow<List<ReportEntity>>
    @Query("SELECT COUNT(*) FROM reports") suspend fun count(): Int
    @Query("SELECT * FROM reports WHERE id = :id") suspend fun get(id: String): ReportEntity?
    @Update suspend fun update(entity: ReportEntity)
    @Query("DELETE FROM reports WHERE id = :id") suspend fun delete(id: String)
}

@Dao
interface AuditDao {
    @Insert suspend fun insert(entity: AuditEventEntity)
    @Query("SELECT * FROM audit_events ORDER BY timestamp DESC LIMIT :limit") suspend fun recent(limit: Int): List<AuditEventEntity>
}
