package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LicenseStatus
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
import com.example.ui.components.ArayLogo
import com.example.ui.components.ArayLogoSize
import com.example.ui.theme.PurpleHaze200
import com.example.ui.theme.PurpleHaze300
import com.example.ui.theme.PurpleHaze500
import com.example.ui.theme.PurpleHaze900
import com.example.ui.theme.PurpleHaze950
import com.example.ui.theme.Silver100
import com.example.ui.theme.Silver200
import com.example.ui.theme.Silver300
import com.example.ui.theme.Silver400
import com.example.ui.theme.Silver500
import com.example.ui.theme.Silver600
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceRaised
import com.example.ui.viewmodel.ArayViewModel

@Composable
fun LicenseGateScreen(
    status: LicenseStatus,
    viewModel: ArayViewModel,
    onActivated: () -> Unit
) {
    val context = LocalContext.current
    var activationCode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    var showDevMode by remember { mutableStateOf(false) }
    var devMachineId by remember { mutableStateOf("") }
    var devAdminKey by remember { mutableStateOf("") }
    var devResult by remember { mutableStateOf<String?>(null) }
    var devError by remember { mutableStateOf<String?>(null) }

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(PurpleHaze950, SurfaceBase, PurpleHaze900.copy(alpha = 0.7f)))
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ArayLogo(size = ArayLogoSize.XL)
            Spacer(Modifier.height(16.dp))
            ArayGradientTitle(text = "Aktivasi Lisensi", fontSize = 28.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Masukkan kode aktivasi untuk menggunakan ARAY",
                color = Silver400,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))

            ArayCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Shield, null, tint = Silver400, modifier = Modifier.size(14.dp))
                    Text("MACHINE ID PERANGKAT", color = Silver500, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceBase,
                        border = BorderStroke(1.dp, Silver300.copy(alpha = 0.12f))
                    ) {
                        Text(
                            text = status.machineId.ifBlank { "Generating..." },
                            color = Silver200,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PurpleHaze500.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, PurpleHaze500.copy(alpha = 0.35f))
                    ) {
                        IconButton(
                            onClick = {
                                copyToClipboard("ARAY Machine ID", status.machineId)
                                copied = true
                            },
                            modifier = Modifier.testTag("copy_machine_id")
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copy Machine ID",
                                tint = if (copied) StatusSuccess else PurpleHaze200,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Short ID: ${status.displayMachineId} · Kirim full Machine ID ke pengembang",
                    color = Silver500,
                    style = MaterialTheme.typography.labelSmall
                )

                Spacer(Modifier.height(18.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Key, null, tint = Silver400, modifier = Modifier.size(14.dp))
                    Text("KODE AKTIVASI", color = Silver500, style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = activationCode,
                    onValueChange = {
                        activationCode = it.uppercase().take(19)
                        error = null
                    },
                    placeholder = {
                        Text(
                            "XXXX-XXXX-XXXX-XXXX",
                            fontFamily = FontFamily.Monospace,
                            color = Silver600
                        )
                    },
                    singleLine = true,
                    isError = error != null,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.6.sp,
                        textAlign = TextAlign.Center
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PurpleHaze500,
                        unfocusedBorderColor = Silver300.copy(alpha = 0.2f),
                        focusedTextColor = Silver100,
                        unfocusedTextColor = Silver100
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("activation_code_input")
                )
                error?.let {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, null, tint = StatusDanger, modifier = Modifier.size(14.dp))
                        Text(it, color = StatusDanger, style = MaterialTheme.typography.labelSmall)
                    }
                }

                Spacer(Modifier.height(18.dp))
                ArayButton(
                    text = "Aktivasi",
                    variant = ArayButtonVariant.GOLD,
                    onClick = {
                        if (activationCode.isBlank()) {
                            error = "Masukkan kode aktivasi"
                            return@ArayButton
                        }
                        viewModel.activateLicense(activationCode.trim())
                            .onSuccess { if (it.isValid) onActivated() }
                            .onFailure { error = it.message ?: "Aktivasi gagal" }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("activate_license_button")
                )

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Lisensi berlaku 30 hari sejak aktivasi.\nHubungi pengembang untuk perpanjangan.",
                    color = Silver600,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showDevMode = !showDevMode }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("toggle_dev_mode"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Terminal, null, tint = Silver500, modifier = Modifier.size(15.dp))
                Text("Developer Mode", color = Silver500, style = MaterialTheme.typography.bodyMedium)
                Icon(
                    if (showDevMode) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    null,
                    tint = Silver500,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = showDevMode) {
                ArayCard(
                    borderColor = PurpleHaze500.copy(alpha = 0.28f),
                    backgroundColor = SurfaceRaised.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Text(
                        "Generate Activation Code",
                        color = PurpleHaze200,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("MACHINE ID (64 HEX CHARS)", color = Silver600, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = devMachineId,
                        onValueChange = { devMachineId = it; devError = null },
                        placeholder = { Text("a1b2c3d4...", fontFamily = FontFamily.Monospace, fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PurpleHaze500,
                            unfocusedBorderColor = Silver300.copy(alpha = 0.16f),
                            focusedTextColor = Silver100,
                            unfocusedTextColor = Silver100
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("dev_machine_id_input")
                    )
                    Text(
                        text = "Use this device's Machine ID",
                        color = PurpleHaze300,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clickable { devMachineId = status.machineId; devError = null }
                            .padding(vertical = 8.dp)
                    )
                    Text("ADMIN KEY", color = Silver600, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = devAdminKey,
                        onValueChange = { devAdminKey = it; devError = null },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PurpleHaze500,
                            unfocusedBorderColor = Silver300.copy(alpha = 0.16f),
                            focusedTextColor = Silver100,
                            unfocusedTextColor = Silver100
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("dev_admin_key_input")
                    )
                    Spacer(Modifier.height(12.dp))
                    ArayButton(
                        text = "Generate Code",
                        variant = ArayButtonVariant.SILVER,
                        onClick = {
                            devError = null
                            devResult = null
                            viewModel.generateLicenseCode(devMachineId.trim(), devAdminKey.trim())
                                .onSuccess {
                                    devResult = it.activationCode
                                    activationCode = it.activationCode
                                }
                                .onFailure { devError = it.message }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("dev_generate_button")
                    )
                    devError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = StatusDanger, style = MaterialTheme.typography.labelSmall)
                    }
                    devResult?.let { code ->
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = StatusSuccess.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("ACTIVATION CODE", color = StatusSuccess, style = MaterialTheme.typography.labelSmall)
                                    Text(code, color = Silver100, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = { copyToClipboard("ARAY Code", code) }) {
                                    Icon(Icons.Default.ContentCopy, "Copy code", tint = StatusSuccess, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
