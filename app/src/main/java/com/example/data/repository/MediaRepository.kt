package com.example.data.repository

import com.example.data.db.CustomTemplateDao
import com.example.data.db.CustomTemplateEntity
import com.example.data.db.EventDao
import com.example.data.db.MediaDao
import com.example.data.db.MediaEntity
import com.example.data.db.PrintJobDao
import com.example.data.db.PrintJobEntity
import com.example.data.db.SessionDao
import com.example.data.db.SessionEntity
import com.example.data.db.EventEntity
import com.example.data.model.AraySettings
import com.example.data.storage.LocalStorageManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.Instant
import java.util.UUID

class MediaRepository(
    private val mediaDao: MediaDao,
    private val eventDao: EventDao,
    private val sessionDao: SessionDao,
    private val customTemplateDao: CustomTemplateDao,
    private val printJobDao: PrintJobDao,
    private val storageManager: LocalStorageManager
) {
    val allMediaFlow: Flow<List<MediaEntity>> = mediaDao.observeAll()
    val customTemplatesFlow: Flow<List<CustomTemplateEntity>> = customTemplateDao.observeAll()
    val printedCountFlow: Flow<Int> = printJobDao.observePrintedCount()
    private val syncMutex = Mutex()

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

    suspend fun recoverStuckUploads(): Int = syncMutex.withLock {
        mediaDao.recoverStuckUploads()
    }

    suspend fun reconcileOrphanedMedia(events: List<EventEntity>, settings: AraySettings): Int = syncMutex.withLock {
        if (events.isEmpty()) return@withLock 0
        val knownPaths = mediaDao.getAllOriginalPaths().toHashSet()
        var recovered = 0
        for (event in events) {
            val eventDir = File(event.storagePath)
            if (!eventDir.exists()) continue
            val hasDrive = !event.driveSafTreeUri.isNullOrBlank() ||
                (settings.googleDriveConnected && !settings.backupFolderUri.isNullOrBlank())
            val initialSync = if (hasDrive) "PENDING" else "LOCAL_ONLY"

            val photoDir = File(eventDir, "Photos/Prints")
            val thumbDir = File(eventDir, "Photos/Thumbnails")
            photoDir.listFiles()?.forEach { file ->
                if (!file.isFile || file.length() == 0L) return@forEach
                val ext = file.extension.lowercase()
                if (ext != "jpg" && ext != "jpeg" && ext != "png") return@forEach
                if (file.absolutePath in knownPaths) return@forEach
                val session = createSession(event.id, "photo", 1)
                val thumbFile = File(thumbDir, "${file.nameWithoutExtension}_thumb.jpg")
                val checksum = runCatching { storageManager.computeSha256(file) }.getOrNull()
                recordMedia(
                    eventId = event.id,
                    sessionId = session.id,
                    type = "photo",
                    originalPath = file.absolutePath,
                    thumbnailPath = thumbFile.takeIf { it.exists() && it.length() > 0L }?.absolutePath,
                    checksum = checksum,
                    initialSyncStatus = initialSync
                )
                knownPaths.add(file.absolutePath)
                recovered++
            }

            val videoDir = File(eventDir, "Videos/Original")
            videoDir.listFiles()?.forEach { file ->
                if (!file.isFile || file.length() == 0L) return@forEach
                val ext = file.extension.lowercase()
                if (ext != "mp4" && ext != "webm") return@forEach
                if (file.absolutePath in knownPaths) return@forEach
                val session = createSession(event.id, "video", 1)
                val checksum = runCatching { storageManager.computeSha256(file) }.getOrNull()
                recordMedia(
                    eventId = event.id,
                    sessionId = session.id,
                    type = "video",
                    originalPath = file.absolutePath,
                    thumbnailPath = null,
                    checksum = checksum,
                    initialSyncStatus = initialSync
                )
                knownPaths.add(file.absolutePath)
                recovered++
            }
        }
        recovered
    }

    suspend fun getOriginalPathsByEvent(eventId: String): List<String> = mediaDao.getOriginalPathsByEvent(eventId)

    suspend fun syncPending(settings: AraySettings): Pair<Int, Int> = syncMutex.withLock {
        val fallbackTreeUri = if (settings.googleDriveConnected) {
            settings.backupFolderUri?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val pending = mediaDao.getPendingForSync()
        if (pending.isEmpty()) return@withLock 0 to 0

        val eventCache = HashMap<String, EventEntity?>()
        var backed = 0
        var failed = 0
        for (item in pending) {
            val event = eventCache.getOrPut(item.eventId) { eventDao.getById(item.eventId) }
            val targetTreeUri = event?.driveSafTreeUri?.takeIf { it.isNotBlank() } ?: fallbackTreeUri
            if (targetTreeUri.isNullOrBlank()) {
                continue
            }
            val file = File(item.originalPath)
            if (!file.exists() || file.length() == 0L) {
                mediaDao.updateSyncState(item.id, "FAILED", null, "Local file missing or empty", null)
                failed++
                continue
            }
            mediaDao.updateSyncState(item.id, "UPLOADING", null, null, null)
            val eventFolder = event?.storagePath
                ?.substringAfterLast('/')
                ?.substringAfterLast('\\')
                ?.takeIf { it.isNotBlank() }
                ?: storageManager.extractEventFolderNameFromPath(item.originalPath)
            val result = storageManager.backupFileToSafFolder(
                localFile = file,
                treeUriString = targetTreeUri,
                subFolderName = eventFolder,
                replaceExisting = false
            )
            if (result.isSuccess) {
                val remoteUri = result.getOrNull()
                mediaDao.updateSyncState(item.id, "SYNCED", remoteUri, null, Instant.now().toString())
                backed++
            } else {
                mediaDao.updateSyncState(item.id, "FAILED", null, result.exceptionOrNull()?.message, null)
                failed++
            }
        }
        backed to failed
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
