package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AraySettings
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
import com.example.ui.components.ArayLogo
import com.example.ui.components.ArayLogoSize
import com.example.ui.theme.Gold400
import com.example.ui.theme.Gold500
import com.example.ui.theme.PurpleHaze100
import com.example.ui.theme.PurpleHaze500
import com.example.ui.theme.PurpleHaze900
import com.example.ui.theme.PurpleHaze950
import com.example.ui.theme.Silver200
import com.example.ui.theme.Silver300
import com.example.ui.theme.Silver400
import com.example.ui.theme.Silver500
import com.example.ui.theme.Silver600
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceBase

@Composable
fun FirstRunScreen(
    settings: AraySettings,
    onPickBackupFolder: () -> Unit,
    onFinish: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    val steps = listOf(
        Triple("Welcome", Icons.Default.Celebration, false),
        Triple("Storage", Icons.Default.Folder, false),
        Triple("Camera", Icons.Default.CameraAlt, false),
        Triple("Printer", Icons.Default.Print, false),
        Triple("Drive", Icons.Default.Cloud, true),
        Triple("Finish", Icons.Default.Check, false)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(PurpleHaze950, SurfaceBase, PurpleHaze900.copy(alpha = 0.65f)))
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArayLogo(size = ArayLogoSize.LG)
            Spacer(Modifier.height(22.dp))

            // Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.forEachIndexed { idx, (label, icon, _) ->
                    val isActive = step == idx
                    val isDone = step > idx
                    val color = when {
                        isActive -> PurpleHaze100
                        isDone -> StatusSuccess
                        else -> Silver500
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isActive -> PurpleHaze500.copy(alpha = 0.35f)
                                        isDone -> StatusSuccess.copy(alpha = 0.16f)
                                        else -> Silver300.copy(alpha = 0.08f)
                                    }
                                )
                                .border(
                                    1.dp,
                                    when {
                                        isActive -> PurpleHaze500
                                        isDone -> StatusSuccess.copy(alpha = 0.5f)
                                        else -> Silver300.copy(alpha = 0.14f)
                                    },
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, label, tint = color, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(label, color = color, fontSize = 10.sp)
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            ArayCard(modifier = Modifier.fillMaxWidth()) {
                AnimatedContent(targetState = step, label = "first_run_step") { current ->
                    when (current) {
                        0 -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            ArayGradientTitle("Welcome to ARAY", fontSize = 26.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Are you Ready? and....Yapping!",
                                color = Silver300,
                                fontStyle = FontStyle.Italic,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "ARAY is your premium photo booth companion. Capture memories, apply signature filters, print instantly, and sync to Google Drive — all while keeping every file safely on your device first.",
                                color = Silver400,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ArayBadge("Local-first", ArayBadgeVariant.PURPLE)
                                ArayBadge("Premium", ArayBadgeVariant.GOLD)
                                ArayBadge("Event-ready", ArayBadgeVariant.SILVER)
                            }
                        }

                        1 -> Column {
                            Text("Where should ARAY save your memories?", style = MaterialTheme.typography.headlineMedium, color = Silver200)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Every capture saves locally first inside organized event folders.",
                                color = Silver400,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PurpleHaze950.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, PurpleHaze500.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("CURRENT STORAGE PATH", color = Silver500, style = MaterialTheme.typography.labelSmall)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        settings.storagePath.ifBlank { "App Storage/ARAY" },
                                        color = PurpleHaze100,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Creates Events/, Templates/, Backgrounds/, and Exports/ subfolders automatically.",
                                color = Silver500,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        2 -> Column {
                            Text("Connect a camera", style = MaterialTheme.typography.headlineMedium, color = Silver200)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "ARAY uses CameraX for fast built-in front/back preview & capture, and supports scanning USB Capture Cards or Direct USB DSLRs in Settings.",
                                color = Silver400,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = StatusSuccess.copy(alpha = 0.1f),
                                border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(StatusSuccess))
                                    Text("Device Camera Ready", color = StatusSuccess, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }

                        3 -> Column {
                            Text("Configure your printer", style = MaterialTheme.typography.headlineMedium, color = Silver200)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Print directly from Android Print Service to Wi-Fi, Bluetooth, or USB printers. Configure paper size, copies, and color later in Printer.",
                                color = Silver400,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PurpleHaze950.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, PurpleHaze500.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Auto-print can be toggled in Settings. If a printer disconnects, every capture remains safely saved locally.",
                                    color = Silver300,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        4 -> Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Connect Google Drive", style = MaterialTheme.typography.headlineMedium, color = Silver200)
                                ArayBadge("Optional", ArayBadgeVariant.GOLD)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Choose a Google Drive or cloud backup folder via Android Storage Access Framework (SAF). Every photo saves locally first, then backs up automatically.",
                                color = Silver400,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(14.dp))
                            ArayButton(
                                text = if (settings.googleDriveConnected) "Backup Folder Connected" else "Choose Backup Folder",
                                variant = if (settings.googleDriveConnected) ArayButtonVariant.SILVER else ArayButtonVariant.PRIMARY,
                                icon = Icons.Default.Cloud,
                                onClick = onPickBackupFolder
                            )
                        }

                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Gold400, Gold500))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Check, null, tint = PurpleHaze950, modifier = Modifier.size(36.dp))
                            }
                            Spacer(Modifier.height(16.dp))
                            ArayGradientTitle("You're all set!", fontSize = 26.sp)
                            Spacer(Modifier.height(6.dp))
                            Text("Time to make your first memory.", color = Silver300, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text("\"Ready? Smile!\"", color = Silver500, fontStyle = FontStyle.Italic)
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArayButton(
                    text = "Back",
                    variant = ArayButtonVariant.GHOST,
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    enabled = step > 0,
                    onClick = { step = (step - 1).coerceAtLeast(0) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (step < steps.lastIndex) {
                        if (steps[step].third) {
                            ArayButton(
                                text = "Skip",
                                variant = ArayButtonVariant.GHOST,
                                onClick = { step++ }
                            )
                        }
                        ArayButton(
                            text = "Continue",
                            variant = ArayButtonVariant.GOLD,
                            icon = Icons.AutoMirrored.Filled.ArrowForward,
                            onClick = { step++ },
                            modifier = Modifier.testTag("firstrun_continue_button")
                        )
                    } else {
                        ArayButton(
                            text = "Let's Yap!",
                            variant = ArayButtonVariant.GOLD,
                            icon = Icons.Default.Celebration,
                            onClick = onFinish,
                            modifier = Modifier.testTag("firstrun_finish_button")
                        )
                    }
                }
            }

            if (step == 0) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Skip wizard — use defaults (quick setup)",
                    color = Silver500,
                    style = MaterialTheme.typography.labelSmall,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .clickable { onFinish() }
                        .padding(12.dp)
                        .testTag("firstrun_skip_all")
                )
            }
        }
    }
}
