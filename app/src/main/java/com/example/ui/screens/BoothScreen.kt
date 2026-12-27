package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorMatrixColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.camera.PalmPhase
import com.example.camera.PalmTriggerDetector
import com.example.camera.SonyConnectionState
import com.example.data.db.MediaEntity
import com.example.data.model.AraySettings
import com.example.data.model.QualityPreset
import com.example.domain.ArayFilters
import com.example.domain.ArayTemplates
import com.example.domain.ArayVideoTemplates
import com.example.domain.QrCodeGenerator
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.theme.Gold300
import com.example.ui.theme.Gold400
import com.example.ui.theme.PurpleHaze200
import com.example.ui.theme.PurpleHaze300
import com.example.ui.theme.PurpleHaze500
import com.example.ui.theme.Silver100
import com.example.ui.theme.Silver200
import com.example.ui.theme.Silver300
import com.example.ui.theme.Silver400
import com.example.ui.theme.Silver500
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceRaised
import com.example.ui.viewmodel.ArayViewModel
import com.example.ui.viewmodel.BoothCaptureResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors

@Composable
fun BoothScreen(
    viewModel: ArayViewModel,
    settings: AraySettings,
    onOpenTemplates: () -> Unit,
    onRequestExitKiosk: () -> Unit
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val customTemplates by viewModel.customTemplates.collectAsStateWithLifecycle()
    val activeEvent by viewModel.activeEvent.collectAsStateWithLifecycle()
    val storageInfo by viewModel.storageInfo.collectAsStateWithLifecycle()
    val sonyState by viewModel.sonyConnectionState.collectAsStateWithLifecycle()
    val sonyLiveFrame by viewModel.sonyLiveViewFrame.collectAsStateWithLifecycle()

    DisposableEffect(hostView) {
        val previous = hostView.keepScreenOn
        hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = previous }
    }

    val initialMode = when (settings.boothMode) {
        "video" -> "video"
        else -> "photo"
    }
    var mode by remember(settings.boothMode) { mutableStateOf(initialMode) }
    val isSonyWifi = settings.cameraSource == "sony_wifi"
    val isUsbPtpSource = settings.cameraSource in setOf("ptp_dslr", "canon_ptp", "nikon_ptp", "generic_ptp")
    val isSonyMode = (isUsbPtpSource || isSonyWifi) && mode == "photo"
    val ptpBrandLabel = when (settings.cameraSource) {
        "canon_ptp" -> "Canon EOS"
        "nikon_ptp" -> "Nikon"
        "generic_ptp" -> "DSLR PTP"
        "sony_wifi" -> "Sony WiFi"
        else -> "Sony PTP"
    }
    var isFrontCamera by remember(settings.cameraFacing) { mutableStateOf(settings.cameraFacing == "user") }
    var mirrorPreview by remember(settings.cameraMirror) { mutableStateOf(settings.cameraMirror) }
    val selectedFilterId = if (mode == "video") settings.cameraEffectVideo else settings.cameraEffect
    val selectedRatio = if (mode == "video") settings.aspectRatioVideo else settings.aspectRatio
    val previewRatioFloat = when (selectedRatio) {
        "1:1" -> 1f
        "4:3" -> 4f / 3f
        "16:9" -> 16f / 9f
        else -> 9f / 16f
    }
    val cameraAspectKey = if (selectedRatio == "4:3" || selectedRatio == "1:1") "4:3" else "16:9"
    var countdownSeconds by remember(settings.boothCountdownSeconds) {
        mutableIntStateOf(settings.boothCountdownSeconds)
    }

    val activeTemplateName = remember(settings.selectedTemplateId, customTemplates) {
        customTemplates.firstOrNull { it.id == settings.selectedTemplateId }?.name
            ?: ArayTemplates.findById(settings.selectedTemplateId)?.name
            ?: "Classic Strip"
    }
    val requiredShots = remember(settings.selectedTemplateId, settings.boothShotCount, customTemplates) {
        customTemplates.firstOrNull { it.id == settings.selectedTemplateId }?.shotCount
            ?: ArayTemplates.findById(settings.selectedTemplateId)?.shotCount
            ?: settings.boothShotCount.coerceIn(1, 6)
    }
    val activeVideoTemplate = remember(settings.videoTemplate) {
        ArayVideoTemplates.findById(settings.videoTemplate)
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasCameraPermission = result[Manifest.permission.CAMERA] ?: hasCameraPermission
        hasAudioPermission = result[Manifest.permission.RECORD_AUDIO] ?: hasAudioPermission
    }

    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturingSequence by remember { mutableStateOf(false) }
    var countdownDisplay by remember { mutableIntStateOf(0) }
    var flashAlphaTarget by remember { mutableStateOf(0f) }
    val flashAlpha by animateFloatAsState(flashAlphaTarget, tween(180), label = "flash")
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val capturedShots = remember { mutableStateListOf<Bitmap>() }
    var compositeResult by remember { mutableStateOf<BoothCaptureResult?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }
    var savedVideoMedia by remember { mutableStateOf<MediaEntity?>(null) }
    var retakingShotIndex by remember { mutableStateOf<Int?>(null) }

    var isRecording by remember { mutableStateOf(false) }
    var recordingSecondsLeft by remember { mutableIntStateOf(0) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val palmExecutor = remember { Executors.newSingleThreadExecutor() }
    val palmTriggerHandler = remember { mutableStateOf<() -> Unit>({}) }
    val palmDetector = remember {
        PalmTriggerDetector(context) {
            ContextCompat.getMainExecutor(context).execute {
                palmTriggerHandler.value()
            }
        }
    }
    val palmState by palmDetector.state.collectAsStateWithLifecycle()
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    val canDetectPalm = settings.palmTrigger &&
        !isCapturingSequence &&
        !isSaving &&
        !isRecording &&
        compositeResult == null

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            palmDetector.release()
            palmExecutor.shutdown()
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(canDetectPalm, settings.palmTriggerSensitivity) {
        palmDetector.updateConfig(canDetectPalm, settings.palmTriggerSensitivity)
    }

    // Feed Sony A7 USB PTP / Wi-Fi Live View frames into MediaPipe HandLandmarker
    LaunchedEffect(isSonyMode, canDetectPalm, sonyLiveFrame) {
        val frame = sonyLiveFrame ?: return@LaunchedEffect
        if (!isSonyMode || !canDetectPalm) return@LaunchedEffect
        withContext(Dispatchers.Default) {
            palmDetector.analyzeBitmap(frame)
        }
    }

    // Auto-connect Sony A7 (USB PTP or Wi-Fi Remote API) when Sony mode is active
    LaunchedEffect(isSonyMode, settings.cameraSource, settings.cameraDeviceId, settings.sonyWifiHost, settings.sonyWifiPort) {
        if (!isSonyMode) return@LaunchedEffect
        if (settings.cameraSource == "sony_wifi") {
            viewModel.connectSonyWifi(settings.sonyWifiHost, settings.sonyWifiPort)
        } else {
            viewModel.connectSonyCamera(settings.cameraDeviceId)
        }
    }

    // Bind CameraX (for built-in camera or video recording), with matching aspect ratio & optional Palm Trigger
    LaunchedEffect(hasCameraPermission, isFrontCamera, mode, isSonyMode, settings.palmTrigger, cameraAspectKey) {
        if (isSonyMode || !hasCameraPermission) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                cameraProvider.unbindAll()

                val aspectStrategy = if (cameraAspectKey == "4:3") {
                    AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                } else {
                    AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                }
                val aspectRatioInt = if (cameraAspectKey == "4:3") {
                    AspectRatio.RATIO_4_3
                } else {
                    AspectRatio.RATIO_16_9
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(aspectStrategy)
                    .build()

                val preview = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                val selector = if (isFrontCamera && cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }

                val palmAnalysis: ImageAnalysis? = if (settings.palmTrigger) {
                    ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analysis ->
                            analysis.setAnalyzer(palmExecutor) { imageProxy ->
                                try {
                                    val rotation = imageProxy.imageInfo.rotationDegrees
                                    val bmp = imageProxy.toBitmap()
                                    palmDetector.analyzeBitmap(bmp, rotation)
                                    if (!bmp.isRecycled) bmp.recycle()
                                } catch (_: Exception) {
                                } finally {
                                    imageProxy.close()
                                }
                            }
                        }
                } else {
                    null
                }

                if (mode == "video") {
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HD))
                        .setAspectRatio(aspectRatioInt)
                        .build()
                    val vc = VideoCapture.withOutput(recorder)
                    videoCapture = vc
                    imageCapture = null
                    val bound = (palmAnalysis != null && runCatching {
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, vc, palmAnalysis)
                    }.isSuccess) || runCatching {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                    }.isSuccess
                    if (!bound) {
                        // Safe fallback without custom aspect ratio if device camera driver rejects it
                        val fallbackPreview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val fallbackRecorder = Recorder.Builder()
                            .setQualitySelector(QualitySelector.from(Quality.HD))
                            .build()
                        val fallbackVc = VideoCapture.withOutput(fallbackRecorder)
                        videoCapture = fallbackVc
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, fallbackPreview, fallbackVc)
                    }
                } else {
                    val ic = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setResolutionSelector(resolutionSelector)
                        .build()
                    imageCapture = ic
                    videoCapture = null
                    val bound = (palmAnalysis != null && runCatching {
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, ic, palmAnalysis)
                    }.isSuccess) || runCatching {
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, ic)
                    }.isSuccess
                    if (!bound) {
                        val fallbackPreview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val fallbackIc = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()
                        imageCapture = fallbackIc
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, fallbackPreview, fallbackIc)
                    }
                }
                previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
                previewView.post {
                    previewView.requestLayout()
                    previewView.invalidate()
                }
                cameraError = null
            }.onFailure { err ->
                cameraError = "Your camera took a little break. ${err.message ?: ""}".trim()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    val latestPreviewRatioFloat by rememberUpdatedState(previewRatioFloat)

    fun takeSinglePhoto(onCaptured: (Bitmap?) -> Unit) {
        val ic = imageCapture
        if (ic == null) {
            cameraError = "Camera is not ready yet."
            onCaptured(null)
            return
        }
        ic.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val raw = image.toBitmap()
                    val rotation = image.imageInfo.rotationDegrees
                    image.close()
                    val matrix = Matrix().apply {
                        if (rotation != 0) postRotate(rotation.toFloat())
                        if (isFrontCamera && mirrorPreview) postScale(-1f, 1f)
                    }
                    val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                    if (oriented !== raw) raw.recycle()
                    val cropped = cropToAspectRatio(oriented, latestPreviewRatioFloat)
                    if (cropped !== oriented) oriented.recycle()
                    val preset = QualityPreset.fromKey(settings.photoQuality)
                    val scaled = if (cropped.width > preset.maxWidth) {
                        val h = (cropped.height.toFloat() * preset.maxWidth / cropped.width).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(cropped, preset.maxWidth, h, true).also {
                            if (it !== cropped) cropped.recycle()
                        }
                    } else cropped
                    val filtered = ArayFilters.applyToBitmap(scaled, selectedFilterId)
                    if (filtered !== scaled) scaled.recycle()
                    ContextCompat.getMainExecutor(context).execute { onCaptured(filtered) }
                }

                override fun onError(exception: ImageCaptureException) {
                    ContextCompat.getMainExecutor(context).execute {
                        cameraError = "Your camera took a little break. ${exception.message ?: ""}".trim()
                        onCaptured(null)
                    }
                }
            }
        )
    }

    suspend fun finalizeCapturedShots(existingResult: BoothCaptureResult? = null) {
        if (capturedShots.isEmpty()) return
        val preset = QualityPreset.fromKey(settings.photoQuality)
        isSaving = true
        val saveOutcome = runCatching {
            viewModel.saveBoothComposite(
                shots = capturedShots.toList(),
                templateId = settings.selectedTemplateId,
                aspectRatio = selectedRatio,
                fitMode = settings.photoFitMode,
                jpegQuality = preset.jpegQuality,
                existingResult = existingResult
            )
        }
        isSaving = false
        val result = saveOutcome.getOrElse { err ->
            statusBanner = null
            cameraError = "Gagal menyimpan hasil foto: ${err.message ?: "periksa penyimpanan perangkat"}."
            return
        }
        compositeResult = result
        statusBanner = null
        if (existingResult == null && settings.autoPrint && activity != null && result.bitmap != null) {
            viewModel.printBitmap(activity, result.bitmap, "ARAY_Q${result.queueNumber}")
        }
    }

    fun retakeSingleShot(shotIndex: Int) {
        val currentResult = compositeResult ?: return
        if (isCapturingSequence || isSaving || shotIndex !in capturedShots.indices) return
        scope.launch {
            retakingShotIndex = shotIndex
            compositeResult = null
            isCapturingSequence = true
            cameraError = null
            statusBanner = "Mengulang foto #${shotIndex + 1} (Antrean ${currentResult.queueNumber})..."
            if (countdownSeconds > 0) {
                for (t in countdownSeconds downTo 1) {
                    countdownDisplay = t
                    delay(900)
                }
            }
            countdownDisplay = 0
            flashAlphaTarget = 0.92f
            val bmp = if (isSonyMode) {
                val shot = viewModel.captureSonyPhoto()
                delay(120)
                flashAlphaTarget = 0f
                shot?.let { raw ->
                    val oriented = if (mirrorPreview) {
                        val m = Matrix().apply { postScale(-1f, 1f) }
                        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                    } else raw
                    val cropped = cropToAspectRatio(oriented, latestPreviewRatioFloat)
                    if (cropped !== oriented) oriented.recycle()
                    ArayFilters.applyToBitmap(cropped, selectedFilterId).also {
                        if (it !== cropped) cropped.recycle()
                    }
                }
            } else {
                val deferred = kotlinx.coroutines.CompletableDeferred<Bitmap?>()
                takeSinglePhoto { deferred.complete(it) }
                delay(180)
                flashAlphaTarget = 0f
                deferred.await()
            }
            if (bmp != null) {
                capturedShots[shotIndex] = bmp
            } else {
                cameraError = "Gagal mengambil ulang foto #${shotIndex + 1}."
            }
            finalizeCapturedShots(existingResult = currentResult)
            isCapturingSequence = false
            countdownDisplay = 0
            retakingShotIndex = null
        }
    }

    val latestSelectedFilterId by rememberUpdatedState(selectedFilterId)
    val latestMirrorPreview by rememberUpdatedState(mirrorPreview)
    val latestRequiredShots by rememberUpdatedState(requiredShots)
    val latestCompositeResult by rememberUpdatedState(compositeResult)
    val latestIsCapturing by rememberUpdatedState(isCapturingSequence)
    val latestIsSaving by rememberUpdatedState(isSaving)
    val latestMode by rememberUpdatedState(mode)
    val latestCountdownSeconds by rememberUpdatedState(countdownSeconds)
    val latestSkipCountdown by rememberUpdatedState(
        (settings.hardwareShutter && settings.hardwareShutterNoCountdown) || countdownSeconds == 0
    )
    val latestFinalize by rememberUpdatedState<suspend () -> Unit> { finalizeCapturedShots() }

    fun startPhotoSequence() {
        if (isCapturingSequence || isSaving) return
        if (storageInfo.freeBytes in 1 until (50L * 1024 * 1024)) {
            cameraError = "Penyimpanan hampir penuh (<50 MB). Kosongkan ruang sebelum memotret agar data aman."
            return
        }
        scope.launch {
            isCapturingSequence = true
            capturedShots.clear()
            compositeResult = null
            statusBanner = null
            cameraError = null
            for (shotIdx in 0 until requiredShots) {
                if (countdownSeconds > 0) {
                    for (t in countdownSeconds downTo 1) {
                        countdownDisplay = t
                        delay(900)
                    }
                }
                countdownDisplay = 0
                flashAlphaTarget = 0.92f
                val bmp = if (isSonyMode) {
                    val shot = viewModel.captureSonyPhoto()
                    delay(120)
                    flashAlphaTarget = 0f
                    shot?.let { raw ->
                        val oriented = if (mirrorPreview) {
                            val m = Matrix().apply { postScale(-1f, 1f) }
                            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                        } else raw
                        val cropped = cropToAspectRatio(oriented, latestPreviewRatioFloat)
                        if (cropped !== oriented) oriented.recycle()
                        ArayFilters.applyToBitmap(cropped, selectedFilterId).also {
                            if (it !== cropped) cropped.recycle()
                        }
                    }
                } else {
                    val deferred = kotlinx.coroutines.CompletableDeferred<Bitmap?>()
                    takeSinglePhoto { deferred.complete(it) }
                    delay(180)
                    flashAlphaTarget = 0f
                    deferred.await()
                }
                if (bmp != null) {
                    capturedShots.add(bmp)
                } else {
                    if (isSonyMode) {
                        cameraError = if (isSonyWifi) {
                            "Failed to capture from Sony A7 Wi-Fi. Check hotspot connection & Remote Control."
                        } else {
                            "Failed to capture from Sony A7. Check USB cable & PC Remote mode."
                        }
                    }
                    break
                }
                if (shotIdx < requiredShots - 1) delay(550)
            }
            if (capturedShots.isNotEmpty()) {
                finalizeCapturedShots()
            }
            isCapturingSequence = false
            countdownDisplay = 0
        }
    }

    fun toggleVideoRecording() {
        val vc = videoCapture ?: return
        if (isRecording) {
            activeRecording?.stop()
            return
        }
        if (storageInfo.freeBytes in 1 until (50L * 1024 * 1024)) {
            cameraError = "Penyimpanan hampir penuh (<50 MB). Kosongkan ruang sebelum merekam video agar data aman."
            return
        }
        scope.launch {
            val event = viewModel.ensureEventForBooth()
            val dir = viewModel.resolveEventDir(event, settings.storagePath)
            val videoFile = File(dir, "Videos/Original/${event.code}_${System.currentTimeMillis()}.mp4")
            val outputOptions = FileOutputOptions.Builder(videoFile).build()
            var pending = vc.output.prepareRecording(context, outputOptions)
            if (hasAudioPermission) {
                pending = pending.withAudioEnabled()
            }
            isRecording = true
            recordingSecondsLeft = activeVideoTemplate.duration
            savedVideoMedia = null
            activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { recordEvent ->
                when (recordEvent) {
                    is VideoRecordEvent.Finalize -> {
                        isRecording = false
                        activeRecording = null
                        if (!recordEvent.hasError()) {
                            scope.launch {
                                val saved = viewModel.saveRecordedVideo(videoFile)
                                savedVideoMedia = saved.media
                                compositeResult = saved
                                statusBanner = null
                            }
                        } else {
                            cameraError = "Recording stopped unexpectedly."
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    val latestStartPhotoSequence by rememberUpdatedState { startPhotoSequence() }
    val latestToggleVideoRecording by rememberUpdatedState { toggleVideoRecording() }
    val latestIsRecording by rememberUpdatedState(isRecording)

    // Keep palm trigger callback pointing to the latest shutter actions & guard state
    SideEffect {
        palmTriggerHandler.value = {
            if (!latestIsCapturing && !latestIsSaving && !latestIsRecording && latestCompositeResult == null) {
                if (latestMode == "video") {
                    latestToggleVideoRecording()
                } else {
                    latestStartPhotoSequence()
                }
            }
        }
    }

    // Listen to physical shutter button events over USB PTP (Sony 0xC201, Canon 0xC186/0xC181, Nikon 0xC101, Standard 0x4002)
    // Behaves identically to the Booth Photo (with countdown) or Video shutter button.
    LaunchedEffect(settings.cameraSource) {
        if (!isUsbPtpSource) return@LaunchedEffect
        var lastTriggerMs = 0L
        viewModel.sonyPhysicalShutterEvents.collect {
            val now = System.currentTimeMillis()
            if (now - lastTriggerMs < 450L) return@collect
            lastTriggerMs = now

            if (latestMode == "video") {
                latestToggleVideoRecording()
                return@collect
            }

            if (latestIsCapturing || latestIsSaving || latestCompositeResult != null) return@collect

            if (latestSkipCountdown || latestCountdownSeconds <= 0) {
                // Instant capture mode (countdown = 0s or Instant Capture enabled): download the physical shot directly
                isCapturingSequence = true
                cameraError = null
                statusBanner = "Shutter fisik terdeteksi — mengunduh foto dari Sony A7..."
                flashAlphaTarget = 0.92f
                val shot = viewModel.downloadSonyPhysicalPhoto()
                delay(120)
                flashAlphaTarget = 0f
                if (shot != null) {
                    val oriented = if (latestMirrorPreview) {
                        val m = Matrix().apply { postScale(-1f, 1f) }
                        Bitmap.createBitmap(shot, 0, 0, shot.width, shot.height, m, true)
                    } else shot
                    val cropped = cropToAspectRatio(oriented, latestPreviewRatioFloat)
                    if (cropped !== oriented) oriented.recycle()
                    val filtered = ArayFilters.applyToBitmap(cropped, latestSelectedFilterId)
                    if (filtered !== cropped) cropped.recycle()
                    capturedShots.add(filtered)
                    if (capturedShots.size >= latestRequiredShots) {
                        latestFinalize()
                    } else {
                        statusBanner = "Foto ${capturedShots.size}/$latestRequiredShots dari shutter fisik diterima! Tekan shutter lagi atau ketuk Finish."
                    }
                } else {
                    statusBanner = null
                    cameraError = "Shutter fisik terdeteksi, namun gagal mengunduh foto. Set Still Img. Save Dest. = PC+Camera / PC Only & format JPEG."
                }
                isCapturingSequence = false
            } else {
                // Standard Booth mode: run the exact same countdown + multi-shot sequence as the on-screen shutter button
                latestStartPhotoSequence()
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (!isRecording) return@LaunchedEffect
        while (isRecording && recordingSecondsLeft > 0) {
            delay(1000)
            recordingSecondsLeft -= 1
        }
        if (isRecording) {
            activeRecording?.stop()
        }
    }

    val filterDef = remember(selectedFilterId) { ArayFilters.findById(selectedFilterId) }
    val cameraSourceLabel = when (settings.cameraSource) {
        "uvc_capture_card" -> "USB Capture Card"
        "ptp_dslr", "canon_ptp", "nikon_ptp", "generic_ptp", "sony_wifi" -> {
            val transport = ptpBrandLabel
            when (val st = sonyState) {
                is SonyConnectionState.Connected -> buildString {
                    append(if (st.isWifi) "Sony WiFi" else ptpBrandLabel)
                    if (st.resolutionLabel.isNotBlank()) append(" · ${st.resolutionLabel}")
                    if (st.fps > 0) append(" · ${st.fps} FPS") else append(" · Live")
                }
                is SonyConnectionState.Connecting -> "$transport · Connecting"
                is SonyConnectionState.RequestingPermission -> "$transport · Permission"
                is SonyConnectionState.Error -> "$transport · Disconnected"
                is SonyConnectionState.Disconnected -> if (isSonyWifi) "Sony WiFi Remote" else ptpBrandLabel
            }
        }
        else -> "Built-in"
    }

    // Main Booth layout
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (compositeResult != null) {
            val result = compositeResult!!
            val mediaEntity = result.media
            val bmp = result.bitmap
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SurfaceBase)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Looking Good!",
                        color = Gold300,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    ArayBadge(text = if (result.isVideo) "Video Saved" else "Saved Locally", variant = ArayBadgeVariant.SUCCESS)
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceRaised)
                        .border(1.dp, Gold400.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (result.isVideo) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoPath(mediaEntity.originalPath)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            update = { vv ->
                                vv.setVideoPath(mediaEntity.originalPath)
                                vv.start()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Captured composite photo",
                            modifier = Modifier.fillMaxSize().padding(8.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                }

                // Individual shot thumbnails — tap any shot to retake only that frame (from original ARAY v4.6.2)
                if (!result.isVideo && capturedShots.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Ketuk foto kecil untuk mengulang jepretan tertentu",
                        color = Silver400,
                        style = MaterialTheme.typography.labelSmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        capturedShots.forEachIndexed { idx, shotBmp ->
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, PurpleHaze300.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    .clickable { retakeSingleShot(idx) }
                                    .testTag("booth_retake_shot_${idx + 1}")
                            ) {
                                Image(
                                    bitmap = shotBmp.asImageBitmap(),
                                    contentDescription = "Retake shot ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text("${idx + 1}", color = Gold300, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Prominent Queue Number & Filename card (from original ARAY v4.7.30 / v4.7.101)
                Surface(
                    color = PurpleHaze500.copy(alpha = 0.16f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Gold400.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("booth_queue_number_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.ConfirmationNumber,
                            contentDescription = "Queue number",
                            tint = Gold300,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Antrean ke: ${result.queueNumber}",
                                color = Gold300,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = result.fileName,
                                color = Silver200,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ArayBadge(text = "#${result.queueNumber}", variant = ArayBadgeVariant.GOLD)
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!result.isVideo && bmp != null && settings.showPrintButton) {
                        ArayButton(
                            text = "Print",
                            icon = Icons.Default.Print,
                            variant = ArayButtonVariant.SILVER,
                            onClick = {
                                if (activity != null) {
                                    viewModel.printBitmap(activity, bmp, "ARAY_Q${result.queueNumber}")
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("booth_print_button")
                        )
                    }
                    if (settings.showShareButton) {
                        ArayButton(
                            text = "Share",
                            icon = Icons.Default.Share,
                            variant = ArayButtonVariant.SILVER,
                            onClick = {
                                viewModel.shareMediaFile(mediaEntity.originalPath, settings.shareQrLink)
                            },
                            modifier = Modifier.weight(1f).testTag("booth_share_button")
                        )
                    }
                    if (settings.shareQrEnabled && settings.shareQrLink.isNotBlank()) {
                        ArayButton(
                            text = "QR",
                            icon = Icons.Default.QrCode2,
                            variant = ArayButtonVariant.GOLD,
                            onClick = { showQrDialog = true },
                            modifier = Modifier.weight(0.8f).testTag("booth_qr_button")
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArayButton(
                        text = "Retake",
                        icon = Icons.Default.Refresh,
                        variant = ArayButtonVariant.GHOST,
                        onClick = {
                            compositeResult = null
                            capturedShots.clear()
                        },
                        modifier = Modifier.weight(1f).testTag("booth_retake_button")
                    )
                    ArayButton(
                        text = "Done",
                        icon = Icons.Default.Check,
                        variant = ArayButtonVariant.PRIMARY,
                        onClick = {
                            compositeResult = null
                            capturedShots.clear()
                        },
                        modifier = Modifier.weight(1f).testTag("booth_done_button")
                    )
                }
            }
        } else {
            // Camera Preview surface — deterministic BoxWithConstraints sizing fixes aspect ratio updates
            // immediately for both Sony/Canon/Nikon Live View and CameraX PreviewView (no stale bounds!)
            LaunchedEffect(selectedRatio, isSonyMode, mirrorPreview, selectedFilterId) {
                if (!isSonyMode) {
                    previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
                    previewView.post {
                        previewView.requestLayout()
                        previewView.invalidate()
                    }
                }
            }
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val availW = maxWidth
                val availH = maxHeight
                val containerRatio = if (availH.value > 0f) availW.value / availH.value else 9f / 16f
                val targetW = if (previewRatioFloat > containerRatio) availW else availH * previewRatioFloat
                val targetH = if (previewRatioFloat > containerRatio) availW / previewRatioFloat else availH
                val framedPreviewModifier = Modifier
                    .size(width = targetW, height = targetH)
                    .clipToBounds()
                    .border(1.dp, Color.White.copy(alpha = 0.24f))

                if (isSonyMode) {
                    if (sonyLiveFrame != null) {
                        Box(
                            modifier = framedPreviewModifier,
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = sonyLiveFrame!!.asImageBitmap(),
                                contentDescription = "Camera Live View",
                                contentScale = ContentScale.Crop,
                                colorFilter = if (selectedFilterId != "original") {
                                    androidx.compose.ui.graphics.ColorFilter.colorMatrix(ColorMatrix(filterDef.matrix))
                                } else null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = if (mirrorPreview) -1f else 1f
                                    }
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(28.dp)
                        ) {
                            when (val st = sonyState) {
                                is SonyConnectionState.Connecting -> {
                                    CircularProgressIndicator(color = Gold400)
                                    Text(
                                        text = st.deviceName,
                                        color = Silver100,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = st.step,
                                        color = Silver300,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                is SonyConnectionState.RequestingPermission -> {
                                    CircularProgressIndicator(color = PurpleHaze300)
                                    Text(
                                        text = "Tap OK on Android's USB permission dialog for ${st.deviceName}.",
                                        color = Silver200,
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                is SonyConnectionState.Connected -> {
                                    CircularProgressIndicator(color = Gold400)
                                    Text(
                                        text = "Connected to ${st.deviceName}",
                                        color = Silver100,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = st.liveViewHint.ifBlank { "Waiting for Live View frames..." },
                                        color = Silver300,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        ArayButton(
                                            text = "Retry Live View",
                                            icon = Icons.Default.Refresh,
                                            variant = ArayButtonVariant.GOLD,
                                            onClick = { viewModel.restartSonyLiveView() },
                                            modifier = Modifier.testTag("booth_sony_retry_liveview_button")
                                        )
                                        ArayButton(
                                            text = "Use Built-in",
                                            variant = ArayButtonVariant.SILVER,
                                            onClick = { viewModel.updateSettings { it.copy(cameraSource = "builtin") } },
                                            modifier = Modifier.testTag("booth_fallback_builtin_connected_button")
                                        )
                                    }
                                }
                                is SonyConnectionState.Error -> {
                                    Icon(
                                        if (isSonyWifi) Icons.Default.Wifi else Icons.Default.Usb,
                                        contentDescription = null,
                                        tint = StatusDanger,
                                        modifier = Modifier.size(52.dp)
                                    )
                                    Text(
                                        text = st.message,
                                        color = Silver100,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    if (!st.tip.isNullOrBlank()) {
                                        Text(
                                            text = st.tip,
                                            color = Gold300,
                                            style = MaterialTheme.typography.bodySmall,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        ArayButton(
                                            text = "Reconnect",
                                            icon = Icons.Default.Refresh,
                                            variant = ArayButtonVariant.GOLD,
                                            onClick = {
                                                if (isSonyWifi) {
                                                    viewModel.connectSonyWifi(settings.sonyWifiHost, settings.sonyWifiPort)
                                                } else {
                                                    viewModel.connectSonyCamera(settings.cameraDeviceId)
                                                }
                                            },
                                            modifier = Modifier.testTag("booth_sony_reconnect_button")
                                        )
                                        ArayButton(
                                            text = "Use Built-in",
                                            variant = ArayButtonVariant.SILVER,
                                            onClick = { viewModel.updateSettings { it.copy(cameraSource = "builtin") } },
                                            modifier = Modifier.testTag("booth_fallback_builtin_button")
                                        )
                                    }
                                }
                                is SonyConnectionState.Disconnected -> {
                                    Icon(
                                        if (isSonyWifi) Icons.Default.Wifi else Icons.Default.Usb,
                                        contentDescription = null,
                                        tint = Gold300,
                                        modifier = Modifier.size(52.dp)
                                    )
                                    Text(
                                        text = if (isSonyWifi) {
                                            "Connect to your Sony A7 Wi-Fi hotspot."
                                        } else {
                                            "Connect your $ptpBrandLabel camera via USB OTG cable."
                                        },
                                        color = Silver100,
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = when (settings.cameraSource) {
                                            "sony_wifi" -> "Join DIRECT-... Wi-Fi from Sony A7 → Send to Smartphone (${settings.sonyWifiHost}:${settings.sonyWifiPort})."
                                            "canon_ptp" -> "Matikan Wi-Fi Canon, set mode M/Av/Tv/P, pasang kartu SD (JPEG)."
                                            "nikon_ptp" -> "Pasang kartu SD (JPEG) di Nikon, set mode M/A/S/P, tutup app MTP lain."
                                            "generic_ptp" -> "Set USB mode kamera ke PTP / PC Tether (capture foto standar)."
                                            else -> "Sony: Menu → Setup → USB Connection → PC Remote & USB LUN → Single (Canon & Nikon juga otomatis terdeteksi)."
                                        },
                                        color = Silver400,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center
                                    )
                                    ArayButton(
                                        text = if (isSonyWifi) "Connect Sony WiFi" else "Connect $ptpBrandLabel",
                                        icon = if (isSonyWifi) Icons.Default.Wifi else Icons.Default.Usb,
                                        variant = ArayButtonVariant.GOLD,
                                        onClick = {
                                            if (isSonyWifi) {
                                                viewModel.connectSonyWifi(settings.sonyWifiHost, settings.sonyWifiPort)
                                            } else {
                                                viewModel.connectSonyCamera(settings.cameraDeviceId)
                                            }
                                        },
                                        modifier = Modifier.testTag("booth_sony_connect_button")
                                    )
                                }
                            }
                        }
                    }
                } else if (hasCameraPermission) {
                    Box(
                        modifier = framedPreviewModifier,
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            factory = { previewView },
                            update = { pv ->
                                // Always read selectedRatio so Compose triggers relayout on ratio changes;
                                // live viewfinder MUST always FILL_CENTER so the selected aspect ratio box
                                // is genuinely filled edge-to-edge (no tiny letterboxed 3:4 preview!).
                                val activeRatio = selectedRatio
                                val targetScale = PreviewView.ScaleType.FILL_CENTER
                                if (pv.scaleType != targetScale) {
                                    pv.scaleType = targetScale
                                }
                                pv.tag = activeRatio
                                pv.post {
                                    pv.requestLayout()
                                    pv.invalidate()
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = if (isFrontCamera && mirrorPreview) -1f else 1f
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && selectedFilterId != "original") {
                                        renderEffect = android.graphics.RenderEffect.createColorFilterEffect(
                                            android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(filterDef.matrix))
                                        ).asComposeRenderEffect()
                                    } else {
                                        renderEffect = null
                                    }
                                }
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            Icons.Default.CameraAlt,
                            contentDescription = null,
                            tint = PurpleHaze300,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Camera permission is needed to start the booth.",
                            color = Silver200,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        ArayButton(
                            text = "Grant Camera Permission",
                            onClick = {
                                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                            },
                            modifier = Modifier.testTag("booth_grant_camera_button")
                        )
                    }
                }
            }

            // Flash overlay
            if (flashAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(flashAlpha)
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "YAP!",
                        color = PurpleHaze500,
                        fontSize = 64.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Countdown overlay
            if (countdownDisplay > 0) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f))
                            .border(3.dp, Gold400, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = countdownDisplay.toString(),
                            color = Gold300,
                            fontSize = 72.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // Saving overlay
            if (isSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Gold400)
                        Spacer(Modifier.height(12.dp))
                        Text("Compositing your ARAY strip...", color = Silver100, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            // Minimalist Top HUD bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.32f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Status + Kiosk/Switch row (never overflows on narrow screens)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArayBadge(
                            text = cameraSourceLabel,
                            variant = if (settings.cameraSource == "builtin") ArayBadgeVariant.PURPLE else ArayBadgeVariant.GOLD
                        )
                        if (activeEvent != null) {
                            ArayBadge(text = activeEvent!!.name.take(16), variant = ArayBadgeVariant.SILVER)
                        }
                        if (isSonyMode) {
                            val st = sonyState as? SonyConnectionState.Connected
                            val exposure = listOfNotNull(
                                st?.iso?.takeIf { it.isNotBlank() }?.let { "ISO $it" },
                                st?.shutterSpeed?.takeIf { it.isNotBlank() },
                                st?.aperture?.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            if (exposure.isNotBlank()) {
                                ArayBadge(text = exposure, variant = ArayBadgeVariant.PURPLE)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isSonyMode) {
                            IconButton(
                                onClick = { isFrontCamera = !isFrontCamera },
                                modifier = Modifier.testTag("booth_flip_camera_button")
                            ) {
                                Icon(Icons.Default.Cameraswitch, contentDescription = "Switch camera", tint = Silver100)
                            }
                        }
                        if (settings.kioskMode) {
                            IconButton(
                                onClick = onRequestExitKiosk,
                                modifier = Modifier.testTag("booth_exit_kiosk_button")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = "Exit kiosk mode", tint = Gold300)
                            }
                        }
                    }
                }

                // Minimalist essential quick toggles: Countdown, Palm Trigger, Mirror (+ Photo/Video if combined)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BoothMinimalToggle(
                        label = if (countdownSeconds > 0) "${countdownSeconds}s" else "Off",
                        icon = Icons.Default.Timer,
                        active = countdownSeconds > 0,
                        onClick = {
                            val opts = listOf(0, 3, 5, 7, 10)
                            val next = opts[(opts.indexOf(countdownSeconds).coerceAtLeast(0) + 1) % opts.size]
                            countdownSeconds = next
                            viewModel.updateSettings { it.copy(boothCountdownSeconds = next) }
                        },
                        testTag = "booth_countdown_chip"
                    )
                    BoothMinimalToggle(
                        label = "Palm",
                        icon = Icons.Default.PanTool,
                        active = settings.palmTrigger,
                        onClick = {
                            viewModel.updateSettings { it.copy(palmTrigger = !it.palmTrigger) }
                        },
                        testTag = "booth_palm_toggle"
                    )
                    BoothMinimalToggle(
                        label = "Mirror",
                        icon = Icons.Default.Flip,
                        active = mirrorPreview,
                        onClick = {
                            val next = !mirrorPreview
                            mirrorPreview = next
                            viewModel.updateSettings { it.copy(cameraMirror = next) }
                        },
                        testTag = "booth_mirror_button"
                    )
                    if (settings.boothMode == "combined") {
                        BoothMinimalToggle(
                            label = if (mode == "photo") "Photo" else "Video",
                            icon = if (mode == "photo") Icons.Default.CameraAlt else Icons.Default.Videocam,
                            active = mode == "video",
                            onClick = {
                                if (!isRecording && !isCapturingSequence) {
                                    mode = if (mode == "photo") "video" else "photo"
                                }
                            },
                            testTag = "booth_mode_toggle"
                        )
                    }
                }

                // Minimalist floating Palm Trigger status pill (shown only while active in preview)
                AnimatedVisibility(
                    visible = settings.palmTrigger &&
                        compositeResult == null &&
                        countdownDisplay == 0 &&
                        !isSaving &&
                        !isRecording &&
                        !isCapturingSequence &&
                        palmState.message.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val accentColor = when (palmState.phase) {
                        PalmPhase.CONFIRMED -> StatusSuccess
                        PalmPhase.DETECTED, PalmPhase.COOLDOWN -> Gold300
                        PalmPhase.ERROR -> StatusDanger
                        else -> Silver100
                    }
                    val borderColor = when (palmState.phase) {
                        PalmPhase.CONFIRMED -> StatusSuccess.copy(alpha = 0.7f)
                        PalmPhase.DETECTED, PalmPhase.COOLDOWN -> Gold300.copy(alpha = 0.65f)
                        PalmPhase.ERROR -> StatusDanger.copy(alpha = 0.65f)
                        else -> Color.White.copy(alpha = 0.18f)
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.42f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, borderColor),
                            modifier = Modifier.testTag("booth_palm_status_pill")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PanTool,
                                        contentDescription = "Palm trigger status",
                                        tint = accentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = palmState.message,
                                        color = accentColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (palmState.phase == PalmPhase.DETECTED) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    LinearProgressIndicator(
                                        progress = { palmState.holdProgress.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(2.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = Gold300,
                                        trackColor = Color.White.copy(alpha = 0.2f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Error / Status banners
                AnimatedVisibility(visible = cameraError != null, enter = fadeIn(), exit = fadeOut()) {
                    ArayCard(
                        backgroundColor = StatusDanger.copy(alpha = 0.22f),
                        borderColor = StatusDanger.copy(alpha = 0.5f),
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Usb, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                            Text(
                                text = cameraError ?: "",
                                color = Silver100,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { cameraError = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss error", tint = Silver200, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = statusBanner != null) {
                    ArayCard(
                        backgroundColor = StatusSuccess.copy(alpha = 0.22f),
                        borderColor = StatusSuccess.copy(alpha = 0.5f),
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(18.dp))
                            Text(statusBanner ?: "", color = Silver100, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            if (savedVideoMedia != null) {
                                Text(
                                    text = "Share",
                                    color = Gold300,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier
                                        .clickable {
                                            viewModel.shareMediaFile(savedVideoMedia!!.originalPath, settings.shareQrLink)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            IconButton(onClick = { statusBanner = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Silver200, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Minimalist Bottom HUD (Shutter only + pending physical-shutter thumbnails)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Shot progress thumbnails while capturing or collecting physical-shutter shots
                if (capturedShots.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        capturedShots.forEachIndexed { idx, bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Shot ${idx + 1}",
                                modifier = Modifier
                                    .size(44.dp)
                                    .padding(horizontal = 3.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, Gold400, RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Text(
                            text = "${capturedShots.size}/$requiredShots",
                            color = Gold300,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(start = 8.dp, end = 8.dp)
                        )
                        if (!isCapturingSequence && !isSaving) {
                            Surface(
                                onClick = {
                                    scope.launch {
                                        finalizeCapturedShots()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Gold400,
                                modifier = Modifier.height(48.dp).testTag("booth_finish_shots_button")
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text("Finish", color = SurfaceBase, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                onClick = {
                                    capturedShots.clear()
                                    statusBanner = null
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.height(48.dp).testTag("booth_clear_shots_button")
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("Clear", color = Silver200, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Shutter bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Symmetric spacer to keep the main shutter button centered
                    Spacer(modifier = Modifier.size(52.dp))

                    // Main Shutter Button
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) StatusDanger else Color.White)
                            .border(4.dp, if (mode == "video") StatusDanger.copy(alpha = 0.7f) else Gold400, CircleShape)
                            .clickable(enabled = !isCapturingSequence && !isSaving) {
                                if (mode == "video") toggleVideoRecording() else startPhotoSequence()
                            }
                            .testTag("booth_shutter_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isRecording) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Stop, contentDescription = "Stop recording", tint = Color.White, modifier = Modifier.size(28.dp))
                                Text("${recordingSecondsLeft}s", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        } else if (mode == "video") {
                            Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(StatusDanger))
                        } else {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Capture photo", tint = SurfaceBase, modifier = Modifier.size(32.dp))
                        }
                    }

                    // Placeholder badge showing shot count / recording state
                    Box(
                        modifier = Modifier.size(52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (mode == "video") "${activeVideoTemplate.duration}s" else "${requiredShots}x",
                                color = Gold300,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (mode == "video") "MAX" else "SHOT",
                                color = Silver400,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQrDialog && settings.shareQrLink.isNotBlank()) {
        val qrBmp = remember(settings.shareQrLink) { QrCodeGenerator.generate(settings.shareQrLink, 512) }
        Dialog(onDismissRequest = { showQrDialog = false }) {
            ArayCard(backgroundColor = SurfaceElevated, borderColor = Gold400.copy(alpha = 0.5f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Scan to Download", color = Gold300, style = MaterialTheme.typography.headlineSmall)
                    if (qrBmp != null) {
                        Image(
                            bitmap = qrBmp.asImageBitmap(),
                            contentDescription = "Share QR Code",
                            modifier = Modifier.size(220.dp).clip(RoundedCornerShape(14.dp))
                        )
                    }
                    Text(settings.shareQrLink, color = Silver300, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    ArayButton(text = "Close", onClick = { showQrDialog = false }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun BoothMinimalToggle(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    // Full 48.dp touch target wrapping a sleek 34.dp translucent pill
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (active) Gold400.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.08f),
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = if (active) Gold300.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f)
            )
        ) {
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Gold300 else Silver300,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    color = if (active) Gold300 else Silver200,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun cropToAspectRatio(src: Bitmap, targetRatio: Float): Bitmap {
    if (src.width <= 0 || src.height <= 0 || targetRatio <= 0f) return src
    val srcRatio = src.width.toFloat() / src.height.toFloat()
    if (kotlin.math.abs(srcRatio - targetRatio) < 0.01f) return src
    return if (srcRatio > targetRatio) {
        val newW = (src.height * targetRatio).toInt().coerceIn(1, src.width)
        val x = (src.width - newW) / 2
        Bitmap.createBitmap(src, x, 0, newW, src.height)
    } else {
        val newH = (src.width / targetRatio).toInt().coerceIn(1, src.height)
        val y = (src.height - newH) / 2
        Bitmap.createBitmap(src, 0, y, src.width, newH)
    }
}
