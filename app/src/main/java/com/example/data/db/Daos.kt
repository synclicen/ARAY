package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {
    @Query("SELECT * FROM events WHERE status != 'deleted' ORDER BY created_at DESC")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE status != 'deleted' ORDER BY created_at DESC")
    suspend fun getAll(): List<EventEntity>

    @Query("SELECT * FROM events WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EventEntity?

    @Query("SELECT code FROM events")
    suspend fun getAllCodes(): List<String>

    @Query("SELECT COUNT(*) FROM events")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(event: EventEntity)

    @Update
    suspend fun update(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: SessionEntity)

    @Query("SELECT * FROM sessions WHERE event_id = :eventId ORDER BY created_at DESC")
    fun observeByEvent(eventId: String): Flow<List<SessionEntity>>

    @Query("SELECT COUNT(*) FROM sessions WHERE event_id = :eventId")
    suspend fun countByEvent(eventId: String): Int
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media ORDER BY created_at DESC")
    fun observeAll(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE (:eventId IS NULL OR event_id = :eventId) AND (:type IS NULL OR type = :type) ORDER BY created_at DESC")
    fun observeFiltered(eventId: String?, type: String?): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MediaEntity?

    @Query("SELECT original_path FROM media")
    suspend fun getAllOriginalPaths(): List<String>

    @Query("SELECT original_path FROM media WHERE event_id = :eventId")
    suspend fun getOriginalPathsByEvent(eventId: String): List<String>

    @Query("SELECT * FROM media WHERE sync_status IN ('LOCAL_ONLY', 'PENDING', 'FAILED', 'RETRYING', 'OFFLINE') ORDER BY created_at ASC")
    suspend fun getPendingForSync(): List<MediaEntity>

    @Query("SELECT * FROM media WHERE sync_status = 'FAILED'")
    suspend fun getFailed(): List<MediaEntity>

    @Query("UPDATE media SET sync_status = 'PENDING', last_error = 'Dipulihkan otomatis setelah aplikasi dimulai ulang' WHERE sync_status IN ('UPLOADING', 'RETRYING')")
    suspend fun recoverStuckUploads(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(media: MediaEntity)

    @Query("UPDATE media SET sync_status = :status, remote_file_id = :remoteFileId, last_error = :error, uploaded_at = :uploadedAt WHERE id = :id")
    suspend fun updateSyncState(
        id: String,
        status: String,
        remoteFileId: String?,
        error: String?,
        uploadedAt: String?
    )

    @Query("DELETE FROM media WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomTemplateDao {
    @Query("SELECT * FROM custom_templates ORDER BY created_at DESC")
    fun observeAll(): Flow<List<CustomTemplateEntity>>

    @Query("SELECT * FROM custom_templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CustomTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: CustomTemplateEntity)

    @Query("DELETE FROM custom_templates WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface PrintJobDao {
    @Query("SELECT * FROM print_jobs ORDER BY created_at DESC")
    fun observeAll(): Flow<List<PrintJobEntity>>

    @Query("SELECT COUNT(*) FROM print_jobs WHERE status = 'printed'")
    fun observePrintedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: PrintJobEntity)

    @Query("UPDATE print_jobs SET status = :status, completed_at = :completedAt, error = :error WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, completedAt: String?, error: String?)
}
