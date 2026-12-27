package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AraySettings
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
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
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceElevated
import com.example.ui.viewmodel.ArayViewModel

@Composable
fun PrinterScreen(
    viewModel: ArayViewModel,
    settings: AraySettings
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val printedCount by viewModel.printedCount.collectAsStateWithLifecycle()

    var customW by remember(settings.printCustomWidth) { mutableStateOf(settings.printCustomWidth.toString()) }
    var customH by remember(settings.printCustomHeight) { mutableStateOf(settings.printCustomHeight.toString()) }

    val paperSizes = listOf("4x6", "5x7", "A4", "A6", "Letter", "Custom")
    val qualities = listOf("draft" to "Draft", "normal" to "Normal", "high" to "High")
    val fits = listOf("contain" to "Fit", "cover" to "Fill")

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp)
    ) {
        item {
            ArayGradientTitle(text = "Printer")
            Text("Android Print Service & photo print presets", color = Silver400, style = MaterialTheme.typography.bodySmall)
        }

        // Service Info Card
        item {
            ArayCard(borderColor = PurpleHaze300.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Print, contentDescription = null, tint = Gold300, modifier = Modifier.size(32.dp))
                        Column {
                            Text("Android Print Service", color = Silver100, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Works with Wi-Fi, Mopria, AirPrint bridges, and thermal print plugins.", color = Silver400, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    ArayBadge(text = "$printedCount Printed", variant = ArayBadgeVariant.GOLD)
                }
                Spacer(Modifier.height(14.dp))
                ArayButton(
                    text = "Print Test Page",
                    icon = Icons.Default.Print,
                    variant = ArayButtonVariant.GOLD,
                    onClick = {
                        if (activity != null) {
                            val testBmp = viewModel.storageManager.createTestPrintBitmap()
                            viewModel.printBitmap(activity, testBmp, "ARAY_Test_Page")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("printer_test_print_button")
                )
            }
        }

        // Paper Size
        item {
            ArayCard {
                Text("Paper Size", color = Silver100, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    paperSizes.forEach { sz ->
                        val active = settings.printPaperSize == sz
                        Surface(
                            onClick = { viewModel.updateSettings { it.copy(printPaperSize = sz) } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) PurpleHaze500 else SurfaceElevated,
                            modifier = Modifier.height(48.dp).testTag("printer_paper_$sz")
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                Text(sz, color = if (active) Color.White else Silver300, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                if (settings.printPaperSize == "Custom") {
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = customW,
                            onValueChange = { value ->
                                customW = value.filter { it.isDigit() }
                                customW.toIntOrNull()?.takeIf { it > 0 }?.let { w ->
                                    viewModel.updateSettings { it.copy(printCustomWidth = w) }
                                }
                            },
                            label = { Text("Width (mm)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Gold400,
                                focusedTextColor = Silver100,
                                unfocusedTextColor = Silver200
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = customH,
                            onValueChange = { value ->
                                customH = value.filter { it.isDigit() }
                                customH.toIntOrNull()?.takeIf { it > 0 }?.let { h ->
                                    viewModel.updateSettings { it.copy(printCustomHeight = h) }
                                }
                            },
                            label = { Text("Height (mm)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Gold400,
                                focusedTextColor = Silver100,
                                unfocusedTextColor = Silver200
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Print Options
        item {
            ArayCard {
                AraySettingRow(
                    icon = Icons.Default.Print,
                    label = "Copies per print",
                    hint = "Default count sent to printer"
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val next = (settings.printCopies - 1).coerceAtLeast(1)
                                viewModel.updateSettings { it.copy(printCopies = next) }
                            }
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease copies", tint = Silver200)
                        }
                        Text("${settings.printCopies}", color = Gold300, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        IconButton(
                            onClick = {
                                val next = (settings.printCopies + 1).coerceAtMost(10)
                                viewModel.updateSettings { it.copy(printCopies = next) }
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase copies", tint = Silver200)
                        }
                    }
                }

                AraySettingRow(
                    icon = Icons.Default.ColorLens,
                    label = "Color Print",
                    hint = if (settings.printColor) "Full color" else "Grayscale monochrome"
                ) {
                    AraySwitch(
                        checked = settings.printColor,
                        onCheckedChange = { c -> viewModel.updateSettings { it.copy(printColor = c) } }
                    )
                }

                AraySettingRow(
                    icon = Icons.Default.ScreenRotation,
                    label = "Orientation",
                    hint = settings.printOrientation.replaceFirstChar { it.uppercase() }
                ) {
                    Surface(
                        onClick = {
                            val next = if (settings.printOrientation == "portrait") "landscape" else "portrait"
                            viewModel.updateSettings { it.copy(printOrientation = next) }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                            Text(
                                settings.printOrientation.replaceFirstChar { it.uppercase() },
                                color = Silver100,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                AraySettingRow(
                    icon = Icons.Default.HighQuality,
                    label = "Quality",
                    hint = "Output rendering density"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        qualities.forEach { (key, label) ->
                            val active = settings.printQuality == key
                            Surface(
                                onClick = { viewModel.updateSettings { it.copy(printQuality = key) } },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) PurpleHaze500 else SurfaceElevated,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                    Text(label, color = if (active) Color.White else Silver300, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                AraySettingRow(
                    icon = Icons.Default.FitScreen,
                    label = "Image Fit",
                    hint = if (settings.printFit == "cover") "Fill page (crop edges)" else "Fit whole photo"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        fits.forEach { (key, label) ->
                            val active = settings.printFit == key
                            Surface(
                                onClick = { viewModel.updateSettings { it.copy(printFit = key) } },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) PurpleHaze500 else SurfaceElevated,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(label, color = if (active) Color.White else Silver300, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Resilience Promise Card
        item {
            ArayCard(borderColor = StatusSuccess.copy(alpha = 0.35f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(28.dp))
                    Column {
                        Text("Resilience Promise", color = StatusSuccess, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "A busy printer queue or paper jam never stops your photo booth. Every capture is saved locally first, and guests can reprint anytime from Gallery.",
                            color = Silver300,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
