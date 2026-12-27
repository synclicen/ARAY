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

    suspend fun createEvent(
        name: String,
        client: String?,
        venue: String?,
        eventDate: String?,
        operator: String?,
        templateId: String?,
        storageRoot: String
    ): EventEntity {
        val existing = eventDao.getAll().firstOrNull {
            it.name.equals(name.trim(), ignoreCase = false) &&
                it.eventDate == eventDate?.takeIf { d -> d.isNotBlank() }
        }
        if (existing != null) return existing

        val count = eventDao.countAll() + 1
        val code = "ARAY_EVENT_${Year.now().value}_${count.toString().padStart(4, '0')}"
        val folder = storageManager.ensureEventFolders(storageRoot, code)
        val now = Instant.now().toString()
        val entity = EventEntity(
            id = UUID.randomUUID().toString(),
            code = code,
            name = name.trim(),
            client = client?.takeIf { it.isNotBlank() },
            venue = venue?.takeIf { it.isNotBlank() },
            eventDate = eventDate?.takeIf { it.isNotBlank() },
            operator = operator?.takeIf { it.isNotBlank() },
            templateId = templateId,
            storagePath = folder.absolutePath,
            status = "active",
            createdAt = now,
            updatedAt = now
        )
        eventDao.insert(entity)
        return entity
    }

    suspend fun duplicateEvent(id: String, storageRoot: String): EventEntity? {
        val src = eventDao.getById(id) ?: return null
        val count = eventDao.countAll() + 1
        val code = "ARAY_EVENT_${Year.now().value}_${count.toString().padStart(4, '0')}"
        val folder = storageManager.ensureEventFolders(storageRoot, code)
        val now = Instant.now().toString()
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            code = code,
            name = "${src.name} (Copy)",
            storagePath = folder.absolutePath,
            status = "draft",
            createdAt = now,
            updatedAt = now
        )
        eventDao.insert(copy)
        return copy
    }

    suspend fun archiveEvent(id: String) {
        val src = eventDao.getById(id) ?: return
        eventDao.update(src.copy(status = "archived", updatedAt = Instant.now().toString()))
    }

    suspend fun deleteEvent(id: String) {
        eventDao.deleteById(id)
    }

    suspend fun ensureDefaultEventIfEmpty(storageRoot: String): EventEntity? {
        val all = eventDao.getAll()
        return all.firstOrNull()
    }
}
