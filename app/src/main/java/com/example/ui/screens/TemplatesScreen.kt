package com.example.ui.screens

import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.db.CustomTemplateEntity
import com.example.data.model.AraySettings
import com.example.domain.ArayTemplateDef
import com.example.domain.ArayTemplates
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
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
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceRaised
import com.example.ui.viewmodel.ArayViewModel
import java.io.File

@Composable
fun TemplatesScreen(
    viewModel: ArayViewModel,
    settings: AraySettings
) {
    val customTemplates by viewModel.customTemplates.collectAsStateWithLifecycle()
    var previewDef by remember { mutableStateOf<ArayTemplateDef?>(null) }
    var showUploadDialog by remember { mutableStateOf(false) }

    val activeName = remember(settings.selectedTemplateId, customTemplates) {
        customTemplates.firstOrNull { it.id == settings.selectedTemplateId }?.let { "${it.name} (${it.shotCount} shots)" }
            ?: ArayTemplates.findById(settings.selectedTemplateId)?.let { "${it.name}" }
            ?: "Classic Strip"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ArayGradientTitle(text = "Templates")
                    Text("Frames & photo strip layouts", color = Silver400, style = MaterialTheme.typography.bodySmall)
                }
                ArayButton(
                    text = "Upload PNG",
                    icon = Icons.Default.AddPhotoAlternate,
                    variant = ArayButtonVariant.GOLD,
                    onClick = { showUploadDialog = true },
                    modifier = Modifier.testTag("templates_upload_button")
                )
            }
        }

        // Active template banner
        item {
            ArayCard(borderColor = Gold400.copy(alpha = 0.4f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ACTIVE TEMPLATE", color = Gold300, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(activeName, color = Silver100, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    ArayBadge(text = "Active", variant = ArayBadgeVariant.GOLD)
                }
            }
        }

        // Photo Fit Mode toggle
        item {
            ArayCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.FitScreen, contentDescription = null, tint = PurpleHaze300)
                        Column {
                            Text("Photo Fit Mode", color = Silver100, style = MaterialTheme.typography.titleMedium)
                            Text("How photos fill template slots", color = Silver500, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("fit" to "Fit", "fill" to "Fill").forEach { (key, label) ->
                            val selected = settings.photoFitMode == key
                            Surface(
                                onClick = { viewModel.updateSettings { it.copy(photoFitMode = key) } },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) PurpleHaze500 else SurfaceElevated,
                                modifier = Modifier.height(48.dp).testTag("templates_fit_$key")
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                                    Text(label, color = if (selected) Color.White else Silver300, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom templates section
        if (customTemplates.isNotEmpty()) {
            item {
                Text(
                    text = "Custom Templates (${customTemplates.size})",
                    color = Gold300,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(customTemplates, key = { it.id }) { tpl ->
                CustomTemplateCard(
                    template = tpl,
                    isSelected = settings.selectedTemplateId == tpl.id,
                    onSelect = {
                        viewModel.updateSettings { it.copy(selectedTemplateId = tpl.id, boothShotCount = tpl.shotCount) }
                    },
                    onDelete = { viewModel.deleteCustomTemplate(tpl.id) }
                )
            }
        }

        item {
            Text(
                text = "Built-in Templates (${ArayTemplates.BUILT_IN.size})",
                color = Silver200,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        items(ArayTemplates.BUILT_IN.chunked(2)) { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { def ->
                    BuiltInTemplateCard(
                        def = def,
                        isSelected = settings.selectedTemplateId == def.id,
                        onSelect = {
                            viewModel.updateSettings { it.copy(selectedTemplateId = def.id, boothShotCount = def.shotCount) }
                        },
                        onPreview = { previewDef = def },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }

    previewDef?.let { def ->
        Dialog(onDismissRequest = { previewDef = null }) {
            ArayCard(backgroundColor = SurfaceElevated, borderColor = Gold400.copy(alpha = 0.4f)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(def.name, color = Gold300, style = MaterialTheme.typography.headlineSmall)
                    TemplateSlotPreview(
                        def = def,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .aspectRatio(def.canvasWidth.toFloat() / def.canvasHeight.toFloat())
                    )
                    Text(def.description, color = Silver300, style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArayButton(
                            text = "Close",
                            variant = ArayButtonVariant.GHOST,
                            onClick = { previewDef = null },
                            modifier = Modifier.weight(1f)
                        )
                        ArayButton(
                            text = "Use Template",
                            variant = ArayButtonVariant.GOLD,
                            onClick = {
                                viewModel.updateSettings { it.copy(selectedTemplateId = def.id, boothShotCount = def.shotCount) }
                                previewDef = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showUploadDialog) {
        UploadCustomTemplateDialog(
            onDismiss = { showUploadDialog = false },
            onSave = { name, layoutId, uri, cb ->
                viewModel.saveCustomTemplate(name, layoutId, uri, cb)
            }
        )
    }
}

@Composable
private fun BuiltInTemplateCard(
    def: ArayTemplateDef,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val variantBadge = when (def.variant) {
        "gold" -> ArayBadgeVariant.GOLD
        "silver" -> ArayBadgeVariant.SILVER
        else -> ArayBadgeVariant.PURPLE
    }
    ArayCard(
        modifier = modifier.testTag("template_card_${def.id}"),
        borderColor = if (isSelected) Gold400 else Silver300.copy(alpha = 0.14f),
        onClick = onSelect,
        contentPadding = PaddingValues(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            TemplateSlotPreview(
                def = def,
                modifier = Modifier
                    .padding(10.dp)
                    .aspectRatio(def.canvasWidth.toFloat() / def.canvasHeight.toFloat(), matchHeightConstraintsFirst = true)
            )
            IconButton(
                onClick = onPreview,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(Icons.Default.Visibility, contentDescription = "Preview ${def.name}", tint = Silver200, modifier = Modifier.size(18.dp))
            }
            if (isSelected) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = StatusSuccess,
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(def.name, color = Silver100, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ArayBadge(text = "${def.shotCount} shot${if (def.shotCount > 1) "s" else ""}", variant = variantBadge)
        }
    }
}

@Composable
private fun CustomTemplateCard(
    template: CustomTemplateEntity,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    ArayCard(
        borderColor = if (isSelected) Gold400 else Silver300.copy(alpha = 0.14f),
        onClick = onSelect,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(
                model = File(template.framePath),
                contentDescription = template.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceRaised)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(template.name, color = Silver100, style = MaterialTheme.typography.titleMedium)
                Text("${template.shotCount} photos · ${template.canvasWidth}×${template.canvasHeight}", color = Silver400, style = MaterialTheme.typography.bodySmall)
                if (isSelected) {
                    Spacer(Modifier.height(4.dp))
                    ArayBadge(text = "Active", variant = ArayBadgeVariant.GOLD)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete custom template", tint = StatusDanger)
            }
        }
    }
}

@Composable
private fun TemplateSlotPreview(def: ArayTemplateDef, modifier: Modifier = Modifier) {
    val bg = remember(def.bgColorHex) { Color(AndroidColor.parseColor(def.bgColorHex)) }
    val frame = remember(def.frameColorHex) { Color(AndroidColor.parseColor(def.frameColorHex)) }
    val accent = remember(def.accentColorHex) { Color(AndroidColor.parseColor(def.accentColorHex)) }
    Canvas(modifier = modifier.clip(RoundedCornerShape(6.dp))) {
        drawRect(color = bg)
        drawRoundRect(
            color = frame,
            topLeft = Offset(2f, 2f),
            size = Size(size.width - 4f, size.height - 4f),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = 3f)
        )
        def.slots.forEach { s ->
            val left = size.width * (s.x / 100f)
            val top = size.height * (s.y / 100f)
            val w = size.width * (s.width / 100f)
            val h = size.height * (s.height / 100f)
            drawRoundRect(
                color = accent.copy(alpha = 0.25f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = frame.copy(alpha = 0.8f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 1.5f)
            )
        }
    }
}

@Composable
private fun UploadCustomTemplateDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Uri, (Boolean, String?) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedLayoutId by remember { mutableStateOf("classic-strip-4") }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var dropdownOpen by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        selectedUri = uri
        errorMsg = null
    }

    Dialog(onDismissRequest = onDismiss) {
        ArayCard(backgroundColor = SurfaceElevated, borderColor = Gold400.copy(alpha = 0.4f)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Upload Custom Frame PNG", color = Gold300, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Transparent PNG holes are automatically detected for photo slots.",
                    color = Silver400,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Template Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Gold400,
                        focusedLabelColor = Gold300,
                        focusedTextColor = Silver100,
                        unfocusedTextColor = Silver200
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("custom_template_name_input")
                )
                Box {
                    ArayButton(
                        text = "Fallback Layout: ${ArayTemplates.findById(selectedLayoutId)?.name ?: selectedLayoutId}",
                        variant = ArayButtonVariant.SILVER,
                        onClick = { dropdownOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = dropdownOpen, onDismissRequest = { dropdownOpen = false }) {
                        ArayTemplates.BUILT_IN.forEach { def ->
                            DropdownMenuItem(
                                text = { Text("${def.name} (${def.shotCount})") },
                                onClick = { selectedLayoutId = def.id; dropdownOpen = false }
                            )
                        }
                    }
                }
                ArayButton(
                    text = if (selectedUri != null) "PNG Selected ✓" else "Choose Frame PNG",
                    icon = Icons.Default.AddPhotoAlternate,
                    variant = ArayButtonVariant.PRIMARY,
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("custom_template_pick_png")
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = StatusDanger, style = MaterialTheme.typography.bodySmall)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArayButton(
                        text = "Cancel",
                        variant = ArayButtonVariant.GHOST,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    ArayButton(
                        text = "Save",
                        variant = ArayButtonVariant.GOLD,
                        loading = saving,
                        enabled = name.isNotBlank() && selectedUri != null && !saving,
                        onClick = {
                            val uri = selectedUri ?: return@ArayButton
                            saving = true
                            onSave(name, selectedLayoutId, uri) { ok, err ->
                                saving = false
                                if (ok) onDismiss() else errorMsg = err ?: "Failed to save template."
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("custom_template_save_button")
                    )
                }
            }
        }
    }
}
