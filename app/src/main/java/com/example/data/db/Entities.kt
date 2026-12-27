package com.example.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "events",
    indices = [Index(value = ["code"], unique = true)]
)
data class EventEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val client: String? = null,
    val venue: String? = null,
    @ColumnInfo(name = "event_date") val eventDate: String? = null,
    val operator: String? = null,
    @ColumnInfo(name = "template_id") val templateId: String? = null,
    @ColumnInfo(name = "storage_path") val storagePath: String,
    @ColumnInfo(name = "google_drive_folder_id") val googleDriveFolderId: String? = null,
    @ColumnInfo(name = "local_saf_tree_uri") val localSafTreeUri: String? = null,
    @ColumnInfo(name = "local_saf_label") val localSafLabel: String? = null,
    @ColumnInfo(name = "drive_saf_tree_uri") val driveSafTreeUri: String? = null,
    @ColumnInfo(name = "drive_saf_label") val driveSafLabel: String? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = "LOCAL_ONLY",
    val status: String = "draft",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "updated_at") val updatedAt: String
)

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["event_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("event_id")]
)
data class SessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "event_id") val eventId: String,
    val type: String,
    @ColumnInfo(name = "shot_count") val shotCount: Int = 1,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(
    tableName = "media",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["event_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("event_id"),
        Index("session_id"),
        Index("sync_status"),
        Index("created_at")
    ]
)
data class MediaEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "event_id") val eventId: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    val type: String,
    @ColumnInfo(name = "original_path") val originalPath: String,
    @ColumnInfo(name = "processed_path") val processedPath: String? = null,
    @ColumnInfo(name = "thumbnail_path") val thumbnailPath: String? = null,
    val checksum: String? = null,
    @ColumnInfo(name = "sync_status") val syncStatus: String = "LOCAL_ONLY",
    @ColumnInfo(name = "remote_file_id") val remoteFileId: String? = null,
    @ColumnInfo(name = "last_error") val lastError: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "uploaded_at") val uploadedAt: String? = null
)

@Entity(
    tableName = "custom_templates"
)
data class CustomTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "frame_path") val framePath: String,
    @ColumnInfo(name = "shot_count") val shotCount: Int,
    @ColumnInfo(name = "layout_id") val layoutId: String,
    @ColumnInfo(name = "canvas_width") val canvasWidth: Int,
    @ColumnInfo(name = "canvas_height") val canvasHeight: Int,
    @ColumnInfo(name = "created_at") val createdAt: String
)

@Entity(
    tableName = "print_jobs",
    foreignKeys = [
        ForeignKey(
            entity = MediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["media_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("media_id")]
)
data class PrintJobEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "media_id") val mediaId: String,
    @ColumnInfo(name = "printer_name") val printerName: String,
    @ColumnInfo(name = "paper_size") val paperSize: String,
    val copies: Int = 1,
    val status: String = "queued",
    @ColumnInfo(name = "created_at") val createdAt: String,
    @ColumnInfo(name = "completed_at") val completedAt: String? = null,
    val error: String? = null
)
