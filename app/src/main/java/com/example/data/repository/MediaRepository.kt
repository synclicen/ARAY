package com.example.data.repository

import com.example.data.db.CustomTemplateDao
import com.example.data.db.CustomTemplateEntity
import com.example.data.db.MediaDao
import com.example.data.db.MediaEntity
import com.example.data.db.PrintJobDao
import com.example.data.db.PrintJobEntity
import com.example.data.db.SessionDao
import com.example.data.db.SessionEntity
import com.example.data.model.AraySettings
import com.example.data.storage.LocalStorageManager
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.time.Instant
import java.util.UUID

class MediaRepository(
    private val mediaDao: MediaDao,
    private val sessionDao: SessionDao,
    private val customTemplateDao: CustomTemplateDao,
    private val printJobDao: PrintJobDao,
    private val storageManager: LocalStorageManager
) {
    val allMediaFlow: Flow<List<MediaEntity>> = mediaDao.observeAll()
    val customTemplatesFlow: Flow<List<CustomTemplateEntity>> = customTemplateDao.observeAll()
    val printedCountFlow: Flow<Int> = printJobDao.observePrintedCount()

    suspend fun createSession(eventId: String, type: String, shotCount: Int): SessionEntity {
        val session = SessionEntity(
            id = UUID.randomUUID().toString(),
            eventId = eventId,
            type = type,
            shotCount = shotCount,
            createdAt = Instant.now().toString()
        )
        sessionDao.insert(session)
        return session
    }

    suspend fun countSessionsByEvent(eventId: String): Int = sessionDao.countByEvent(eventId)

    suspend fun recordMedia(
        eventId: String,
        sessionId: String,
        type: String,
        originalPath: String,
        thumbnailPath: String?,
        checksum: String?,
        initialSyncStatus: String = "LOCAL_ONLY",
        existingId: String? = null
    ): MediaEntity {
        val entity = MediaEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            eventId = eventId,
            sessionId = sessionId,
            type = type,
            originalPath = originalPath,
            processedPath = null,
            thumbnailPath = thumbnailPath,
            checksum = checksum,
            syncStatus = initialSyncStatus,
            createdAt = Instant.now().toString()
        )
        mediaDao.insert(entity)
        return entity
    }

    suspend fun deleteMedia(id: String) {
        val item = mediaDao.getById(id)
        if (item != null) {
            runCatching { File(item.originalPath).delete() }
            item.thumbnailPath?.let { runCatching { File(it).delete() } }
        }
        mediaDao.deleteById(id)
    }

    suspend fun syncPending(settings: AraySettings): Pair<Int, Int> {
        val treeUri = settings.backupFolderUri
        if (!settings.googleDriveConnected || treeUri.isNullOrBlank()) {
            return 0 to 0
        }
        var backed = 0
        var failed = 0
        val pending = mediaDao.getPendingForSync()
        for (item in pending) {
            val file = File(item.originalPath)
            if (!file.exists()) {
                mediaDao.updateSyncState(item.id, "FAILED", null, "Local file missing", null)
                failed++
                continue
            }
            mediaDao.updateSyncState(item.id, "UPLOADING", null, null, null)
            val result = storageManager.backupFileToSafFolder(file, treeUri, "ARAY_Backup")
            if (result.isSuccess) {
                val remoteUri = result.getOrNull()
                mediaDao.updateSyncState(item.id, "SYNCED", remoteUri, null, Instant.now().toString())
                backed++
            } else {
                mediaDao.updateSyncState(item.id, "FAILED", null, result.exceptionOrNull()?.message, null)
                failed++
            }
        }
        return backed to failed
    }

    suspend fun retryFailed(): Int {
        val failed = mediaDao.getFailed()
        failed.forEach {
            mediaDao.updateSyncState(it.id, "PENDING", null, null, null)
        }
        return failed.size
    }

    suspend fun recordPrintJob(mediaId: String, printerName: String, paperSize: String, copies: Int, status: String) {
        printJobDao.insert(
            PrintJobEntity(
                id = UUID.randomUUID().toString(),
                mediaId = mediaId,
                printerName = printerName,
                paperSize = paperSize,
                copies = copies,
                status = status,
                createdAt = Instant.now().toString(),
                completedAt = if (status == "printed") Instant.now().toString() else null
            )
        )
    }

    suspend fun saveCustomTemplate(entity: CustomTemplateEntity) {
        customTemplateDao.insert(entity)
    }

    suspend fun deleteCustomTemplate(id: String) {
        customTemplateDao.getById(id)?.let { runCatching { File(it.framePath).delete() } }
        customTemplateDao.deleteById(id)
    }
}
