package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShutterSpeed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.camera.SonyConnectionState
import com.example.data.model.AraySettings
import com.example.data.model.QualityPreset
import com.example.data.model.formatBytes
import com.example.domain.ArayFilters
import com.example.domain.ArayTemplates
import com.example.domain.ArayVideoTemplates
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
import com.example.ui.components.ArayProgress
import com.example.ui.components.AraySettingRow
import com.example.ui.components.AraySwitch
import com.example.ui.theme.Gold300
import com.example.ui.theme.Gold400
import com.example.ui.theme.PurpleHaze300
import com.example.ui.theme.PurpleHaze500
import com.example.ui.theme.Silver100
import com.example.ui.theme.Silver200
import com.example.ui.theme.Silver300
import com.example.ui.theme.Silver400
import com.example.ui.theme.Silver500
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SurfaceElevated
import com.example.ui.viewmodel.ArayViewModel

@Composable
fun SettingsScreen(
    viewModel: ArayViewModel,
    settings: AraySettings,
    onPickBackupFolder: () -> Unit
) {
    val storageInfo by viewModel.storageInfo.collectAsStateWithLifecycle()
    val usbCameras by viewModel.usbCameras.collectAsStateWithLifecycle()
    val sonyState by viewModel.sonyConnectionState.collectAsStateWithLifecycle()
    val sonyLogs by viewModel.sonyDiagnosticLogs.collectAsStateWithLifecycle()

    var showVideoTemplateMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var showVideoFilterMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showSonyLogs by remember { mutableStateOf(false) }
    var wifiHostInput by remember(settings.sonyWifiHost) { mutableStateOf(settings.sonyWifiHost) }
    var wifiPortInput by remember(settings.sonyWifiPort) { mutableStateOf(settings.sonyWifiPort.toString()) }
    var kioskPasswordInput by remember(settings.boothFullscreenPassword) { mutableStateOf(settings.boothFullscreenPassword) }
    var qrLinkInput by remember(settings.shareQrLink) { mutableStateOf(settings.shareQrLink) }
    var palmSensitivityDraft by remember(settings.palmTriggerSensitivity) { mutableStateOf(settings.palmTriggerSensitivity) }

    val activeQuality = QualityPreset.fromKey(settings.photoQuality)
    val guest5000Est = when (settings.photoQuality) {
        "small" -> "~0.4 GB"
        "medium" -> "~1.2 GB"
        "high" -> "~2.4 GB"
        else -> "~5.0 GB"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 32.dp)
    ) {
        item {
            ArayGradientTitle(text = "Settings")
            Text("Configure booth camera, quality, storage, and kiosk mode", color = Silver400, style = MaterialTheme.typography.bodySmall)
        }

        // Local Storage Card
        item {
            ArayCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Storage, contentDescription = null, tint = Gold300)
                        Text("Local Storage", color = Silver100, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { viewModel.refreshStorageInfo() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh storage info", tint = Silver300)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(storageInfo.path.ifBlank { "App private storage" }, color = Silver400, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                ArayProgress(value = storageInfo.usedPercent, max = 100f, useGold = storageInfo.warning || storageInfo.critical)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${formatBytes(storageInfo.freeBytes)} free", color = Silver200, style = MaterialTheme.typography.bodySmall)
                    Text("of ${formatBytes(storageInfo.totalBytes)}", color = Silver500, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
                ArayButton(
                    text = if (settings.backupFolderLabel != null) "Backup: ${settings.backupFolderLabel}" else "Choose SAF Backup Folder",
                    icon = Icons.Default.FolderOpen,
                    variant = ArayButtonVariant.SILVER,
                    onClick = onPickBackupFolder,
                    modifier = Modifier.fillMaxWidth().testTag("settings_backup_folder_button")
                )
            }
        }

        // Photo Booth Settings
        item {
            Text("PHOTO BOOTH SETTINGS", color = Gold300, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
        }
        item {
            ArayCard {
                Text("Camera Source", color = Silver100, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "builtin" to "Built-in",
                        "ptp_dslr" to "Sony / Auto USB",
                        "canon_ptp" to "Canon EOS",
                        "nikon_ptp" to "Nikon DSLR / Z",
                        "generic_ptp" to "PTP Lainnya",
                        "sony_wifi" to "Sony WiFi",
                        "uvc_capture_card" to "USB Capture Card"
                    ).forEach { (key, label) ->
                        val active = settings.cameraSource == key
                        Surface(
                            onClick = { viewModel.updateSettings { it.copy(cameraSource = key) } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) PurpleHaze500 else SurfaceElevated,
                            modifier = Modifier.height(48.dp).testTag("settings_camera_source_$key")
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(label, color = if (active) Color.White else Silver300, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                val isUsbPtpSource = settings.cameraSource in setOf("ptp_dslr", "canon_ptp", "nikon_ptp", "generic_ptp")
                val cameraBrandName = when (settings.cameraSource) {
                    "canon_ptp" -> "Canon EOS"
                    "nikon_ptp" -> "Nikon"
                    "generic_ptp" -> "PTP DSLR"
                    "sony_wifi" -> "Sony WiFi"
                    else -> "Sony A7"
                }
                val cameraSetupTip = when (settings.cameraSource) {
                    "canon_ptp" -> "Canon EOS Setup: Matikan Wi-Fi kamera, set dial ke M/Av/Tv/P, pasang kartu SD (format JPEG), lalu hubungkan kabel data USB OTG."
                    "nikon_ptp" -> "Nikon Setup: Pasang kartu SD (format JPEG), set dial ke M/A/S/P, tutup aplikasi galeri/MTP lain, lalu hubungkan kabel data USB OTG."
                    "generic_ptp" -> "PTP Umum (Fuji/Panasonic/Olympus/Pentax): Set USB ke PC Tether / PTP. Capture foto aktif; untuk Live View gunakan USB Capture Card."
                    "sony_wifi" -> "Sony A7 Wi-Fi Setup: Enable Send to Smartphone / Smart Remote Embedded, connect phone to DIRECT-... hotspot."
                    else -> "Sony A7 / Auto USB: Untuk Sony set USB Connection → PC Remote & USB LUN → Single. Canon & Nikon juga otomatis terdeteksi."
                }
                if (settings.cameraSource == "uvc_capture_card" || isUsbPtpSource) {
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Detected USB Cameras (${usbCameras.size})", color = Silver300, style = MaterialTheme.typography.bodySmall)
                        ArayButton(
                            text = "Scan USB",
                            icon = Icons.Default.Usb,
                            variant = ArayButtonVariant.GHOST,
                            onClick = { viewModel.refreshUsbCameras() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    if (usbCameras.isEmpty()) {
                        Text(
                            "No UVC/PTP USB device detected. $cameraSetupTip",
                            color = Silver500,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        usbCameras.forEach { cam ->
                            Surface(
                                onClick = {
                                    viewModel.updateSettings { it.copy(cameraDeviceId = cam.id) }
                                    if (cam.isPtp) viewModel.connectSonyCamera(cam.id)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (settings.cameraDeviceId == cam.id) PurpleHaze500.copy(alpha = 0.25f) else SurfaceElevated,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cam.label, color = Silver100, style = MaterialTheme.typography.labelLarge)
                                        Text("${cam.vendorName} · ${if (cam.isPtp) "PTP/MTP" else "UVC"}", color = Silver400, style = MaterialTheme.typography.bodySmall)
                                    }
                                    ArayBadge(text = if (cam.isPtp) "PTP" else "UVC", variant = ArayBadgeVariant.GOLD)
                                }
                            }
                        }
                    }
                }

                if (isUsbPtpSource || settings.cameraSource == "sony_wifi") {
                    val isWifiMode = settings.cameraSource == "sony_wifi"
                    Spacer(Modifier.height(10.dp))
                    val statusText = when (val st = sonyState) {
                        is SonyConnectionState.Connected -> buildString {
                            append("Connected: ${st.deviceName} (v${st.protocolVersion}")
                            if (st.resolutionLabel.isNotBlank()) append(", ${st.resolutionLabel}")
                            if (st.fps > 0) append(", ${st.fps} FPS")
                            append(")")
                        }
                        is SonyConnectionState.Connecting -> "${st.deviceName}: ${st.step}"
                        is SonyConnectionState.RequestingPermission -> "Waiting for USB permission for ${st.deviceName}..."
                        is SonyConnectionState.Error -> "Error: ${st.message}"
                        is SonyConnectionState.Disconnected -> "Disconnected"
                    }
                    val statusColor = when (sonyState) {
                        is SonyConnectionState.Connected -> com.example.ui.theme.StatusSuccess
                        is SonyConnectionState.Error -> com.example.ui.theme.StatusDanger
                        is SonyConnectionState.Connecting, is SonyConnectionState.RequestingPermission -> Gold300
                        else -> Silver400
                    }
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(statusText, color = statusColor, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            val connectedState = sonyState as? SonyConnectionState.Connected
                            if (connectedState != null && connectedState.liveViewHint.isNotBlank()) {
                                Text(connectedState.liveViewHint, color = Silver300, style = MaterialTheme.typography.bodySmall)
                            }
                            if (isWifiMode) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedTextField(
                                        value = wifiHostInput,
                                        onValueChange = { wifiHostInput = it },
                                        label = { Text("Sony Host") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Gold400,
                                            focusedTextColor = Silver100,
                                            unfocusedTextColor = Silver200
                                        ),
                                        modifier = Modifier.weight(1.7f).testTag("settings_sony_wifi_host")
                                    )
                                    OutlinedTextField(
                                        value = wifiPortInput,
                                        onValueChange = { wifiPortInput = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Port") },
                                        singleLine = true,
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Gold400,
                                            focusedTextColor = Silver100,
                                            unfocusedTextColor = Silver200
                                        ),
                                        modifier = Modifier.weight(0.9f).testTag("settings_sony_wifi_port")
                                    )
                                }
                            }
                            Text(
                                cameraSetupTip,
                                color = Silver500,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                ArayButton(
                                    text = if (sonyState is SonyConnectionState.Connected) "Reconnect" else if (isWifiMode) "Connect WiFi" else "Connect $cameraBrandName",
                                    icon = if (isWifiMode) Icons.Default.Wifi else Icons.Default.Usb,
                                    variant = ArayButtonVariant.GOLD,
                                    onClick = {
                                        if (isWifiMode) {
                                            val parsedPort = wifiPortInput.toIntOrNull()?.coerceIn(1, 65535) ?: 8080
                                            viewModel.connectSonyWifi(wifiHostInput, parsedPort)
                                        } else {
                                            viewModel.connectSonyCamera(settings.cameraDeviceId)
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("settings_sony_connect_button")
                                )
                                if (sonyState is SonyConnectionState.Connected) {
                                    ArayButton(
                                        text = "Disconnect",
                                        variant = ArayButtonVariant.GHOST,
                                        onClick = { viewModel.disconnectSonyCamera() },
                                        modifier = Modifier.testTag("settings_sony_disconnect_button")
                                    )
                                }
                            }
                            if (sonyState is SonyConnectionState.Connected) {
                                ArayButton(
                                    text = "Retry Live View",
                                    icon = Icons.Default.Refresh,
                                    variant = ArayButtonVariant.SILVER,
                                    onClick = { viewModel.restartSonyLiveView() },
                                    modifier = Modifier.fillMaxWidth().testTag("settings_sony_retry_liveview_button")
                                )
                            }
                            Surface(
                                onClick = { showSonyLogs = !showSonyLogs },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.05f),
                                modifier = Modifier.fillMaxWidth().testTag("settings_sony_logs_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.BugReport, contentDescription = null, tint = Silver300, modifier = Modifier.size(16.dp))
                                        Text("Diagnostic Logs (${sonyLogs.size})", color = Silver200, style = MaterialTheme.typography.labelMedium)
                                    }
                                    Icon(
                                        if (showSonyLogs) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (showSonyLogs) "Collapse logs" else "Expand logs",
                                        tint = Silver300
                                    )
                                }
                            }
                            if (showSonyLogs) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (sonyLogs.isEmpty()) {
                                        Text("No camera logs yet. Tap Connect to begin diagnostics.", color = Silver500, style = MaterialTheme.typography.bodySmall)
                                    } else {
                                        sonyLogs.take(20).forEach { line ->
                                            Text(line, color = Silver300, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                AraySettingRow(icon = Icons.Default.CameraAlt, label = "Camera Facing", hint = if (settings.cameraFacing == "user") "Front camera" else "Rear camera") {
                    Surface(
                        onClick = {
                            val next = if (settings.cameraFacing == "user") "environment" else "user"
                            viewModel.updateSettings { it.copy(cameraFacing = next) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(if (settings.cameraFacing == "user") "Front" else "Rear", color = Silver100, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                AraySettingRow(icon = Icons.Default.Flip, label = "Mirror Preview & Capture", hint = "Flip front camera horizontally") {
                    AraySwitch(
                        checked = settings.cameraMirror,
                        onCheckedChange = { m -> viewModel.updateSettings { it.copy(cameraMirror = m) } }
                    )
                }

                AraySettingRow(
                    icon = Icons.Default.HighQuality,
                    label = "Photo Quality",
                    hint = "${activeQuality.estPerPhoto} · 5,000 guests ≈ $guest5000Est"
                ) {
                    Box {
                        Surface(
                            onClick = { showQualityMenu = true },
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(settings.photoQuality.replaceFirstChar { it.uppercase() }, color = Gold300, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                            QualityPreset.ALL.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.label) },
                                    onClick = {
                                        viewModel.updateSettings { it.copy(photoQuality = preset.key) }
                                        showQualityMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Stacked layout so 1,2,3,4,6 buttons never squeeze the label vertically
                val activeTemplate = remember(settings.selectedTemplateId) {
                    ArayTemplates.findById(settings.selectedTemplateId)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PurpleHaze500.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                tint = PurpleHaze300,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Default Shot Count", color = Silver100, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${settings.boothShotCount} photos per strip" +
                                    (activeTemplate?.let { " · ${it.name}" } ?: ""),
                                color = Silver500,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 2, 3, 4, 6).forEach { count ->
                            val active = settings.boothShotCount == count
                            Surface(
                                onClick = {
                                    val matchingTemplateId = when (count) {
                                        1 -> "single-photo"
                                        2 -> "duo-vertical"
                                        3 -> "silver-triple"
                                        4 -> "classic-strip-4"
                                        6 -> "six-grid"
                                        else -> settings.selectedTemplateId
                                    }
                                    viewModel.updateSettings {
                                        it.copy(
                                            boothShotCount = count,
                                            selectedTemplateId = matchingTemplateId
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) PurpleHaze500 else SurfaceElevated,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_shot_count_$count")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        "$count",
                                        color = if (active) Color.White else Silver300,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Stacked Photo Aspect Ratio selector so every ratio is directly visible & tappable
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PurpleHaze500.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AspectRatio,
                                contentDescription = null,
                                tint = PurpleHaze300,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Photo Aspect Ratio", color = Silver100, style = MaterialTheme.typography.titleMedium)
                            Text("Active: ${settings.aspectRatio} (live preview & output)", color = Silver500, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("9:16", "1:1", "4:3", "16:9").forEach { ratio ->
                            val active = settings.aspectRatio == ratio
                            Surface(
                                onClick = { viewModel.updateSettings { it.copy(aspectRatio = ratio) } },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) PurpleHaze500 else SurfaceElevated,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_photo_ratio_${ratio.replace(":", "x")}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        ratio,
                                        color = if (active) Color.White else Silver300,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // Photo Fit Mode (Fit vs Fill) for template slots
                AraySettingRow(
                    icon = Icons.Default.AspectRatio,
                    label = "Photo Fit Mode",
                    hint = if (settings.photoFitMode == "fill") "Template slot: crop to fill" else "Template slot: fit entire photo"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("fit" to "Fit", "fill" to "Fill").forEach { (key, label) ->
                            val active = settings.photoFitMode == key
                            Surface(
                                onClick = { viewModel.updateSettings { it.copy(photoFitMode = key) } },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) PurpleHaze500 else SurfaceElevated,
                                modifier = Modifier.height(48.dp).testTag("settings_photo_fit_$key")
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                    Text(label, color = if (active) Color.White else Silver300, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                AraySettingRow(icon = Icons.Default.AutoAwesome, label = "Photo Filter Effect") {
                    Box {
                        Surface(
                            onClick = { showFilterMenu = true },
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            modifier = Modifier.height(48.dp).widthIn(min = 84.dp, max = 148.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    ArayFilters.findById(settings.cameraEffect).name,
                                    color = Silver100,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        DropdownMenu(expanded = showFilterMenu, onDismissRequest = { showFilterMenu = false }) {
                            ArayFilters.ALL.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text(f.name) },
                                    onClick = {
                                        viewModel.updateSettings { it.copy(cameraEffect = f.id) }
                                        showFilterMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                AraySettingRow(icon = Icons.Default.Print, label = "Auto-Print After Capture", hint = "Send composite directly to Android Print") {
                    AraySwitch(
                        checked = settings.autoPrint,
                        onCheckedChange = { a -> viewModel.updateSettings { it.copy(autoPrint = a) } }
                    )
                }
            }
        }

        // Video Booth Settings
        item {
            Text("VIDEO BOOTH SETTINGS", color = Gold300, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
        }
        item {
            ArayCard {
                val activeVid = ArayVideoTemplates.findById(settings.videoTemplate)
                AraySettingRow(
                    icon = Icons.Default.Videocam,
                    label = "Video Template",
                    hint = "${activeVid.duration}s · ${activeVid.description}"
                ) {
                    Box {
                        Surface(
                            onClick = { showVideoTemplateMenu = true },
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            modifier = Modifier.height(48.dp).widthIn(min = 84.dp, max = 148.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    activeVid.name,
                                    color = Gold300,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        DropdownMenu(expanded = showVideoTemplateMenu, onDismissRequest = { showVideoTemplateMenu = false }) {
                            ArayVideoTemplates.ALL.forEach { tpl ->
                                DropdownMenuItem(
                                    text = { Text("${tpl.name} (${tpl.duration}s)") },
                                    onClick = {
                                        viewModel.updateSettings { it.copy(videoTemplate = tpl.id) }
                                        showVideoTemplateMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Stacked Video Aspect Ratio selector
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PurpleHaze500.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AspectRatio,
                                contentDescription = null,
                                tint = PurpleHaze300,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Video Aspect Ratio", color = Silver100, style = MaterialTheme.typography.titleMedium)
                            Text("Active: ${settings.aspectRatioVideo}", color = Silver500, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("9:16", "1:1", "4:3", "16:9").forEach { ratio ->
                            val active = settings.aspectRatioVideo == ratio
                            Surface(
                                onClick = { viewModel.updateSettings { it.copy(aspectRatioVideo = ratio) } },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) PurpleHaze500 else SurfaceElevated,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_video_ratio_${ratio.replace(":", "x")}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        ratio,
                                        color = if (active) Color.White else Silver300,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                AraySettingRow(icon = Icons.Default.AutoAwesome, label = "Video Filter Effect") {
                    Box {
                        Surface(
                            onClick = { showVideoFilterMenu = true },
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated,
                            modifier = Modifier.height(48.dp).widthIn(min = 84.dp, max = 148.dp)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    ArayFilters.findById(settings.cameraEffectVideo).name,
                                    color = Silver100,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        DropdownMenu(expanded = showVideoFilterMenu, onDismissRequest = { showVideoFilterMenu = false }) {
                            ArayFilters.ALL.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text(f.name) },
                                    onClick = {
                                        viewModel.updateSettings { it.copy(cameraEffectVideo = f.id) }
                                        showVideoFilterMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Shared Settings
        item {
            Text("SHARED BOOTH SETTINGS", color = Gold300, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
        }
        item {
            ArayCard {
                Text("Booth Mode", color = Silver100, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("combined" to "Combined", "photo" to "Photo Only", "video" to "Video Only").forEach { (key, label) ->
                        val active = settings.boothMode == key
                        Surface(
                            onClick = { viewModel.updateSettings { it.copy(boothMode = key) } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) PurpleHaze500 else SurfaceElevated,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, color = if (active) Color.White else Silver300, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                AraySettingRow(
                    icon = Icons.Default.Timer,
                    label = "Countdown Timer",
                    hint = if (settings.boothCountdownSeconds > 0) "${settings.boothCountdownSeconds}s before shutter" else "Instant capture (no countdown)"
                ) {
                    val opts = listOf(0, 3, 5, 7, 10)
                    Surface(
                        onClick = {
                            val next = opts[(opts.indexOf(settings.boothCountdownSeconds).coerceAtLeast(0) + 1) % opts.size]
                            viewModel.updateSettings { it.copy(boothCountdownSeconds = next) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.height(48.dp).testTag("settings_countdown_button")
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (settings.boothCountdownSeconds > 0) "${settings.boothCountdownSeconds}s" else "Off",
                                color = Gold300,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                AraySettingRow(icon = Icons.Default.PanTool, label = "Palm Trigger", hint = "Show open palm, then lower hand to start (MediaPipe)") {
                    AraySwitch(
                        checked = settings.palmTrigger,
                        onCheckedChange = { p -> viewModel.updateSettings { it.copy(palmTrigger = p) } }
                    )
                }
                if (settings.palmTrigger) {
                    Slider(
                        value = palmSensitivityDraft,
                        onValueChange = { palmSensitivityDraft = it },
                        onValueChangeFinished = {
                            val finalValue = palmSensitivityDraft
                            viewModel.updateSettings { it.copy(palmTriggerSensitivity = finalValue) }
                        },
                        valueRange = 0.2f..1f,
                        colors = SliderDefaults.colors(thumbColor = Gold400, activeTrackColor = PurpleHaze500)
                    )
                    Text(
                        text = "Sensitivity: ${(palmSensitivityDraft * 100).toInt()}% (higher = easier trigger)",
                        color = Silver400,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                AraySettingRow(icon = Icons.Default.ShutterSpeed, label = "Hardware Shutter Detection", hint = "External trigger settings") {
                    AraySwitch(
                        checked = settings.hardwareShutter,
                        onCheckedChange = { h -> viewModel.updateSettings { it.copy(hardwareShutter = h) } }
                    )
                }
                if (settings.hardwareShutter) {
                    AraySettingRow(icon = Icons.Default.Timer, label = "Instant Capture (No Countdown)") {
                        AraySwitch(
                            checked = settings.hardwareShutterNoCountdown,
                            onCheckedChange = { n -> viewModel.updateSettings { it.copy(hardwareShutterNoCountdown = n) } }
                        )
                    }
                    Surface(
                        color = StatusInfo.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Text(
                            "DSLR Tip: Pair a USB capture card or Bluetooth shutter button for snappy hands-free event shoots.",
                            color = Silver200,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = kioskPasswordInput,
                    onValueChange = { pw ->
                        kioskPasswordInput = pw
                        viewModel.updateSettings { it.copy(boothFullscreenPassword = pw) }
                    },
                    label = { Text("Kiosk Exit Password") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Gold400,
                        focusedTextColor = Silver100,
                        unfocusedTextColor = Silver200
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("settings_kiosk_password")
                )

                Spacer(Modifier.height(8.dp))
                AraySettingRow(icon = Icons.Default.QrCode2, label = "Show Share QR Code", hint = "Guests scan QR after capture") {
                    AraySwitch(
                        checked = settings.shareQrEnabled,
                        onCheckedChange = { q -> viewModel.updateSettings { it.copy(shareQrEnabled = q) } }
                    )
                }
                if (settings.shareQrEnabled) {
                    OutlinedTextField(
                        value = qrLinkInput,
                        onValueChange = { link ->
                            qrLinkInput = link
                            viewModel.updateSettings { it.copy(shareQrLink = link) }
                        },
                        label = { Text("Share QR Gallery URL") },
                        placeholder = { Text("https://drive.google.com/...") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Gold400,
                            focusedTextColor = Silver100,
                            unfocusedTextColor = Silver200
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("settings_qr_link_input")
                    )
                }

                AraySettingRow(icon = Icons.Default.Print, label = "Show Print Button in Booth") {
                    AraySwitch(
                        checked = settings.showPrintButton,
                        onCheckedChange = { b -> viewModel.updateSettings { it.copy(showPrintButton = b) } }
                    )
                }
                AraySettingRow(icon = Icons.Default.Share, label = "Show Share Button in Booth") {
                    AraySwitch(
                        checked = settings.showShareButton,
                        onCheckedChange = { b -> viewModel.updateSettings { it.copy(showShareButton = b) } }
                    )
                }
            }
        }

        // Google Drive / Kiosk Mode
        item {
            ArayCard {
                AraySettingRow(
                    icon = Icons.Default.CloudDone,
                    label = "Google Drive / Backup Folder",
                    hint = settings.backupFolderLabel ?: "Not connected"
                ) {
                    ArayButton(
                        text = if (settings.googleDriveConnected) "Change" else "Connect",
                        variant = ArayButtonVariant.SILVER,
                        onClick = onPickBackupFolder,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                AraySettingRow(
                    icon = Icons.Default.Lock,
                    label = "Kiosk Mode",
                    hint = "Locks navigation to Booth. Unlock using the lock icon & password.",
                    danger = true
                ) {
                    AraySwitch(
                        checked = settings.kioskMode,
                        onCheckedChange = { k -> viewModel.updateSettings { it.copy(kioskMode = k) } }
                    )
                }
                if (settings.kioskMode) {
                    Text(
                        "To exit kiosk mode, tap the gold lock icon inside Booth and enter password \"${settings.boothFullscreenPassword.ifBlank { "aray" }}\".",
                        color = StatusWarning,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
