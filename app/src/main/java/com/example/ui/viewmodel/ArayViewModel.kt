package com.example.ui.viewmodel

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.camera.PtpCameraBrand
import com.example.camera.SonyConnectionState
import com.example.data.db.CustomTemplateEntity
import com.example.data.db.EventEntity
import com.example.data.db.MediaEntity
import com.example.data.model.AraySettings
import com.example.data.model.GeneratedLicenseResult
import com.example.data.model.LicenseStatus
import com.example.data.model.StorageInfo
import com.example.data.model.SyncQueueSummary
import com.example.data.model.UsbCameraInfo
import com.example.data.model.extractQueueNumber
import com.example.data.model.formatQueueNumber
import com.example.domain.ArayTemplates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.util.UUID

data class BoothCaptureResult(
    val media: MediaEntity,
    val bitmap: Bitmap? = null,
    val queueNumber: String,
    val fileName: String,
    val isVideo: Boolean = false
)

class ArayViewModel(private val container: AppContainer) : ViewModel() {

    val settingsRepo = container.settingsRepository
    val eventRepo = container.eventRepository
    val mediaRepo = container.mediaRepository
    val storageManager = container.storageManager
    val licenseManager = container.licenseManager
    val sonyPtpController = container.sonyPtpController
    val universalDslrPtpController = container.universalDslrPtpController
    val sonyWifiClient = container.sonyWifiClient

    private val activeUsbTransport = MutableStateFlow("sony") // "sony" | "universal"

    val sonyConnectedCamera: StateFlow<UsbCameraInfo?> = combine(
        activeUsbTransport,
        sonyPtpController.connectedCamera,
        universalDslrPtpController.connectedCamera
    ) { transport, sonyCam, uniCam ->
        if (transport == "universal") uniCam else sonyCam
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sonyPhysicalShutterEvents: SharedFlow<Unit> = merge(
        sonyPtpController.physicalShutterEvents,
        universalDslrPtpController.physicalShutterEvents
    ).shareIn(viewModelScope, SharingStarted.WhileSubscribed(5000))

    private val _licenseStatus = MutableStateFlow(LicenseStatus())
    val licenseStatus: StateFlow<LicenseStatus> = _licenseStatus.asStateFlow()

    private val _licenseChecked = MutableStateFlow(false)
    val licenseChecked: StateFlow<Boolean> = _licenseChecked.asStateFlow()

    private val _storageInfo = MutableStateFlow(StorageInfo())
    val storageInfo: StateFlow<StorageInfo> = _storageInfo.asStateFlow()

    private val _activeEventId = MutableStateFlow<String?>(null)
    val activeEventId: StateFlow<String?> = _activeEventId.asStateFlow()

    private val _usbCameras = MutableStateFlow<List<UsbCameraInfo>>(emptyList())
    val usbCameras: StateFlow<List<UsbCameraInfo>> = _usbCameras.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _syncBusy = MutableStateFlow(false)
    val syncBusy: StateFlow<Boolean> = _syncBusy.asStateFlow()

    private val _syncPaused = MutableStateFlow(false)
    val syncPaused: StateFlow<Boolean> = _syncPaused.asStateFlow()

    private val _recoveryNotice = MutableStateFlow<String?>(null)
    val recoveryNotice: StateFlow<String?> = _recoveryNotice.asStateFlow()

    val settings: StateFlow<AraySettings?> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sonyConnectionState: StateFlow<SonyConnectionState> = combine(
        settings,
        activeUsbTransport,
        sonyPtpController.connectionState,
        universalDslrPtpController.connectionState,
        sonyWifiClient.connectionState
    ) { s, transport, sonyState, uniState, wifiState ->
        when (s?.cameraSource) {
            "sony_wifi" -> wifiState
            "canon_ptp", "nikon_ptp", "generic_ptp" -> uniState
            "ptp_dslr" -> if (transport == "universal") uniState else sonyState
            else -> sonyState
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SonyConnectionState.Disconnected)

    val sonyLiveViewFrame: StateFlow<Bitmap?> = combine(
        settings,
        activeUsbTransport,
        sonyPtpController.liveViewFrame,
        universalDslrPtpController.liveViewFrame,
        sonyWifiClient.liveViewFrame
    ) { s, transport, sonyFrame, uniFrame, wifiFrame ->
        when (s?.cameraSource) {
            "sony_wifi" -> wifiFrame
            "canon_ptp", "nikon_ptp", "generic_ptp" -> uniFrame
            "ptp_dslr" -> if (transport == "universal") uniFrame else sonyFrame
            else -> sonyFrame
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sonyDiagnosticLogs: StateFlow<List<String>> = combine(
        settings,
        activeUsbTransport,
        sonyPtpController.diagnosticLogs,
        universalDslrPtpController.diagnosticLogs,
        sonyWifiClient.diagnosticLogs
    ) { s, transport, sonyLogs, uniLogs, wifiLogs ->
        when (s?.cameraSource) {
            "sony_wifi" -> wifiLogs
            "canon_ptp", "nikon_ptp", "generic_ptp" -> uniLogs
            "ptp_dslr" -> if (transport == "universal") uniLogs else sonyLogs
            else -> sonyLogs
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val events: StateFlow<List<EventEntity>> = eventRepo.eventsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val media: StateFlow<List<MediaEntity>> = mediaRepo.allMediaFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customTemplates: StateFlow<List<CustomTemplateEntity>> = mediaRepo.customTemplatesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val printedCount: StateFlow<Int> = mediaRepo.printedCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val syncStats: StateFlow<SyncQueueSummary> = media.map { list ->
        SyncQueueSummary(
            total = list.size,
            synced = list.count { it.syncStatus == "SYNCED" },
            pending = list.count { it.syncStatus == "PENDING" || it.syncStatus == "LOCAL_ONLY" || it.syncStatus == "OFFLINE" },
            failed = list.count { it.syncStatus == "FAILED" },
            uploading = list.count { it.syncStatus == "UPLOADING" || it.syncStatus == "RETRYING" }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncQueueSummary())

    val activeEvent: StateFlow<EventEntity?> = combine(events, activeEventId) { list, activeId ->
        list.firstOrNull { it.id == activeId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            refreshLicenseStatus()
            val s = settingsRepo.current()
            if (!s.activeEventId.isNullOrBlank()) {
                _activeEventId.value = s.activeEventId
            }
            _storageInfo.value = withContext(Dispatchers.IO) {
                storageManager.getStorageInfo(s.storagePath)
            }
            _licenseChecked.value = true
            runStartupRecovery(s)
        }
        viewModelScope.launch {
            refreshUsbCameras()
        }
    }

    private fun runStartupRecovery(s: AraySettings) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val stuckRecovered = mediaRepo.recoverStuckUploads()
                val tempCleaned = storageManager.cleanupTempFiles(s.storagePath)
                val allEvents = eventRepo.eventsFlow.first()
                val orphanRecovered = mediaRepo.reconcileOrphanedMedia(allEvents, s)
                if (stuckRecovered > 0 || orphanRecovered > 0 || tempCleaned > 0) {
                    val parts = buildList {
                        if (orphanRecovered > 0) add("$orphanRecovered file terselamatkan")
                        if (stuckRecovered > 0) add("$stuckRecovered antrean sync dilanjutkan")
                        if (tempCleaned > 0) add("$tempCleaned file sementara dibersihkan")
                    }
                    _recoveryNotice.value = "Pemulihan otomatis: ${parts.joinToString(" · ")}. Semua data aman."
                }
                val hasAnyDrive = (s.googleDriveConnected && !s.backupFolderUri.isNullOrBlank()) ||
                    allEvents.any { !it.driveSafTreeUri.isNullOrBlank() }
                if (hasAnyDrive && !_syncPaused.value) {
                    mediaRepo.syncPending(s)
                }
                if (tempCleaned > 0 || orphanRecovered > 0) {
                    _storageInfo.value = storageManager.getStorageInfo(s.storagePath)
                }
            }
        }
    }

    fun dismissRecoveryNotice() {
        _recoveryNotice.value = null
    }

    fun refreshLicenseStatus() {
        _licenseStatus.value = licenseManager.checkStatus()
    }

    fun activateLicense(code: String): Result<LicenseStatus> {
        val result = licenseManager.activate(code)
        result.onSuccess { _licenseStatus.value = it }
        return result
    }

    fun generateLicenseCode(machineId: String, adminKey: String): Result<GeneratedLicenseResult> {
        return licenseManager.generateCode(machineId, adminKey)
    }

    fun updateSettings(transform: (AraySettings) -> AraySettings) {
        viewModelScope.launch {
            settingsRepo.update(transform)
            refreshStorageInfo()
        }
    }

    fun refreshStorageInfo() {
        viewModelScope.launch {
            val s = settingsRepo.current()
            _storageInfo.value = withContext(Dispatchers.IO) {
                storageManager.getStorageInfo(s.storagePath)
            }
        }
    }

    fun setActiveEvent(id: String?) {
        _activeEventId.value = id
        viewModelScope.launch {
            settingsRepo.update { it.copy(activeEventId = id) }
        }
    }

    suspend fun createEvent(
        name: String,
        client: String?,
        venue: String?,
        eventDate: String?,
        operator: String?,
        localSafTreeUri: String? = null,
        localSafLabel: String? = null,
        driveSafTreeUri: String? = null,
        driveSafLabel: String? = null
    ): EventEntity {
        val s = settingsRepo.current()
        val created = eventRepo.createEvent(
            name = name,
            client = client,
            venue = venue,
            eventDate = eventDate,
            operator = operator,
            templateId = s.selectedTemplateId,
            storageRoot = s.storagePath,
            localSafTreeUri = localSafTreeUri,
            localSafLabel = localSafLabel,
            driveSafTreeUri = driveSafTreeUri,
            driveSafLabel = driveSafLabel
        )
        _activeEventId.value = created.id
        settingsRepo.update { it.copy(activeEventId = created.id) }
        return created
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
    ) {
        eventRepo.updateEvent(
            id = id,
            name = name,
            client = client,
            venue = venue,
            eventDate = eventDate,
            operator = operator,
            localSafTreeUri = localSafTreeUri,
            localSafLabel = localSafLabel,
            driveSafTreeUri = driveSafTreeUri,
            driveSafLabel = driveSafLabel
        )
    }

    fun duplicateEvent(id: String) {
        viewModelScope.launch {
            val s = settingsRepo.current()
            eventRepo.duplicateEvent(
                id = id,
                storageRoot = s.storagePath,
                safBackupTreeUri = if (s.googleDriveConnected) s.backupFolderUri else null
            )
        }
    }

    fun archiveEvent(id: String) {
        viewModelScope.launch { eventRepo.archiveEvent(id) }
    }

    fun restoreEvent(id: String) {
        viewModelScope.launch { eventRepo.restoreEvent(id) }
    }

    fun resolveEventDir(event: EventEntity, storagePath: String): File {
        return storageManager.ensureEventFolders(
            storagePath = storagePath,
            eventCode = event.code,
            eventName = event.name,
            existingEventPath = event.storagePath
        )
    }

    fun deleteEvent(id: String) {
        viewModelScope.launch {
            eventRepo.deleteEvent(id)
            if (_activeEventId.value == id) {
                _activeEventId.value = null
                settingsRepo.update { it.copy(activeEventId = null) }
            }
        }
    }

    fun deleteMedia(id: String) {
        viewModelScope.launch {
            mediaRepo.deleteMedia(id)
            refreshStorageInfo()
        }
    }

    fun bulkDeleteMedia(ids: Collection<String>) {
        viewModelScope.launch {
            ids.forEach { mediaRepo.deleteMedia(it) }
            refreshStorageInfo()
        }
    }

    fun cleanupRawShots(rawIds: Collection<String>) {
        bulkDeleteMedia(rawIds)
    }

    fun refreshUsbCameras() {
        _usbCameras.value = storageManager.scanUsbCameras()
    }

    private fun preferredBrandForSource(source: String?): PtpCameraBrand? = when (source) {
        "canon_ptp" -> PtpCameraBrand.CANON
        "nikon_ptp" -> PtpCameraBrand.NIKON
        "generic_ptp" -> PtpCameraBrand.GENERIC
        else -> null
    }

    private fun isUniversalPtpActive(source: String?): Boolean = when (source) {
        "canon_ptp", "nikon_ptp", "generic_ptp" -> true
        "ptp_dslr" -> activeUsbTransport.value == "universal"
        else -> false
    }

    fun connectSonyCamera(preferredDeviceId: String? = null) {
        viewModelScope.launch { sonyWifiClient.disconnect() }
        refreshUsbCameras()
        val source = settings.value?.cameraSource
        val id = preferredDeviceId ?: settings.value?.cameraDeviceId
        val explicitBrand = preferredBrandForSource(source)

        if (explicitBrand != null) {
            activeUsbTransport.value = "universal"
            viewModelScope.launch { sonyPtpController.disconnect() }
            universalDslrPtpController.connect(id, explicitBrand)
            return
        }

        // Auto-detect by USB vendor ID when cameraSource == "ptp_dslr"
        val cams = _usbCameras.value
        val selectedCam = id?.let { devId -> cams.firstOrNull { it.id == devId && it.isPtp } }
            ?: cams.firstOrNull { it.isPtp && it.vendorId == 0x054C }
            ?: cams.firstOrNull { it.isPtp }

        if (selectedCam != null && selectedCam.vendorId != 0x054C) {
            activeUsbTransport.value = "universal"
            viewModelScope.launch { sonyPtpController.disconnect() }
            universalDslrPtpController.connect(selectedCam.id, PtpCameraBrand.fromVendorId(selectedCam.vendorId))
        } else {
            activeUsbTransport.value = "sony"
            viewModelScope.launch { universalDslrPtpController.disconnect() }
            sonyPtpController.connectPreferredOrFirst(id)
        }
    }

    fun connectSonyWifi(host: String? = null, port: Int? = null) {
        viewModelScope.launch {
            sonyPtpController.disconnect()
            universalDslrPtpController.disconnect()
            val s = settingsRepo.current()
            val targetHost = host?.trim()?.ifEmpty { "192.168.122.1" } ?: s.sonyWifiHost
            val targetPort = port?.coerceIn(1, 65535) ?: s.sonyWifiPort
            if (targetHost != s.sonyWifiHost || targetPort != s.sonyWifiPort) {
                settingsRepo.update { it.copy(sonyWifiHost = targetHost, sonyWifiPort = targetPort) }
            }
            sonyWifiClient.connect(targetHost, targetPort)
        }
    }

    fun disconnectSonyCamera() {
        viewModelScope.launch {
            sonyPtpController.disconnect()
            universalDslrPtpController.disconnect()
            sonyWifiClient.disconnect()
        }
    }

    fun restartSonyLiveView() {
        viewModelScope.launch {
            val s = settingsRepo.current()
            when {
                s.cameraSource == "sony_wifi" -> sonyWifiClient.connect(s.sonyWifiHost, s.sonyWifiPort)
                isUniversalPtpActive(s.cameraSource) -> universalDslrPtpController.restartLiveView()
                else -> sonyPtpController.restartLiveView()
            }
        }
    }

    suspend fun captureSonyPhoto(): Bitmap? {
        val source = settingsRepo.current().cameraSource
        return when {
            source == "sony_wifi" -> sonyWifiClient.capturePhoto()
            isUniversalPtpActive(source) -> universalDslrPtpController.capturePhoto()
            else -> sonyPtpController.capturePhoto()
        }
    }

    suspend fun downloadSonyPhysicalPhoto(): Bitmap? {
        val source = settingsRepo.current().cameraSource
        return if (isUniversalPtpActive(source)) {
            universalDslrPtpController.downloadPendingPhysicalPhoto()
        } else {
            sonyPtpController.downloadPendingPhysicalPhoto()
        }
    }

    fun onUsbDeviceAttached() {
        refreshUsbCameras()
        val source = settings.value?.cameraSource
        if (source in setOf("ptp_dslr", "canon_ptp", "nikon_ptp", "generic_ptp") &&
            !sonyPtpController.isConnected() &&
            !universalDslrPtpController.isConnected()
        ) {
            connectSonyCamera(settings.value?.cameraDeviceId)
        }
    }

    fun connectBackupFolder(uri: Uri, displayLabel: String) {
        updateSettings {
            it.copy(
                googleDriveConnected = true,
                backupFolderUri = uri.toString(),
                backupFolderLabel = displayLabel,
                autoBackup = true,
                autoSync = true
            )
        }
    }

    fun disconnectBackupFolder() {
        updateSettings {
            it.copy(
                googleDriveConnected = false,
                backupFolderUri = null,
                backupFolderLabel = null,
                autoBackup = false,
                autoSync = false
            )
        }
    }

    fun pauseSync() {
        _syncPaused.value = true
        _syncMessage.value = "Sync paused"
    }

    fun resumeSync() {
        _syncPaused.value = false
        _syncMessage.value = "Sync resumed"
    }

    private fun hasDriveTargetForEvent(event: EventEntity, s: AraySettings): Boolean {
        return !event.driveSafTreeUri.isNullOrBlank() ||
            (s.googleDriveConnected && !s.backupFolderUri.isNullOrBlank())
    }

    private fun shouldAutoSyncForEvent(event: EventEntity, s: AraySettings): Boolean {
        return !event.driveSafTreeUri.isNullOrBlank() ||
            (s.googleDriveConnected && s.autoBackup && !s.backupFolderUri.isNullOrBlank())
    }

    fun runSyncNow() {
        if (_syncBusy.value || _syncPaused.value) return
        viewModelScope.launch {
            _syncBusy.value = true
            try {
                val s = settingsRepo.current()
                val hasAnyDrive = (s.googleDriveConnected && !s.backupFolderUri.isNullOrBlank()) ||
                    events.value.any { !it.driveSafTreeUri.isNullOrBlank() }
                val (backed, failed) = mediaRepo.syncPending(s)
                _syncMessage.value = when {
                    !hasAnyDrive -> "Connect a Drive folder in Settings or per Event first."
                    backed > 0 -> "Sync complete: $backed file(s) backed up"
                    failed > 0 -> "Sync finished with $failed failed file(s)"
                    else -> "All files are already backed up"
                }
            } catch (e: Exception) {
                _syncMessage.value = "Sync error: ${e.message}"
            } finally {
                _syncBusy.value = false
            }
        }
    }

    fun retryFailedSync() {
        viewModelScope.launch {
            val count = mediaRepo.retryFailed()
            _syncMessage.value = "$count file(s) queued for retry"
            runSyncNow()
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    suspend fun ensureEventForBooth(): EventEntity {
        val existing = activeEvent.value ?: eventRepo.eventsFlow.first().firstOrNull()
        if (existing != null) {
            _activeEventId.value = existing.id
            return existing
        }
        val s = settingsRepo.current()
        return createEvent(
            name = "ARAY Booth Session",
            client = null,
            venue = null,
            eventDate = null,
            operator = null,
            driveSafTreeUri = if (s.googleDriveConnected) s.backupFolderUri else null,
            driveSafLabel = if (s.googleDriveConnected) s.backupFolderLabel else null
        )
    }

    private suspend fun nextQueueNumber(eventId: String, eventDir: File): String {
        val dbCount = mediaRepo.countSessionsByEvent(eventId)
        val maxInDb = mediaRepo.getOriginalPathsByEvent(eventId)
            .mapNotNull { extractQueueNumber(it)?.toIntOrNull() }
            .maxOrNull() ?: 0
        val folders = listOf(
            File(eventDir, "Photos/Prints"),
            File(eventDir, "Videos/Original")
        )
        val maxOnDisk = folders.flatMap { dir ->
            dir.listFiles()?.mapNotNull { file ->
                if (!file.isFile || file.name.endsWith(".tmp")) null
                else extractQueueNumber(file.name)?.toIntOrNull()
            }.orEmpty()
        }.maxOrNull() ?: 0
        return formatQueueNumber(maxOf(dbCount, maxInDb, maxOnDisk) + 1)
    }

    suspend fun saveBoothComposite(
        shots: List<Bitmap>,
        templateId: String,
        aspectRatio: String,
        fitMode: String,
        jpegQuality: Int,
        existingResult: BoothCaptureResult? = null
    ): BoothCaptureResult = withContext(Dispatchers.IO) {
        val event = ensureEventForBooth()
        val s = settingsRepo.current()
        if (!storageManager.hasSufficientFreeSpace(s.storagePath)) {
            throw IllegalStateException("Penyimpanan hampir penuh (<50 MB). Kosongkan ruang sebelum memotret agar data aman.")
        }
        val eventDir = resolveEventDir(event, s.storagePath)
        val isRetakeUpdate = existingResult != null && !existingResult.isVideo
        val queueStr = if (isRetakeUpdate) existingResult!!.queueNumber else nextQueueNumber(event.id, eventDir)
        val sessionId = if (isRetakeUpdate) {
            existingResult!!.media.sessionId
        } else {
            mediaRepo.createSession(event.id, "photo", shots.size).id
        }
        // Composite template only (no individual raw shots saved)
        val custom = customTemplates.value.firstOrNull { it.id == templateId }
        val compositeBmp = if (custom != null) {
            ArayTemplates.compositeCustom(custom, shots, fitMode)
                ?: ArayTemplates.compositeBuiltIn(ArayTemplates.findById(custom.layoutId) ?: ArayTemplates.BUILT_IN.first(), shots, aspectRatio, fitMode)
        } else {
            val builtIn = ArayTemplates.findById(templateId) ?: ArayTemplates.BUILT_IN.first()
            ArayTemplates.compositeBuiltIn(builtIn, shots, aspectRatio, fitMode)
        }

        val eventPrefix = storageManager.buildEventFolderName(event.name, event.code)
        val baseName = "${eventPrefix}-${queueStr}"
        val compFileName = "$baseName.jpg"
        val compFile = File(eventDir, "Photos/Prints/$compFileName")
        val compThumb = File(eventDir, "Photos/Thumbnails/${baseName}_thumb.jpg")
        val (compPath, compChecksum) = storageManager.saveBitmapWithThumbnail(compositeBmp, compFile, compThumb, jpegQuality)
        val compPathFile = File(compPath)
        storageManager.saveImageToPublicGallery(
            sourceFile = compPathFile,
            eventFolderName = eventDir.name,
            subFolder = null,
            displayName = compFileName,
            replaceExisting = isRetakeUpdate
        )
        if (!event.localSafTreeUri.isNullOrBlank()) {
            val localCopy = storageManager.backupFileToSafFolder(
                localFile = compPathFile,
                treeUriString = event.localSafTreeUri,
                subFolderName = eventDir.name,
                replaceExisting = isRetakeUpdate
            )
            localCopy.onFailure { err ->
                _syncMessage.value = "Gagal simpan ke folder lokal event: ${err.message}"
            }
        }

        val shouldSyncDrive = shouldAutoSyncForEvent(event, s)
        val hasDriveTarget = hasDriveTargetForEvent(event, s)
        val compMedia = mediaRepo.recordMedia(
            eventId = event.id,
            sessionId = sessionId,
            type = "photo",
            originalPath = compPath,
            thumbnailPath = compThumb.absolutePath,
            checksum = compChecksum,
            initialSyncStatus = if (shouldSyncDrive || hasDriveTarget) "PENDING" else "LOCAL_ONLY",
            existingId = if (isRetakeUpdate) existingResult?.media?.id else null
        )

        if (shouldSyncDrive && !_syncPaused.value) {
            viewModelScope.launch { mediaRepo.syncPending(s) }
        }
        refreshStorageInfo()
        BoothCaptureResult(
            media = compMedia,
            bitmap = compositeBmp,
            queueNumber = queueStr,
            fileName = compFileName,
            isVideo = false
        )
    }

    suspend fun saveRecordedVideo(videoFile: File): BoothCaptureResult = withContext(Dispatchers.IO) {
        val event = ensureEventForBooth()
        val s = settingsRepo.current()
        if (!storageManager.hasSufficientFreeSpace(s.storagePath)) {
            throw IllegalStateException("Penyimpanan hampir penuh (<50 MB). Kosongkan ruang agar video aman.")
        }
        val eventDir = resolveEventDir(event, s.storagePath)
        val queueStr = nextQueueNumber(event.id, eventDir)
        val session = mediaRepo.createSession(event.id, "video", 1)
        val eventPrefix = storageManager.buildEventFolderName(event.name, event.code)
        val finalName = "${eventPrefix}-${queueStr}.mp4"
        val targetFile = File(eventDir, "Videos/Original/$finalName")
        val finalFile = if (videoFile.absolutePath != targetFile.absolutePath && videoFile.renameTo(targetFile)) {
            targetFile
        } else {
            videoFile
        }
        val checksum = storageManager.computeSha256(finalFile)
        storageManager.saveVideoToPublicGallery(
            sourceFile = finalFile,
            eventFolderName = eventDir.name,
            displayName = finalFile.name
        )
        if (!event.localSafTreeUri.isNullOrBlank()) {
            val localCopy = storageManager.backupFileToSafFolder(
                localFile = finalFile,
                treeUriString = event.localSafTreeUri,
                subFolderName = eventDir.name,
                replaceExisting = false
            )
            localCopy.onFailure { err ->
                _syncMessage.value = "Gagal simpan video ke folder lokal event: ${err.message}"
            }
        }
        val shouldSyncDrive = shouldAutoSyncForEvent(event, s)
        val hasDriveTarget = hasDriveTargetForEvent(event, s)
        val entity = mediaRepo.recordMedia(
            eventId = event.id,
            sessionId = session.id,
            type = "video",
            originalPath = finalFile.absolutePath,
            thumbnailPath = null,
            checksum = checksum,
            initialSyncStatus = if (shouldSyncDrive || hasDriveTarget) "PENDING" else "LOCAL_ONLY"
        )
        if (shouldSyncDrive && !_syncPaused.value) {
            viewModelScope.launch { mediaRepo.syncPending(s) }
        }
        refreshStorageInfo()
        BoothCaptureResult(
            media = entity,
            bitmap = null,
            queueNumber = queueStr,
            fileName = finalFile.name,
            isVideo = true
        )
    }

    fun saveCustomTemplate(name: String, layoutId: String, sourceUri: Uri, onDone: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val id = "custom-${System.currentTimeMillis()}"
            val saved = withContext(Dispatchers.IO) {
                storageManager.saveCustomTemplatePng(sourceUri, id)
            }
            if (saved == null) {
                onDone(false, "Could not read image. Try a smaller PNG.")
                return@launch
            }
            val (path, w, h) = saved
            val shotCount = ArayTemplates.findById(layoutId)?.shotCount ?: 4
            mediaRepo.saveCustomTemplate(
                CustomTemplateEntity(
                    id = id,
                    name = name.trim(),
                    framePath = path,
                    shotCount = shotCount,
                    layoutId = layoutId,
                    canvasWidth = w,
                    canvasHeight = h,
                    createdAt = Instant.now().toString()
                )
            )
            onDone(true, null)
        }
    }

    fun deleteCustomTemplate(id: String) {
        viewModelScope.launch {
            mediaRepo.deleteCustomTemplate(id)
            val s = settingsRepo.current()
            if (s.selectedTemplateId == id) {
                settingsRepo.update { it.copy(selectedTemplateId = "classic-strip-4", boothShotCount = 4) }
            }
        }
    }

    fun printMedia(activity: Activity, mediaItem: MediaEntity) {
        val s = settings.value ?: AraySettings()
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = storageManager.loadBitmap(mediaItem.originalPath) ?: return@launch
            withContext(Dispatchers.Main) {
                storageManager.printBitmap(activity, bmp, "ARAY_${mediaItem.id.take(8)}", s)
            }
            mediaRepo.recordPrintJob(
                mediaId = mediaItem.id,
                printerName = s.printerName ?: "Android Print Service",
                paperSize = s.printPaperSize,
                copies = s.printCopies,
                status = "printed"
            )
        }
    }

    fun printBitmap(activity: Activity, bitmap: Bitmap, jobName: String) {
        val s = settings.value ?: AraySettings()
        storageManager.printBitmap(activity, bitmap, jobName, s)
    }

    fun shareMediaFile(path: String, linkHint: String = "") {
        val text = if (linkHint.isNotBlank()) "ARAY Memory · $linkHint" else "Captured with ARAY Photo Booth"
        storageManager.shareFile(File(path), text)
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ArayViewModel(container) as T
        }
    }
}
