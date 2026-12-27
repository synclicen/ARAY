package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AraySettings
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
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.ArayViewModel

@Composable
fun SyncCenterScreen(
    viewModel: ArayViewModel,
    settings: AraySettings,
    onPickBackupFolder: () -> Unit
) {
    val stats by viewModel.syncStats.collectAsStateWithLifecycle()
    val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()
    val syncBusy by viewModel.syncBusy.collectAsStateWithLifecycle()
    val syncPaused by viewModel.syncPaused.collectAsStateWithLifecycle()

    val syncProgress = if (stats.total > 0) (stats.synced.toFloat() / stats.total.toFloat()) * 100f else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp)
    ) {
        item {
            ArayGradientTitle(text = "Sync Center")
            Text("Local-first storage with optional SAF backup folder", color = Silver400, style = MaterialTheme.typography.bodySmall)
        }

        // Result banner
        item {
            AnimatedVisibility(visible = syncMessage != null) {
                ArayCard(
                    backgroundColor = PurpleHaze500.copy(alpha = 0.2f),
                    borderColor = PurpleHaze300.copy(alpha = 0.45f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(syncMessage ?: "", color = Silver100, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { viewModel.clearSyncMessage() }) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss message", tint = Silver300)
                        }
                    }
                }
            }
        }

        // Folder connection card
        item {
            ArayCard(
                borderColor = if (settings.googleDriveConnected) StatusSuccess.copy(alpha = 0.45f) else Silver300.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        Icon(
                            if (settings.googleDriveConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = if (settings.googleDriveConnected) StatusSuccess else Silver500,
                            modifier = Modifier.size(32.dp)
                        )
                        Column {
                            Text(
                                text = if (settings.googleDriveConnected) "Backup Folder Connected" else "No Backup Folder",
                                color = Silver100,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = settings.backupFolderLabel ?: "Pick a Drive or local sync folder",
                                color = Silver400,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    ArayBadge(
                        text = if (settings.googleDriveConnected) "Ready" else "Local Only",
                        variant = if (settings.googleDriveConnected) ArayBadgeVariant.SUCCESS else ArayBadgeVariant.SILVER
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArayButton(
                        text = if (settings.googleDriveConnected) "Change Folder" else "Connect Folder",
                        icon = Icons.Default.FolderOpen,
                        variant = if (settings.googleDriveConnected) ArayButtonVariant.SILVER else ArayButtonVariant.GOLD,
                        onClick = onPickBackupFolder,
                        modifier = Modifier.weight(1f).testTag("sync_connect_folder_button")
                    )
                    if (settings.googleDriveConnected) {
                        ArayButton(
                            text = "Disconnect",
                            icon = Icons.Default.LinkOff,
                            variant = ArayButtonVariant.GHOST,
                            onClick = { viewModel.disconnectBackupFolder() },
                            modifier = Modifier.testTag("sync_disconnect_folder_button")
                        )
                    }
                }
                if (settings.googleDriveConnected) {
                    Spacer(Modifier.height(8.dp))
                    AraySettingRow(
                        icon = Icons.Default.Sync,
                        label = "Auto Backup",
                        hint = "Queue new captures automatically"
                    ) {
                        AraySwitch(
                            checked = settings.autoBackup,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(autoBackup = enabled, autoSync = enabled) }
                            }
                        )
                    }
                }
            }
        }

        // Queue Controls
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArayButton(
                    text = if (syncPaused) "Resume" else "Pause",
                    icon = if (syncPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    variant = ArayButtonVariant.SILVER,
                    onClick = { if (syncPaused) viewModel.resumeSync() else viewModel.pauseSync() },
                    modifier = Modifier.weight(1f).testTag("sync_pause_resume_button")
                )
                ArayButton(
                    text = "Sync Now",
                    icon = Icons.Default.Sync,
                    variant = ArayButtonVariant.PRIMARY,
                    loading = syncBusy,
                    enabled = !syncPaused && !syncBusy,
                    onClick = { viewModel.runSyncNow() },
                    modifier = Modifier.weight(1f).testTag("sync_now_button")
                )
                ArayButton(
                    text = "Retry",
                    icon = Icons.Default.Refresh,
                    variant = ArayButtonVariant.GHOST,
                    enabled = stats.failed > 0 && !syncBusy,
                    onClick = { viewModel.retryFailedSync() },
                    modifier = Modifier.testTag("sync_retry_failed_button")
                )
            }
        }

        // Stats Grid (5 cards)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SyncStatMiniCard("Total", stats.total.toString(), Silver200, Modifier.weight(1f))
                    SyncStatMiniCard("Synced", stats.synced.toString(), StatusSuccess, Modifier.weight(1f))
                    SyncStatMiniCard("Pending", stats.pending.toString(), StatusWarning, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SyncStatMiniCard("Failed", stats.failed.toString(), StatusDanger, Modifier.weight(1f))
                    SyncStatMiniCard("Uploading", stats.uploading.toString(), StatusInfo, Modifier.weight(1f))
                }
            }
        }

        // Progress bar
        item {
            ArayCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Backup Progress", color = Silver100, style = MaterialTheme.typography.titleMedium)
                    Text("${syncProgress.toInt()}%", color = Gold300, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                ArayProgress(value = syncProgress, max = 100f, useGold = true)
            }
        }

        // 7-step Local-First Architecture Diagram
        item {
            ArayCard {
                Text("Local-First Sync Pipeline", color = Gold300, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                val steps = listOf(
                    "Capture" to "CameraX writes JPEG or MP4 directly into app memory.",
                    "Hash" to "SHA-256 checksum guarantees file integrity.",
                    "Local Save" to "Stored safely inside /Events/ARAY_EVENT_*/",
                    "Queue" to "Room database tracks status: LOCAL_ONLY → PENDING.",
                    "Mirror" to "Safely copies to your chosen SAF backup folder.",
                    "Verify" to "Confirmed uploads flip to SYNCED automatically.",
                    "Retry" to "Failures never delete originals — tap Retry anytime."
                )
                steps.forEachIndexed { idx, (title, desc) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(PurpleHaze500.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", color = PurpleHaze300, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, color = Silver100, style = MaterialTheme.typography.labelLarge)
                            Text(desc, color = Silver400, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatMiniCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    ArayCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Text(value, color = color, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Silver400, style = MaterialTheme.typography.labelSmall)
    }
}
