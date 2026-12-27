package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.EventEntity
import com.example.data.model.AraySettings
import com.example.data.model.StorageInfo
import com.example.data.model.SyncQueueSummary
import com.example.data.model.formatBytes
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
import com.example.ui.components.ArayLogo
import com.example.ui.components.ArayLogoSize
import com.example.ui.components.ArayProgress
import com.example.ui.navigation.ArayDestination
import com.example.ui.theme.Gold300
import com.example.ui.theme.Gold400
import com.example.ui.theme.PurpleHaze100
import com.example.ui.theme.PurpleHaze200
import com.example.ui.theme.PurpleHaze300
import com.example.ui.theme.PurpleHaze500
import com.example.ui.theme.PurpleHaze700
import com.example.ui.theme.Silver100
import com.example.ui.theme.Silver200
import com.example.ui.theme.Silver300
import com.example.ui.theme.Silver400
import com.example.ui.theme.Silver500
import com.example.ui.theme.Silver600
import com.example.ui.theme.StatusDanger

@Composable
fun DashboardScreen(
    settings: AraySettings,
    events: List<EventEntity>,
    activeEvent: EventEntity?,
    syncStats: SyncQueueSummary,
    printedCount: Int,
    storageInfo: StorageInfo,
    recoveryNotice: String? = null,
    onDismissRecovery: () -> Unit = {},
    onNavigate: (ArayDestination) -> Unit,
    onSelectEventAndOpenBooth: (String) -> Unit
) {
    val hasPerEventDrive = events.any { !it.driveSafTreeUri.isNullOrBlank() }
    val cloudConnected = settings.googleDriveConnected || hasPerEventDrive

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 1040.dp),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!recoveryNotice.isNullOrBlank()) {
            item {
                ArayCard(
                    backgroundColor = PurpleHaze500.copy(alpha = 0.2f),
                    borderColor = Gold400.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_recovery_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.HealthAndSafety, contentDescription = "Status pemulihan", tint = Gold300, modifier = Modifier.size(20.dp))
                        Text(
                            text = recoveryNotice,
                            color = Silver100,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissRecovery) {
                            Icon(Icons.Default.Close, contentDescription = "Tutup pemberitahuan", tint = Silver300)
                        }
                    }
                }
            }
        }
        // Hero Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    ArayGradientTitle("Dashboard", fontSize = 30.sp)
                    Spacer(Modifier.height(2.dp))
                    Row {
                        Text("Welcome back. ", color = Silver400, style = MaterialTheme.typography.bodyMedium)
                        Text("Are you ready?", color = PurpleHaze300, fontStyle = FontStyle.Italic, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ArayButton(
                        text = "New Event",
                        variant = ArayButtonVariant.SILVER,
                        icon = Icons.Default.Add,
                        onClick = { onNavigate(ArayDestination.EVENTS) },
                        modifier = Modifier.weight(1f).testTag("dashboard_new_event")
                    )
                    ArayButton(
                        text = "Start Booth",
                        variant = ArayButtonVariant.GOLD,
                        icon = Icons.Default.CameraAlt,
                        onClick = { onNavigate(ArayDestination.BOOTH) },
                        modifier = Modifier.weight(1f).testTag("dashboard_start_booth")
                    )
                }
            }
        }

        // Stat Cards Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        title = "Active Event",
                        value = activeEvent?.name ?: "No event yet",
                        subtitle = activeEvent?.code ?: "Create one in Events",
                        icon = Icons.Default.CalendarMonth,
                        tint = PurpleHaze200,
                        bgColors = listOf(PurpleHaze500.copy(alpha = 0.24f), PurpleHaze700.copy(alpha = 0.12f)),
                        onClick = { onNavigate(ArayDestination.EVENTS) },
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Memories",
                        value = syncStats.total.toString(),
                        subtitle = "Total captures",
                        icon = Icons.Default.Collections,
                        tint = Gold300,
                        bgColors = listOf(Gold400.copy(alpha = 0.20f), Gold400.copy(alpha = 0.06f)),
                        onClick = { onNavigate(ArayDestination.GALLERY) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard(
                        title = "Prints",
                        value = printedCount.toString(),
                        subtitle = "Sent to printer",
                        icon = Icons.Default.TrendingUp,
                        tint = Silver200,
                        bgColors = listOf(Silver300.copy(alpha = 0.14f), Silver300.copy(alpha = 0.05f)),
                        onClick = { onNavigate(ArayDestination.PRINTER) },
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Cloud",
                        value = if (cloudConnected) "Connected" else "Local-only",
                        subtitle = when {
                            cloudConnected && syncStats.pending > 0 -> "${syncStats.synced}/${syncStats.total} · ${syncStats.pending} antre"
                            cloudConnected -> "${syncStats.synced}/${syncStats.total} synced"
                            else -> "Not connected"
                        },
                        icon = Icons.Default.Cloud,
                        tint = if (cloudConnected) Gold300 else Silver200,
                        bgColors = if (cloudConnected) {
                            listOf(Gold400.copy(alpha = 0.18f), Gold400.copy(alpha = 0.06f))
                        } else {
                            listOf(Silver300.copy(alpha = 0.14f), Silver300.copy(alpha = 0.05f))
                        },
                        onClick = { onNavigate(ArayDestination.SYNC) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Local Storage Card
        item {
            ArayCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Storage, null, tint = PurpleHaze300, modifier = Modifier.size(18.dp))
                            Text("Local Storage", style = MaterialTheme.typography.titleLarge, color = Silver100)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            storageInfo.path.ifBlank { settings.storagePath },
                            color = Silver500,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    ArayBadge(
                        text = when {
                            storageInfo.critical -> "Critical"
                            storageInfo.warning -> "Warning"
                            else -> "Healthy"
                        },
                        variant = when {
                            storageInfo.critical -> ArayBadgeVariant.DANGER
                            storageInfo.warning -> ArayBadgeVariant.WARNING
                            else -> ArayBadgeVariant.SUCCESS
                        }
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StorageMetric("TOTAL", formatBytes(storageInfo.totalBytes), Silver100)
                    StorageMetric("USED", formatBytes(storageInfo.usedBytes), PurpleHaze200)
                    StorageMetric("FREE", formatBytes(storageInfo.freeBytes), Gold300)
                }
                Spacer(Modifier.height(14.dp))
                ArayProgress(value = storageInfo.usedPercent, useGold = storageInfo.critical, showLabel = true)
                if (storageInfo.critical) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "ARAY needs a little more space before we make another memory.",
                        color = StatusDanger,
                        style = MaterialTheme.typography.labelSmall,
                        fontStyle = FontStyle.Italic
                    )
                }
            }
        }

        // Quick Actions
        item {
            ArayCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Bolt, null, tint = Gold300, modifier = Modifier.size(18.dp))
                    Text("Quick Actions", style = MaterialTheme.typography.titleLarge, color = Silver100)
                }
                Spacer(Modifier.height(10.dp))
                QuickActionRow("Open Booth", "Start capturing photos", Icons.Default.CameraAlt) {
                    onNavigate(ArayDestination.BOOTH)
                }
                QuickActionRow("Create Event", "Set up a new event", Icons.Default.Add) {
                    onNavigate(ArayDestination.EVENTS)
                }
                QuickActionRow("View Gallery", "Browse all memories", Icons.Default.Collections) {
                    onNavigate(ArayDestination.GALLERY)
                }
                QuickActionRow("Sync Center", "Check Google Drive backup", Icons.Default.Cloud) {
                    onNavigate(ArayDestination.SYNC)
                }
            }
        }

        // Recent Events
        item {
            ArayCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, null, tint = Gold300, modifier = Modifier.size(18.dp))
                        Text("Recent Events", style = MaterialTheme.typography.titleLarge, color = Silver100)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onNavigate(ArayDestination.EVENTS) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("View all", color = PurpleHaze300, style = MaterialTheme.typography.labelSmall)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = PurpleHaze300, modifier = Modifier.size(13.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (events.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ArayLogo(size = ArayLogoSize.SM, showTagline = false, alpha = 0.45f)
                        Spacer(Modifier.height(10.dp))
                        Text("No events yet. Let's make your first one!", color = Silver400, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(14.dp))
                        ArayButton(
                            text = "Create Event",
                            variant = ArayButtonVariant.PRIMARY,
                            icon = Icons.Default.Add,
                            onClick = { onNavigate(ArayDestination.EVENTS) }
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        events.take(5).forEach { event ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectEventAndOpenBooth(event.id) },
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.03f),
                                border = BorderStroke(1.dp, Silver300.copy(alpha = 0.1f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(event.code, color = PurpleHaze300, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                        ArayBadge(
                                            text = event.status,
                                            variant = if (event.status == "active") ArayBadgeVariant.SUCCESS else ArayBadgeVariant.SILVER
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(event.name, color = Silver100, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${event.client ?: "No client"} · ${event.venue ?: "No venue"}",
                                        color = Silver500,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    bgColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(bgColors))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title.uppercase(), color = Silver400, style = MaterialTheme.typography.labelSmall)
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(value, color = Silver100, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = Silver500, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StorageMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, color = Silver500, style = MaterialTheme.typography.labelSmall)
        Text(value, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun QuickActionRow(label: String, hint: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(PurpleHaze500.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = PurpleHaze200, modifier = Modifier.size(18.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Silver100, style = MaterialTheme.typography.titleMedium)
            Text(hint, color = Silver500, style = MaterialTheme.typography.labelSmall)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Silver600, modifier = Modifier.size(15.dp))
    }
}
