package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AraySettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

private val Context.arayDataStore: DataStore<Preferences> by preferencesDataStore(name = "aray_settings")

class SettingsRepository(private val context: Context) {

    private val updateMutex = Mutex()

    private val defaultStoragePath: String by lazy {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        File(base, "ARAY").absolutePath
    }

    private object Keys {
        val STORAGE_PATH = stringPreferencesKey("storage_path")
        val FIRST_RUN_COMPLETED = booleanPreferencesKey("first_run_completed")
        val KIOSK_MODE = booleanPreferencesKey("kiosk_mode")
        val AUTO_PRINT = booleanPreferencesKey("auto_print")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val SYNC_INTERVAL = stringPreferencesKey("sync_interval")
        val DELETE_LOCAL_AFTER_SYNC = booleanPreferencesKey("delete_local_after_sync")
        val GOOGLE_DRIVE_CONNECTED = booleanPreferencesKey("google_drive_connected")
        val GOOGLE_DRIVE_EMAIL = stringPreferencesKey("google_drive_email")
        val CAMERA_DEVICE_ID = stringPreferencesKey("camera_device_id")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val BOOTH_COUNTDOWN_SECONDS = intPreferencesKey("booth_countdown_seconds")
        val BOOTH_SHOT_COUNT = intPreferencesKey("booth_shot_count")
        val SELECTED_TEMPLATE_ID = stringPreferencesKey("selected_template_id")
        val BOOTH_MODE = stringPreferencesKey("booth_mode")
        val BACKUP_FOLDER_URI = stringPreferencesKey("backup_folder_uri")
        val BACKUP_FOLDER_LABEL = stringPreferencesKey("backup_folder_label")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val CAMERA_EFFECT = stringPreferencesKey("camera_effect")
        val CAMERA_EFFECT_VIDEO = stringPreferencesKey("camera_effect_video")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val ASPECT_RATIO_VIDEO = stringPreferencesKey("aspect_ratio_video")
        val VIDEO_TEMPLATE = stringPreferencesKey("video_template")
        val PALM_TRIGGER = booleanPreferencesKey("palm_trigger")
        val PALM_TRIGGER_SENSITIVITY = floatPreferencesKey("palm_trigger_sensitivity")
        val PHOTO_FIT_MODE = stringPreferencesKey("photo_fit_mode")
        val HARDWARE_SHUTTER = booleanPreferencesKey("hardware_shutter")
        val HARDWARE_SHUTTER_SENSITIVITY = stringPreferencesKey("hardware_shutter_sensitivity")
        val HARDWARE_SHUTTER_NO_COUNTDOWN = booleanPreferencesKey("hardware_shutter_no_countdown")
        val BOOTH_FULLSCREEN_PASSWORD = stringPreferencesKey("booth_fullscreen_password")
        val SHARE_QR_ENABLED = booleanPreferencesKey("share_qr_enabled")
        val SHARE_QR_LINK = stringPreferencesKey("share_qr_link")
        val SHOW_PRINT_BUTTON = booleanPreferencesKey("show_print_button")
        val SHOW_SHARE_BUTTON = booleanPreferencesKey("show_share_button")
        val PRINT_PAPER_SIZE = stringPreferencesKey("print_paper_size")
        val PRINT_CUSTOM_WIDTH = intPreferencesKey("print_custom_width")
        val PRINT_CUSTOM_HEIGHT = intPreferencesKey("print_custom_height")
        val PRINT_COPIES = intPreferencesKey("print_copies")
        val PRINT_COLOR = booleanPreferencesKey("print_color")
        val PRINT_ORIENTATION = stringPreferencesKey("print_orientation")
        val PRINT_QUALITY = stringPreferencesKey("print_quality")
        val PRINT_FIT = stringPreferencesKey("print_fit")
        val CAMERA_SOURCE = stringPreferencesKey("camera_source")
        val CAMERA_FACING = stringPreferencesKey("camera_facing")
        val CAMERA_MIRROR = booleanPreferencesKey("camera_mirror")
        val PHOTO_QUALITY = stringPreferencesKey("photo_quality")
        val SONY_WIFI_HOST = stringPreferencesKey("sony_wifi_host")
        val SONY_WIFI_PORT = intPreferencesKey("sony_wifi_port")
        val ACTIVE_EVENT_ID = stringPreferencesKey("active_event_id")
    }

    val settingsFlow: Flow<AraySettings> = context.arayDataStore.data.map { prefs ->
        AraySettings(
            storagePath = prefs[Keys.STORAGE_PATH] ?: defaultStoragePath,
            firstRunCompleted = prefs[Keys.FIRST_RUN_COMPLETED] ?: false,
            kioskMode = prefs[Keys.KIOSK_MODE] ?: false,
            autoPrint = prefs[Keys.AUTO_PRINT] ?: false,
            autoSync = prefs[Keys.AUTO_SYNC] ?: false,
            syncInterval = prefs[Keys.SYNC_INTERVAL] ?: "immediately",
            deleteLocalAfterSync = prefs[Keys.DELETE_LOCAL_AFTER_SYNC] ?: false,
            googleDriveConnected = prefs[Keys.GOOGLE_DRIVE_CONNECTED] ?: false,
            googleDriveEmail = prefs[Keys.GOOGLE_DRIVE_EMAIL],
            cameraDeviceId = prefs[Keys.CAMERA_DEVICE_ID],
            printerName = prefs[Keys.PRINTER_NAME],
            boothCountdownSeconds = prefs[Keys.BOOTH_COUNTDOWN_SECONDS] ?: 3,
            boothShotCount = prefs[Keys.BOOTH_SHOT_COUNT] ?: 4,
            selectedTemplateId = prefs[Keys.SELECTED_TEMPLATE_ID] ?: "classic-strip-4",
            boothMode = prefs[Keys.BOOTH_MODE] ?: "combined",
            backupFolderUri = prefs[Keys.BACKUP_FOLDER_URI],
            backupFolderLabel = prefs[Keys.BACKUP_FOLDER_LABEL],
            autoBackup = prefs[Keys.AUTO_BACKUP] ?: false,
            cameraEffect = prefs[Keys.CAMERA_EFFECT] ?: "original",
            cameraEffectVideo = prefs[Keys.CAMERA_EFFECT_VIDEO] ?: "original",
            aspectRatio = prefs[Keys.ASPECT_RATIO] ?: "9:16",
            aspectRatioVideo = prefs[Keys.ASPECT_RATIO_VIDEO] ?: "9:16",
            videoTemplate = prefs[Keys.VIDEO_TEMPLATE] ?: "viral-bounce-10",
            palmTrigger = prefs[Keys.PALM_TRIGGER] ?: false,
            palmTriggerSensitivity = prefs[Keys.PALM_TRIGGER_SENSITIVITY] ?: 0.6f,
            photoFitMode = prefs[Keys.PHOTO_FIT_MODE] ?: "fit",
            hardwareShutter = prefs[Keys.HARDWARE_SHUTTER] ?: false,
            hardwareShutterSensitivity = prefs[Keys.HARDWARE_SHUTTER_SENSITIVITY] ?: "auto",
            hardwareShutterNoCountdown = prefs[Keys.HARDWARE_SHUTTER_NO_COUNTDOWN] ?: false,
            boothFullscreenPassword = prefs[Keys.BOOTH_FULLSCREEN_PASSWORD] ?: "aray",
            shareQrEnabled = prefs[Keys.SHARE_QR_ENABLED] ?: false,
            shareQrLink = prefs[Keys.SHARE_QR_LINK] ?: "",
            showPrintButton = prefs[Keys.SHOW_PRINT_BUTTON] ?: true,
            showShareButton = prefs[Keys.SHOW_SHARE_BUTTON] ?: true,
            printPaperSize = prefs[Keys.PRINT_PAPER_SIZE] ?: "4x6",
            printCustomWidth = prefs[Keys.PRINT_CUSTOM_WIDTH] ?: 100,
            printCustomHeight = prefs[Keys.PRINT_CUSTOM_HEIGHT] ?: 150,
            printCopies = prefs[Keys.PRINT_COPIES] ?: 1,
            printColor = prefs[Keys.PRINT_COLOR] ?: true,
            printOrientation = prefs[Keys.PRINT_ORIENTATION] ?: "portrait",
            printQuality = prefs[Keys.PRINT_QUALITY] ?: "normal",
            printFit = prefs[Keys.PRINT_FIT] ?: "contain",
            cameraSource = prefs[Keys.CAMERA_SOURCE] ?: "builtin",
            cameraFacing = prefs[Keys.CAMERA_FACING] ?: "user",
            cameraMirror = prefs[Keys.CAMERA_MIRROR] ?: true,
            photoQuality = prefs[Keys.PHOTO_QUALITY] ?: "high",
            sonyWifiHost = prefs[Keys.SONY_WIFI_HOST] ?: "192.168.122.1",
            sonyWifiPort = prefs[Keys.SONY_WIFI_PORT] ?: 8080,
            activeEventId = prefs[Keys.ACTIVE_EVENT_ID]
        )
    }

    suspend fun current(): AraySettings = settingsFlow.first()

    suspend fun update(transform: (AraySettings) -> AraySettings) {
        updateMutex.withLock {
            val next = transform(current())
            save(next)
        }
    }

    suspend fun save(s: AraySettings) {
        context.arayDataStore.edit { prefs ->
            prefs[Keys.STORAGE_PATH] = s.storagePath.ifBlank { defaultStoragePath }
            prefs[Keys.FIRST_RUN_COMPLETED] = s.firstRunCompleted
            prefs[Keys.KIOSK_MODE] = s.kioskMode
            prefs[Keys.AUTO_PRINT] = s.autoPrint
            prefs[Keys.AUTO_SYNC] = s.autoSync
            prefs[Keys.SYNC_INTERVAL] = s.syncInterval
            prefs[Keys.DELETE_LOCAL_AFTER_SYNC] = s.deleteLocalAfterSync
            prefs[Keys.GOOGLE_DRIVE_CONNECTED] = s.googleDriveConnected
            if (s.googleDriveEmail != null) prefs[Keys.GOOGLE_DRIVE_EMAIL] = s.googleDriveEmail else prefs.remove(Keys.GOOGLE_DRIVE_EMAIL)
            if (s.cameraDeviceId != null) prefs[Keys.CAMERA_DEVICE_ID] = s.cameraDeviceId else prefs.remove(Keys.CAMERA_DEVICE_ID)
            if (s.printerName != null) prefs[Keys.PRINTER_NAME] = s.printerName else prefs.remove(Keys.PRINTER_NAME)
            prefs[Keys.BOOTH_COUNTDOWN_SECONDS] = s.boothCountdownSeconds
            prefs[Keys.BOOTH_SHOT_COUNT] = s.boothShotCount
            prefs[Keys.SELECTED_TEMPLATE_ID] = s.selectedTemplateId
            prefs[Keys.BOOTH_MODE] = s.boothMode
            if (s.backupFolderUri != null) prefs[Keys.BACKUP_FOLDER_URI] = s.backupFolderUri else prefs.remove(Keys.BACKUP_FOLDER_URI)
            if (s.backupFolderLabel != null) prefs[Keys.BACKUP_FOLDER_LABEL] = s.backupFolderLabel else prefs.remove(Keys.BACKUP_FOLDER_LABEL)
            prefs[Keys.AUTO_BACKUP] = s.autoBackup
            prefs[Keys.CAMERA_EFFECT] = s.cameraEffect
            prefs[Keys.CAMERA_EFFECT_VIDEO] = s.cameraEffectVideo
            prefs[Keys.ASPECT_RATIO] = s.aspectRatio
            prefs[Keys.ASPECT_RATIO_VIDEO] = s.aspectRatioVideo
            prefs[Keys.VIDEO_TEMPLATE] = s.videoTemplate
            prefs[Keys.PALM_TRIGGER] = s.palmTrigger
            prefs[Keys.PALM_TRIGGER_SENSITIVITY] = s.palmTriggerSensitivity
            prefs[Keys.PHOTO_FIT_MODE] = s.photoFitMode
            prefs[Keys.HARDWARE_SHUTTER] = s.hardwareShutter
            prefs[Keys.HARDWARE_SHUTTER_SENSITIVITY] = s.hardwareShutterSensitivity
            prefs[Keys.HARDWARE_SHUTTER_NO_COUNTDOWN] = s.hardwareShutterNoCountdown
            prefs[Keys.BOOTH_FULLSCREEN_PASSWORD] = s.boothFullscreenPassword
            prefs[Keys.SHARE_QR_ENABLED] = s.shareQrEnabled
            prefs[Keys.SHARE_QR_LINK] = s.shareQrLink
            prefs[Keys.SHOW_PRINT_BUTTON] = s.showPrintButton
            prefs[Keys.SHOW_SHARE_BUTTON] = s.showShareButton
            prefs[Keys.PRINT_PAPER_SIZE] = s.printPaperSize
            prefs[Keys.PRINT_CUSTOM_WIDTH] = s.printCustomWidth
            prefs[Keys.PRINT_CUSTOM_HEIGHT] = s.printCustomHeight
            prefs[Keys.PRINT_COPIES] = s.printCopies
            prefs[Keys.PRINT_COLOR] = s.printColor
            prefs[Keys.PRINT_ORIENTATION] = s.printOrientation
            prefs[Keys.PRINT_QUALITY] = s.printQuality
            prefs[Keys.PRINT_FIT] = s.printFit
            prefs[Keys.CAMERA_SOURCE] = s.cameraSource
            prefs[Keys.CAMERA_FACING] = s.cameraFacing
            prefs[Keys.CAMERA_MIRROR] = s.cameraMirror
            prefs[Keys.PHOTO_QUALITY] = s.photoQuality
            prefs[Keys.SONY_WIFI_HOST] = s.sonyWifiHost
            prefs[Keys.SONY_WIFI_PORT] = s.sonyWifiPort
            if (s.activeEventId != null) prefs[Keys.ACTIVE_EVENT_ID] = s.activeEventId else prefs.remove(Keys.ACTIVE_EVENT_ID)
        }
    }
}
