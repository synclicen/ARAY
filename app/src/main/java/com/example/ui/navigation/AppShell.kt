package com.example.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.AraySettings
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayLogo
import com.example.ui.components.ArayLogoSize
import com.example.ui.theme.Gold300
import com.example.ui.theme.Gold400
import com.example.ui.theme.PurpleHaze100
import com.example.ui.theme.PurpleHaze300
import com.example.ui.theme.PurpleHaze400
import com.example.ui.theme.PurpleHaze500
import com.example.ui.theme.PurpleHaze600
import com.example.ui.theme.PurpleHaze700
import com.example.ui.theme.Silver100
import com.example.ui.theme.Silver300
import com.example.ui.theme.Silver400
import com.example.ui.theme.Silver500
import com.example.ui.theme.Silver600
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceRaised

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArayAppShell(
    current: ArayDestination,
    settings: AraySettings,
    onNavigate: (ArayDestination) -> Unit,
    onExitKiosk: () -> Unit,
    content: @Composable () -> Unit
) {
    var showKioskModal by remember { mutableStateOf(false) }
    var kioskInput by remember { mutableStateOf("") }
    var kioskError by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }

    LaunchedEffect(settings.kioskMode, current) {
        if (settings.kioskMode && current != ArayDestination.BOOTH) {
            onNavigate(ArayDestination.BOOTH)
        }
    }

    if (settings.kioskMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SurfaceBase)
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    content()
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, Silver300.copy(alpha = 0.28f), CircleShape)
                            .clickable {
                                if (settings.boothFullscreenPassword.isNotBlank()) {
                                    kioskInput = ""
                                    kioskError = false
                                    showKioskModal = true
                                } else {
                                    onExitKiosk()
                                }
                            }
                            .testTag("kiosk_exit_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Exit kiosk mode",
                            tint = Silver300,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                ArayFooterBar()
            }
        }

        if (showKioskModal) {
            Dialog(onDismissRequest = { showKioskModal = false }) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SurfaceRaised,
                    border = BorderStroke(1.dp, Silver300.copy(alpha = 0.16f))
                ) {
                    Column(modifier = Modifier.padding(22.dp)) {
                        Text("Exit Kiosk Mode", style = MaterialTheme.typography.titleLarge, color = Silver100)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Masukkan password untuk keluar dari kiosk mode.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Silver400
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            value = kioskInput,
                            onValueChange = {
                                kioskInput = it
                                kioskError = false
                            },
                            placeholder = { Text("Password") },
                            singleLine = true,
                            isError = kioskError,
                            visualTransformation = PasswordVisualTransformation(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PurpleHaze500,
                                unfocusedBorderColor = Silver300.copy(alpha = 0.2f),
                                focusedTextColor = Silver100,
                                unfocusedTextColor = Silver100
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kiosk_password_input")
                        )
                        if (kioskError) {
                            Spacer(Modifier.height(6.dp))
                            Text("Password salah", color = StatusDanger, style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ArayButton(
                                text = "Batal",
                                variant = ArayButtonVariant.GHOST,
                                onClick = { showKioskModal = false },
                                modifier = Modifier.weight(1f)
                            )
                            ArayButton(
                                text = "Keluar",
                                variant = ArayButtonVariant.GOLD,
                                onClick = {
                                    val expected = settings.boothFullscreenPassword.ifBlank { "aray" }
                                    if (kioskInput == expected) {
                                        showKioskModal = false
                                        onExitKiosk()
                                        onNavigate(ArayDestination.DASHBOARD)
                                    } else {
                                        kioskError = true
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("kiosk_confirm_exit")
                            )
                        }
                    }
                }
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceBase)
    ) {
        val isExpanded = maxWidth >= 720.dp

        if (isExpanded) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Sidebar for tablets / landscape
                Column(
                    modifier = Modifier
                        .width(230.dp)
                        .fillMaxHeight()
                        .background(SurfaceRaised.copy(alpha = 0.9f))
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .navigationBarsPadding()
                        .padding(vertical = 16.dp, horizontal = 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigate(ArayDestination.DASHBOARD) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ArayLogo(size = ArayLogoSize.SM)
                    }
                    Spacer(Modifier.height(18.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArayDestination.entries.forEach { dest ->
                            val selected = current == dest
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) PurpleHaze500.copy(alpha = 0.22f) else Color.Transparent
                                    )
                                    .border(
                                        width = if (selected) 1.dp else 0.dp,
                                        color = if (selected) PurpleHaze500.copy(alpha = 0.45f) else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onNavigate(dest) }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                                    .testTag("nav_${dest.route}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = dest.label,
                                    tint = if (selected) PurpleHaze100 else Silver400,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = dest.label,
                                    color = if (selected) PurpleHaze100 else Silver400,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
                VerticalDivider(color = Silver300.copy(alpha = 0.1f))
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ArayTopBar(
                        settings = settings,
                        showMoreButton = false,
                        onMoreClick = {}
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        content()
                    }
                    ArayFooterBar()
                }
            }
        } else {
            // Compact phone layout: TopBar + Content + Custom Bottom Bar with elevated Booth CTA
            Column(modifier = Modifier.fillMaxSize()) {
                ArayTopBar(
                    settings = settings,
                    showMoreButton = true,
                    onMoreClick = { showMoreSheet = true }
                )
                Box(modifier = Modifier.weight(1f)) {
                    content()
                }
                ArayMobileBottomBar(
                    current = current,
                    onNavigate = onNavigate
                )
            }
        }
    }

    if (showMoreSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            sheetState = sheetState,
            containerColor = SurfaceRaised,
            contentColor = Silver100
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text("More", color = Silver500, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArayDestination.SECONDARY_MOBILE.forEach { dest ->
                        val active = current == dest
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (active) PurpleHaze500.copy(alpha = 0.25f) else SurfaceElevated.copy(alpha = 0.7f)
                                )
                                .border(
                                    1.dp,
                                    if (active) PurpleHaze400.copy(alpha = 0.5f) else Silver300.copy(alpha = 0.1f),
                                    RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    showMoreSheet = false
                                    onNavigate(dest)
                                }
                                .padding(vertical = 18.dp)
                                .testTag("more_${dest.route}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = PurpleHaze300,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = dest.label,
                                color = Silver300,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun ArayTopBar(
    settings: AraySettings,
    showMoreButton: Boolean,
    onMoreClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceRaised.copy(alpha = 0.72f))
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Gold400,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Yap. Snap. Repeat.",
                    color = Silver400,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArayBadge(
                    text = if (settings.googleDriveConnected) "Drive Connected" else "Local-Only",
                    variant = if (settings.googleDriveConnected) ArayBadgeVariant.SUCCESS else ArayBadgeVariant.SILVER
                )
                if (showMoreButton) {
                    IconButton(
                        onClick = onMoreClick,
                        modifier = Modifier.testTag("more_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "More menu",
                            tint = Silver300
                        )
                    }
                } else {
                    Text("ARAY v1.0", color = Silver500, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        HorizontalDivider(color = Silver300.copy(alpha = 0.1f))
    }
}

@Composable
private fun ArayMobileBottomBar(
    current: ArayDestination,
    onNavigate: (ArayDestination) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceRaised.copy(alpha = 0.96f))
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = Silver300.copy(alpha = 0.1f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            ArayDestination.PRIMARY_MOBILE.forEach { dest ->
                val isPrimary = dest == ArayDestination.BOOTH
                val isActive = current == dest
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onNavigate(dest) }
                        .testTag("bottom_${dest.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (isPrimary) {
                        Box(
                            modifier = Modifier
                                .offset(y = (-8).dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        if (isActive) listOf(PurpleHaze400, PurpleHaze600)
                                        else listOf(PurpleHaze500, PurpleHaze700)
                                    )
                                )
                                .border(
                                    1.5.dp,
                                    if (isActive) Gold400.copy(alpha = 0.85f) else PurpleHaze300.copy(alpha = 0.4f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = if (isActive) PurpleHaze300 else Silver500,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(3.dp))
                    }
                    Text(
                        text = dest.shortLabel,
                        color = if (isActive) PurpleHaze300 else Silver500,
                        fontSize = 10.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                        modifier = if (isPrimary) Modifier.offset(y = (-6).dp) else Modifier
                    )
                }
            }
        }
    }
}

@Composable
private fun ArayFooterBar() {
    HorizontalDivider(color = Silver300.copy(alpha = 0.08f))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceRaised.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("© 2026 · Made by ", fontSize = 10.sp, color = Silver600)
        Text("Fajrianor", fontSize = 10.sp, color = Gold400, fontWeight = FontWeight.SemiBold)
        Text(" - ARAY · UIN Antasari Banjarmasin", fontSize = 10.sp, color = Silver400)
    }
}
