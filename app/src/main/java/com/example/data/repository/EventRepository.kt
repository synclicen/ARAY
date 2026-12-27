package com.example.data.repository

import com.example.data.db.EventDao
import com.example.data.db.EventEntity
import com.example.data.storage.LocalStorageManager
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.Year
import java.util.UUID

class EventRepository(
    private val eventDao: EventDao,
    private val storageManager: LocalStorageManager
) {
    val eventsFlow: Flow<List<EventEntity>> = eventDao.observeAll()

    private suspend fun nextUniqueEventCode(): String {
        val year = Year.now().value
        val existingCodes = eventDao.getAllCodes()
        val prefix = "ARAY_EVENT_${year}_"
        val maxNum = existingCodes.mapNotNull { code ->
            code.removePrefix(prefix).takeIf { code.startsWith(prefix) }?.toIntOrNull()
        }.maxOrNull() ?: 0
        var next = maxNum + 1
        val codeSet = existingCodes.toHashSet()
        var candidate = "$prefix${next.toString().padStart(4, '0')}"
        while (candidate in codeSet) {
            next++
            candidate = "$prefix${next.toString().padStart(4, '0')}"
        }
        return candidate
    }

    suspend fun createEvent(
        name: String,
        client: String?,
        venue: String?,
        eventDate: String?,
        operator: String?,
        templateId: String?,
        storageRoot: String,
        localSafTreeUri: String? = null,
        localSafLabel: String? = null,
        driveSafTreeUri: String? = null,
        driveSafLabel: String? = null
    ): EventEntity {
        val existing = eventDao.getAll().firstOrNull {
            it.name.equals(name.trim(), ignoreCase = false) &&
                it.eventDate == eventDate?.takeIf { d -> d.isNotBlank() }
        }
        if (existing != null) return existing

        val code = nextUniqueEventCode()
        val cleanName = name.trim()
        val folder = storageManager.ensureEventFolders(storageRoot, code, eventName = cleanName)
        val now = Instant.now().toString()
        val cleanLocalUri = localSafTreeUri?.takeIf { it.isNotBlank() }
        val cleanLocalLabel = if (cleanLocalUri != null) localSafLabel?.takeIf { it.isNotBlank() } else null
        val cleanDriveUri = driveSafTreeUri?.takeIf { it.isNotBlank() }
        val cleanDriveLabel = if (cleanDriveUri != null) driveSafLabel?.takeIf { it.isNotBlank() } else null
        val entity = EventEntity(
            id = UUID.randomUUID().toString(),
            code = code,
            name = cleanName,
            client = client?.takeIf { it.isNotBlank() },
            venue = venue?.takeIf { it.isNotBlank() },
            eventDate = eventDate?.takeIf { it.isNotBlank() },
            operator = operator?.takeIf { it.isNotBlank() },
            templateId = templateId,
            storagePath = folder.absolutePath,
            localSafTreeUri = cleanLocalUri,
            localSafLabel = cleanLocalLabel,
            driveSafTreeUri = cleanDriveUri,
            driveSafLabel = cleanDriveLabel,
            status = "active",
            createdAt = now,
            updatedAt = now
        )
        storageManager.writeEventMetadata(
            eventDir = folder,
            code = entity.code,
            name = entity.name,
            client = entity.client,
            venue = entity.venue,
            eventDate = entity.eventDate,
            operator = entity.operator,
            status = entity.status,
            createdAt = entity.createdAt,
            localFolderLabel = entity.localSafLabel,
            driveFolderLabel = entity.driveSafLabel
        )
        if (cleanLocalUri != null) {
            storageManager.ensureSafEventFolder(cleanLocalUri, folder.name)
        }
        if (cleanDriveUri != null) {
            storageManager.ensureSafEventFolder(cleanDriveUri, folder.name)
        }
        eventDao.insert(entity)
        return entity
    }

    suspend fun updateEvent(
        id: String,
        name: String,
        client: String?,
        venue: String?,
        eventDate: String?,
        operator: String?,
        localSafTreeUri: String?,
        localSafLabel: String?,
        driveSafTreeUri: String?,
        driveSafLabel: String?
    ): EventEntity? {
        val src = eventDao.getById(id) ?: return null
        val cleanLocalUri = localSafTreeUri?.takeIf { it.isNotBlank() }
        val cleanLocalLabel = if (cleanLocalUri != null) localSafLabel?.takeIf { it.isNotBlank() } else null
        val cleanDriveUri = driveSafTreeUri?.takeIf { it.isNotBlank() }
        val cleanDriveLabel = if (cleanDriveUri != null) driveSafLabel?.takeIf { it.isNotBlank() } else null
        val updated = src.copy(
            name = name.trim().ifBlank { src.name },
            client = client?.takeIf { it.isNotBlank() },
            venue = venue?.takeIf { it.isNotBlank() },
            eventDate = eventDate?.takeIf { it.isNotBlank() },
            operator = operator?.takeIf { it.isNotBlank() },
            localSafTreeUri = cleanLocalUri,
            localSafLabel = cleanLocalLabel,
            driveSafTreeUri = cleanDriveUri,
            driveSafLabel = cleanDriveLabel,
            updatedAt = Instant.now().toString()
        )
        eventDao.update(updated)
        val folderName = updated.storagePath
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .takeIf { it.isNotBlank() }
            ?: storageManager.buildEventFolderName(updated.name, updated.code)
        if (updated.storagePath.isNotBlank()) {
            storageManager.writeEventMetadata(
                eventDir = java.io.File(updated.storagePath),
                code = updated.code,
                name = updated.name,
                client = updated.client,
                venue = updated.venue,
                eventDate = updated.eventDate,
                operator = updated.operator,
                status = updated.status,
                createdAt = updated.createdAt,
                localFolderLabel = updated.localSafLabel,
                driveFolderLabel = updated.driveSafLabel
            )
        }
        if (cleanLocalUri != null) {
            storageManager.ensureSafEventFolder(cleanLocalUri, folderName)
        }
        if (cleanDriveUri != null) {
            storageManager.ensureSafEventFolder(cleanDriveUri, folderName)
        }
        return updated
    }

    suspend fun duplicateEvent(id: String, storageRoot: String, safBackupTreeUri: String? = null): EventEntity? {
        val src = eventDao.getById(id) ?: return null
        val code = nextUniqueEventCode()
        val copyName = "${src.name} (Copy)"
        val folder = storageManager.ensureEventFolders(storageRoot, code, eventName = copyName)
        val now = Instant.now().toString()
        val effectiveDriveUri = src.driveSafTreeUri?.takeIf { it.isNotBlank() }
            ?: safBackupTreeUri?.takeIf { it.isNotBlank() }
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            code = code,
            name = copyName,
            storagePath = folder.absolutePath,
            driveSafTreeUri = effectiveDriveUri,
            status = "draft",
            createdAt = now,
            updatedAt = now
        )
        storageManager.writeEventMetadata(
            eventDir = folder,
            code = copy.code,
            name = copy.name,
            client = copy.client,
            venue = copy.venue,
            eventDate = copy.eventDate,
            operator = copy.operator,
            status = copy.status,
            createdAt = copy.createdAt,
            localFolderLabel = copy.localSafLabel,
            driveFolderLabel = copy.driveSafLabel
        )
        if (!copy.localSafTreeUri.isNullOrBlank()) {
            storageManager.ensureSafEventFolder(copy.localSafTreeUri, folder.name)
        }
        if (!effectiveDriveUri.isNullOrBlank()) {
            storageManager.ensureSafEventFolder(effectiveDriveUri, folder.name)
        }
        eventDao.insert(copy)
        return copy
    }

    suspend fun archiveEvent(id: String) {
        val src = eventDao.getById(id) ?: return
        eventDao.update(src.copy(status = "archived", updatedAt = Instant.now().toString()))
    }

    suspend fun restoreEvent(id: String) {
        val src = eventDao.getById(id) ?: return
        eventDao.update(src.copy(status = "active", updatedAt = Instant.now().toString()))
    }

    suspend fun deleteEvent(id: String) {
        eventDao.deleteById(id)
    }

    suspend fun ensureDefaultEventIfEmpty(storageRoot: String): EventEntity? {
        val all = eventDao.getAll()
        return all.firstOrNull()
    }
}
