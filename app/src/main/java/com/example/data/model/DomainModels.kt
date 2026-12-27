package com.example.data.model

import kotlinx.serialization.Serializable

enum class MediaType(val key: String, val label: String) {
    PHOTO("photo", "Photo"),
    GIF("gif", "GIF"),
    BOOMERANG("boomerang", "Boomerang"),
    VIDEO("video", "Video"),
    VIDEO_GUESTBOOK("video_guestbook", "Guestbook"),
    PRINT("print", "Print");

    companion object {
        fun fromKey(key: String): MediaType = entries.firstOrNull { it.key == key } ?: PHOTO
    }
}

enum class SyncStatus(val key: String, val label: String) {
    LOCAL_ONLY("LOCAL_ONLY", "Local"),
    PENDING("PENDING", "Pending"),
    UPLOADING("UPLOADING", "Uploading"),
    SYNCED("SYNCED", "Synced"),
    FAILED("FAILED", "Failed"),
    RETRYING("RETRYING", "Retrying"),
    OFFLINE("OFFLINE", "Offline");

    companion object {
        fun fromKey(key: String): SyncStatus = entries.firstOrNull { it.key == key } ?: LOCAL_ONLY
    }
}

enum class EventStatus(val key: String, val label: String) {
    DRAFT("draft", "draft"),
    ACTIVE("active", "active"),
    ARCHIVED("archived", "archived"),
    DELETED("deleted", "deleted");

    companion object {
        fun fromKey(key: String): EventStatus = entries.firstOrNull { it.key == key } ?: DRAFT
    }
}

data class AraySettings(
    val storagePath: String = "",
    val firstRunCompleted: Boolean = false,
    val kioskMode: Boolean = false,
    val autoPrint: Boolean = false,
    val autoSync: Boolean = false,
    val syncInterval: String = "immediately",
    val deleteLocalAfterSync: Boolean = false,
    val googleDriveConnected: Boolean = false,
    val googleDriveEmail: String? = null,
    val cameraDeviceId: String? = null,
    val printerName: String? = null,
    val boothCountdownSeconds: Int = 3,
    val boothShotCount: Int = 4,
    val selectedTemplateId: String = "classic-strip-4",
    val boothMode: String = "combined", // photo | video | combined
    val backupFolderUri: String? = null,
    val backupFolderLabel: String? = null,
    val autoBackup: Boolean = false,
    val cameraEffect: String = "original",
    val cameraEffectVideo: String = "original",
    val aspectRatio: String = "9:16",
    val aspectRatioVideo: String = "9:16",
    val videoTemplate: String = "viral-bounce-10",
    val palmTrigger: Boolean = false,
    val palmTriggerSensitivity: Float = 0.6f,
    val photoFitMode: String = "fit", // fit | fill
    val hardwareShutter: Boolean = false,
    val hardwareShutterSensitivity: String = "auto",
    val hardwareShutterNoCountdown: Boolean = false,
    val boothFullscreenPassword: String = "aray",
    val shareQrEnabled: Boolean = false,
    val shareQrLink: String = "",
    val showPrintButton: Boolean = true,
    val showShareButton: Boolean = true,
    val printPaperSize: String = "4x6",
    val printCustomWidth: Int = 100,
    val printCustomHeight: Int = 150,
    val printCopies: Int = 1,
    val printColor: Boolean = true,
    val printOrientation: String = "portrait",
    val printQuality: String = "normal",
    val printFit: String = "contain",
    val cameraSource: String = "builtin", // builtin | uvc_capture_card | ptp_dslr | canon_ptp | nikon_ptp | generic_ptp | sony_wifi
    val cameraFacing: String = "user", // user | environment
    val cameraMirror: Boolean = true,
    val photoQuality: String = "high", // small | medium | high | original
    val sonyWifiHost: String = "192.168.122.1",
    val sonyWifiPort: Int = 8080,
    val activeEventId: String? = null
)

data class StorageInfo(
    val path: String = "",
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val usedPercent: Float = 0f,
    val warning: Boolean = false,
    val critical: Boolean = false
)

data class SyncQueueSummary(
    val total: Int = 0,
    val synced: Int = 0,
    val pending: Int = 0,
    val failed: Int = 0,
    val uploading: Int = 0
)

data class UsbCameraInfo(
    val id: String,
    val label: String,
    val vendorName: String,
    val vendorId: Int,
    val productId: Int,
    val isPtp: Boolean
)

data class LicenseStatus(
    val isValid: Boolean = false,
    val isGracePeriod: Boolean = false,
    val isExpired: Boolean = true,
    val daysRemaining: Int = 0,
    val graceHoursRemaining: Int = 0,
    val licenseType: String? = null,
    val expiresAt: String? = null,
    val machineId: String = "",
    val displayMachineId: String = ""
)

data class GeneratedLicenseResult(
    val machineId: String,
    val displayMachineId: String,
    val activationCode: String,
    val expiresAt: String,
    val daysRemaining: Int = 30
)

@Serializable
data class TemplateSlot(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

data class DetectedSlot(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val cx: Float,
    val cy: Float,
    val angleRad: Float,
    val rw: Float,
    val rh: Float
)

data class QualityPreset(
    val key: String,
    val label: String,
    val maxWidth: Int,
    val jpegQuality: Int,
    val estPerPhoto: String
) {
    companion object {
        val ALL = listOf(
            QualityPreset("small", "Small (640×480, ~80KB/foto)", 640, 70, "~80KB"),
            QualityPreset("medium", "Medium (1280×720, ~250KB/foto)", 1280, 82, "~250KB"),
            QualityPreset("high", "High (1920×1080, ~500KB/foto)", 1920, 92, "~500KB"),
            QualityPreset("original", "Original (native res, ~1MB/foto)", 4096, 95, "~1MB")
        )
        fun fromKey(key: String): QualityPreset = ALL.firstOrNull { it.key == key } ?: ALL[2]
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val k = 1024.0
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val i = (Math.log(bytes.toDouble()) / Math.log(k)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / Math.pow(k, i.toDouble())
    return String.format(java.util.Locale.US, "%.1f %s", value, units[i])
}

private val QUEUE_NUMBER_NEW_REGEX = Regex("""-(\d{3,})(?:_thumb)?\.[^.]+$""")
private val QUEUE_NUMBER_LEGACY_REGEX = Regex("""_Q(\d{3,})_""")

fun formatQueueNumber(number: Int): String = number.coerceAtLeast(1).toString().padStart(3, '0')

fun extractQueueNumber(path: String): String? {
    val fileName = path.substringAfterLast('/').substringAfterLast('\\')
    return QUEUE_NUMBER_NEW_REGEX.find(fileName)?.groupValues?.getOrNull(1)
        ?: QUEUE_NUMBER_LEGACY_REGEX.find(fileName)?.groupValues?.getOrNull(1)
}
