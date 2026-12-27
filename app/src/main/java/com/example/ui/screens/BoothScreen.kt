package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorMatrixColorFilter
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val customTemplates by viewModel.customTemplates.collectAsStateWithLifecycle()
    val activeEvent by viewModel.activeEvent.collectAsStateWithLifecycle()
    val sonyState by viewModel.sonyConnectionState.collectAsStateWithLifecycle()
    val sonyLiveFrame by viewModel.sonyLiveViewFrame.collectAsStateWithLifecycle()

    val initialMode = when (settings.boothMode) {
        "video" -> "video"
        else -> "photo"
    }
    var mode by remember(settings.boothMode) { mutableStateOf(initialMode) }
    val isSonyWifi = settings.cameraSource == "sony_wifi"
    val isSonyMode = (settings.cameraSource == "ptp_dslr" || isSonyWifi) && mode == "photo"
    var isFrontCamera by remember(settings.cameraFacing) { mutableStateOf(settings.cameraFacing == "user") }
    var mirrorPreview by remember(settings.cameraMirror) { mutableStateOf(settings.cameraMirror) }
    var selectedFilterId by remember(mode, settings.cameraEffect, settings.cameraEffectVideo) {
        mutableStateOf(if (mode == "video") settings.cameraEffectVideo else settings.cameraEffect)
    }
    var selectedRatio by remember(mode, settings.aspectRatio, settings.aspectRatioVideo) {
        mutableStateOf(if (mode == "video") settings.aspectRatioVideo else settings.aspectRatio)
    }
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
    var compositeResult by remember { mutableStateOf<Pair<MediaEntity, Bitmap>?>(null) }
    var showQrDialog by remember { mutableStateOf(false) }
    var savedVideoMedia by remember { mutableStateOf<MediaEntity?>(null) }

    var isRecording by remember { mutableStateOf(false) }
    var recordingSecondsLeft by remember { mutableIntStateOf(0) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }

    // Fallback photo picker when no camera is available or for testing
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
                if (bmp != null) {
                    val filtered = ArayFilters.applyToBitmap(bmp, selectedFilterId)
                    capturedShots.add(filtered)
                    if (capturedShots.size >= requiredShots) {
                        isSaving = true
                        val preset = QualityPreset.fromKey(settings.photoQuality)
                        val result = viewModel.saveBoothComposite(
                            shots = capturedShots.toList(),
                            templateId = settings.selectedTemplateId,
                            aspectRatio = selectedRatio,
                            fitMode = settings.photoFitMode,
                            jpegQuality = preset.jpegQuality
                        )
                        compositeResult = result
                        isSaving = false
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            cameraExecutor.shutdown()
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

    // Bind CameraX (for built-in camera or video recording)
    LaunchedEffect(hasCameraPermission, isFrontCamera, mode, isSonyMode) {
        if (isSonyMode || !hasCameraPermission) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                cameraProvider.unbindAll()

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val selector = if (isFrontCamera && cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }

                if (mode == "video") {
                    val recorder = Recorder.Builder()
                        .setQualitySelector(QualitySelector.from(Quality.HD))
                        .build()
                    val vc = VideoCapture.withOutput(recorder)
                    videoCapture = vc
                    imageCapture = null
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, vc)
                } else {
                    val ic = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    imageCapture = ic
                    videoCapture = null
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, ic)
                }
                cameraError = null
            }.onFailure { err ->
                cameraError = "Your camera took a little break. ${err.message ?: ""}".trim()
            }
        }, ContextCompat.getMainExecutor(context))
    }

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
                    val preset = QualityPreset.fromKey(settings.photoQuality)
                    val scaled = if (oriented.width > preset.maxWidth) {
                        val h = (oriented.height.toFloat() * preset.maxWidth / oriented.width).toInt().coerceAtLeast(1)
                        Bitmap.createScaledBitmap(oriented, preset.maxWidth, h, true).also {
                            if (it !== oriented) oriented.recycle()
                        }
                    } else oriented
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

    fun startPhotoSequence() {
        if (isCapturingSequence || isSaving) return
        scope.launch {
            isCapturingSequence = true
            capturedShots.clear()
            compositeResult = null
            val preset = QualityPreset.fromKey(settings.photoQuality)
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
                        val filtered = ArayFilters.applyToBitmap(oriented, selectedFilterId)
                        filtered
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
                isSaving = true
                val result = viewModel.saveBoothComposite(
                    shots = capturedShots.toList(),
                    templateId = settings.selectedTemplateId,
                    aspectRatio = selectedRatio,
                    fitMode = settings.photoFitMode,
                    jpegQuality = preset.jpegQuality
                )
                compositeResult = result
                isSaving = false
                if (settings.autoPrint && activity != null) {
                    viewModel.printBitmap(activity, result.second, "ARAY_${result.first.id.take(8)}")
                }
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
        scope.launch {
            val event = viewModel.ensureEventForBooth()
            val dir = viewModel.storageManager.ensureEventFolders(settings.storagePath, event.code)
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
                                savedVideoMedia = saved
                                statusBanner = "Video saved to gallery!"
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

    val previewRatioFloat = when (selectedRatio) {
        "1:1" -> 1f
        "4:3" -> 4f / 3f
        "16:9" -> 16f / 9f
        else -> 9f / 16f
    }
    val filterDef = remember(selectedFilterId) { ArayFilters.findById(selectedFilterId) }
    val cameraSourceLabel = when (settings.cameraSource) {
        "uvc_capture_card" -> "USB Capture Card"
        "ptp_dslr", "sony_wifi" -> {
            val transport = if (isSonyWifi) "Sony WiFi" else "Sony PTP"
            when (val st = sonyState) {
                is SonyConnectionState.Connected -> buildString {
                    append(if (st.isWifi) "Sony WiFi" else "Sony PTP")
                    if (st.resolutionLabel.isNotBlank()) append(" · ${st.resolutionLabel}")
                    if (st.fps > 0) append(" · ${st.fps} FPS") else append(" · Live")
                }
                is SonyConnectionState.Connecting -> "$transport · Connecting"
                is SonyConnectionState.RequestingPermission -> "$transport · Permission"
                is SonyConnectionState.Error -> "$transport · Disconnected"
                is SonyConnectionState.Disconnected -> if (isSonyWifi) "Sony WiFi Remote" else "Direct USB DSLR"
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
            val (mediaEntity, bmp) = compositeResult!!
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
                    ArayBadge(text = "Saved Locally", variant = ArayBadgeVariant.SUCCESS)
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceRaised)
                        .border(1.dp, Gold400.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Captured composite photo",
                        modifier = Modifier.fillMaxSize().padding(8.dp),
                        contentScale = ContentScale.Fit
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (settings.showPrintButton) {
                        ArayButton(
                            text = "Print",
                            icon = Icons.Default.Print,
                            variant = ArayButtonVariant.SILVER,
                            onClick = {
                                if (activity != null) {
                                    viewModel.printBitmap(activity, bmp, "ARAY_${mediaEntity.id.take(8)}")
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
            // Camera Preview surface
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (isSonyMode) {
                    if (sonyLiveFrame != null) {
                        Image(
                            bitmap = sonyLiveFrame!!.asImageBitmap(),
                            contentDescription = "Sony A7 Live View",
                            contentScale = ContentScale.Crop,
                            colorFilter = if (selectedFilterId != "original") {
                                androidx.compose.ui.graphics.ColorFilter.colorMatrix(ColorMatrix(filterDef.matrix))
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(previewRatioFloat, matchHeightConstraintsFirst = previewRatioFloat < 1f)
                                .graphicsLayer {
                                    if (mirrorPreview) scaleX = -1f
                                }
                        )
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
                                            text = "Reconnect Sony",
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
                                            "Connect your Sony A7 via USB OTG cable."
                                        },
                                        color = Silver100,
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (isSonyWifi) {
                                            "Join DIRECT-... Wi-Fi from Sony A7 → Send to Smartphone (${settings.sonyWifiHost}:${settings.sonyWifiPort})."
                                        } else {
                                            "Set camera Menu → Setup → USB Connection → PC Remote & USB LUN → Single."
                                        },
                                        color = Silver400,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center
                                    )
                                    ArayButton(
                                        text = if (isSonyWifi) "Connect Sony WiFi" else "Connect Sony A7",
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
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(previewRatioFloat, matchHeightConstraintsFirst = previewRatioFloat < 1f)
                            .graphicsLayer {
                                if (isFrontCamera && mirrorPreview) scaleX = -1f
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && selectedFilterId != "original") {
                                    renderEffect = android.graphics.RenderEffect.createColorFilterEffect(
                                        android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(filterDef.matrix))
                                    ).asComposeRenderEffect()
                                } else {
                                    renderEffect = null
                                }
                            }
                    )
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

            // Top HUD bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ArayBadge(
                            text = cameraSourceLabel,
                            variant = if (settings.cameraSource == "builtin") ArayBadgeVariant.PURPLE else ArayBadgeVariant.GOLD
                        )
                        if (activeEvent != null) {
                            ArayBadge(text = activeEvent!!.name.take(18), variant = ArayBadgeVariant.SILVER)
                        }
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (settings.kioskMode) {
                            IconButton(
                                onClick = onRequestExitKiosk,
                                modifier = Modifier.testTag("booth_exit_kiosk_button")
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = "Exit kiosk mode", tint = Gold300)
                            }
                        }
                        IconButton(
                            onClick = { isFrontCamera = !isFrontCamera },
                            modifier = Modifier.testTag("booth_flip_camera_button")
                        ) {
                            Icon(Icons.Default.Cameraswitch, contentDescription = "Switch camera", tint = Silver100)
                        }
                        IconButton(
                            onClick = { mirrorPreview = !mirrorPreview },
                            modifier = Modifier.testTag("booth_mirror_button")
                        ) {
                            Icon(
                                Icons.Default.Flip,
                                contentDescription = "Mirror preview",
                                tint = if (mirrorPreview) Gold300 else Silver400
                            )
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

            // Bottom HUD controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Shot progress thumbnails while capturing
                if (capturedShots.isNotEmpty() && isCapturingSequence) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                // Filter strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArayFilters.ALL.forEach { f ->
                        val active = f.id == selectedFilterId
                        Surface(
                            onClick = {
                                selectedFilterId = f.id
                                if (mode == "video") {
                                    viewModel.updateSettings { it.copy(cameraEffectVideo = f.id) }
                                } else {
                                    viewModel.updateSettings { it.copy(cameraEffect = f.id) }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = if (active) PurpleHaze500 else Color.White.copy(alpha = 0.12f),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (active) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Gold300, modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = f.name,
                                    color = if (active) Color.White else Silver200,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                // Quick chips row: Ratio, Countdown, Template
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.boothMode == "combined") {
                        BoothMiniChip(
                            label = if (mode == "photo") "Photo" else "Video",
                            icon = if (mode == "photo") Icons.Default.CameraAlt else Icons.Default.Videocam,
                            highlighted = true,
                            onClick = {
                                if (!isRecording && !isCapturingSequence) {
                                    mode = if (mode == "photo") "video" else "photo"
                                }
                            },
                            testTag = "booth_mode_toggle"
                        )
                    }
                    BoothMiniChip(
                        label = selectedRatio,
                        onClick = {
                            val ratios = listOf("9:16", "1:1", "4:3", "16:9")
                            val next = ratios[(ratios.indexOf(selectedRatio) + 1) % ratios.size]
                            selectedRatio = next
                            if (mode == "video") {
                                viewModel.updateSettings { it.copy(aspectRatioVideo = next) }
                            } else {
                                viewModel.updateSettings { it.copy(aspectRatio = next) }
                            }
                        },
                        testTag = "booth_ratio_chip"
                    )
                    BoothMiniChip(
                        label = "${countdownSeconds}s",
                        icon = Icons.Default.Timer,
                        onClick = {
                            val opts = listOf(0, 3, 5, 7, 10)
                            val next = opts[(opts.indexOf(countdownSeconds).coerceAtLeast(0) + 1) % opts.size]
                            countdownSeconds = next
                            viewModel.updateSettings { it.copy(boothCountdownSeconds = next) }
                        },
                        testTag = "booth_countdown_chip"
                    )
                    if (mode == "photo") {
                        BoothMiniChip(
                            label = "$activeTemplateName ($requiredShots)",
                            icon = Icons.Default.DashboardCustomize,
                            onClick = onOpenTemplates,
                            testTag = "booth_template_chip"
                        )
                    } else {
                        BoothMiniChip(
                            label = "${activeVideoTemplate.name} · ${activeVideoTemplate.duration}s",
                            icon = Icons.Default.Videocam,
                            onClick = {},
                            testTag = "booth_video_template_chip"
                        )
                    }
                }

                // Shutter bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Pick photo fallback for emulator / importing a shot
                    Surface(
                        onClick = {
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.size(52.dp).testTag("booth_import_photo_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add photo from gallery", tint = Silver100)
                        }
                    }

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
private fun BoothMiniChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) Gold400.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.14f),
        modifier = Modifier.height(48.dp).testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (highlighted) Gold300 else PurpleHaze200,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                color = if (highlighted) Gold300 else Silver100,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
