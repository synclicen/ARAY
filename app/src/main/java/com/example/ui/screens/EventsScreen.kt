package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.db.EventEntity
import com.example.data.model.AraySettings
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
import com.example.ui.components.ArayLogo
import com.example.ui.components.ArayLogoSize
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
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private fun sanitizePreviewFolderName(name: String): String {
    val cleaned = name.trim()
        .replace(Regex("""[^A-Za-z0-9\s_-]"""), "")
        .replace(Regex("""[\s_-]+"""), "_")
        .trim('_')
        .take(48)
    return cleaned.ifBlank { "Nama_Event" }
}

private fun todayIsoDate(): String = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

private fun epochMillisToIsoDate(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)

private fun isoDateToEpochMillis(dateStr: String): Long? = runCatching {
    LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()
}.getOrNull()

data class PickedEventFolder(
    val uri: String,
    val label: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(
    events: List<EventEntity>,
    activeEventId: String?,
    settings: AraySettings,
    pickedLocalFolder: PickedEventFolder?,
    pickedDriveFolder: PickedEventFolder?,
    onConsumePickedLocalFolder: () -> Unit,
    onConsumePickedDriveFolder: () -> Unit,
    onPickLocalFolder: () -> Unit,
    onPickDriveFolder: () -> Unit,
    onSetActive: (String) -> Unit,
    onCreateEvent: suspend (
        name: String,
        client: String?,
        venue: String?,
        date: String?,
        operator: String?,
        localSafTreeUri: String?,
        localSafLabel: String?,
        driveSafTreeUri: String?,
        driveSafLabel: String?
    ) -> Unit,
    onUpdateEvent: suspend (
        id: String,
        name: String,
        client: String?,
        venue: String?,
        date: String?,
        operator: String?,
        localSafTreeUri: String?,
        localSafLabel: String?,
        driveSafTreeUri: String?,
        driveSafLabel: String?
    ) -> Unit,
    onDuplicate: (String) -> Unit,
    onArchive: (String) -> Unit,
    onRestore: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var editCandidate by remember { mutableStateOf<EventEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<EventEntity?>(null) }

    val filtered = remember(events, search) {
        if (search.isBlank()) events else {
            val q = search.lowercase()
            events.filter {
                it.name.lowercase().contains(q) ||
                    it.code.lowercase().contains(q) ||
                    (it.client ?: "").lowercase().contains(q) ||
                    (it.venue ?: "").lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ArayGradientTitle("Events", fontSize = 30.sp)
                    Row {
                        Text("Manage your booth events. ", color = Silver400, style = MaterialTheme.typography.bodyMedium)
                        Text("Yap. Snap. Repeat.", color = Silver400, fontStyle = FontStyle.Italic, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                ArayButton(
                    text = "New Event",
                    variant = ArayButtonVariant.GOLD,
                    icon = Icons.Default.Add,
                    onClick = { showCreate = true },
                    modifier = Modifier.testTag("events_new_button")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search events...", color = Silver500) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = Silver500) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PurpleHaze500,
                        unfocusedBorderColor = Silver300.copy(alpha = 0.16f),
                        focusedTextColor = Silver100,
                        unfocusedTextColor = Silver100
                    ),
                    modifier = Modifier.weight(1f).testTag("events_search_input")
                )
                ArayBadge("${events.size} total", ArayBadgeVariant.SILVER)
            }
        }

        if (filtered.isEmpty()) {
            item {
                ArayCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ArayLogo(size = ArayLogoSize.MD, showTagline = false, alpha = 0.45f)
                        Spacer(Modifier.height(12.dp))
                        Text("No events yet", style = MaterialTheme.typography.titleLarge, color = Silver100)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (events.isEmpty()) "Create your first event to get started." else "No events match your search.",
                            color = Silver500,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(16.dp))
                        ArayButton(
                            text = "Create Event",
                            icon = Icons.Default.Add,
                            onClick = { showCreate = true }
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { event ->
                var menuOpen by remember { mutableStateOf(false) }
                val isActive = event.id == activeEventId
                val folderName = remember(event.storagePath, event.code) {
                    event.storagePath?.substringAfterLast('/')?.substringAfterLast('\\')
                        ?.takeIf { it.isNotBlank() } ?: event.code
                }
                ArayCard(
                    borderColor = if (isActive) Gold400.copy(alpha = 0.65f) else Silver300.copy(alpha = 0.13f),
                    onClick = { onSetActive(event.id) },
                    modifier = Modifier.fillMaxWidth().testTag("event_card_${event.code}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(event.code, color = PurpleHaze300, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isActive) ArayBadge("selected", ArayBadgeVariant.GOLD)
                            ArayBadge(
                                text = event.status,
                                variant = when (event.status) {
                                    "active" -> ArayBadgeVariant.SUCCESS
                                    "archived" -> ArayBadgeVariant.SILVER
                                    else -> ArayBadgeVariant.PURPLE
                                }
                            )
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Default.MoreVert, "Event options", tint = Silver400)
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                    containerColor = SurfaceElevated
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Edit Event", color = Silver100) },
                                        leadingIcon = { Icon(Icons.Default.Edit, null, tint = Gold300, modifier = Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; editCandidate = event }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duplicate", color = Silver100) },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = Silver300, modifier = Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; onDuplicate(event.id) }
                                    )
                                    if (event.status == "archived") {
                                        DropdownMenuItem(
                                            text = { Text("Restore Active", color = StatusSuccess) },
                                            leadingIcon = { Icon(Icons.Default.Restore, null, tint = StatusSuccess, modifier = Modifier.size(18.dp)) },
                                            onClick = { menuOpen = false; onRestore(event.id) }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text("Archive", color = Silver100) },
                                            leadingIcon = { Icon(Icons.Default.Archive, null, tint = Silver300, modifier = Modifier.size(18.dp)) },
                                            onClick = { menuOpen = false; onArchive(event.id) }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Delete", color = StatusDanger) },
                                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = StatusDanger, modifier = Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; deleteCandidate = event }
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        event.name,
                        color = Silver100,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        event.client?.let {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Person, null, tint = Silver500, modifier = Modifier.size(14.dp))
                                Text(it, color = Silver400, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        event.venue?.let {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.LocationOn, null, tint = Silver500, modifier = Modifier.size(14.dp))
                                Text(it, color = Silver400, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        event.eventDate?.let {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.CalendarToday, null, tint = Silver500, modifier = Modifier.size(14.dp))
                                Text(it, color = Silver400, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.FolderOpen, "Folder lokal", tint = PurpleHaze300, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Lokal: ${event.localSafLabel?.takeIf { it.isNotBlank() } ?: "Pictures/ARAY"}/$folderName",
                                color = if (!event.localSafTreeUri.isNullOrBlank()) StatusSuccess else PurpleHaze300,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!event.driveSafTreeUri.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.CloudQueue, "Folder Google Drive", tint = Gold300, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "Drive: ${event.driveSafLabel?.takeIf { it.isNotBlank() } ?: "Drive"}/$folderName",
                                    color = Gold300,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        val defaultDriveUri = if (settings.googleDriveConnected) settings.backupFolderUri else null
        val defaultDriveLabel = if (settings.googleDriveConnected) settings.backupFolderLabel else null
        EventFormDialog(
            title = "Create New Event",
            submitLabel = "Create Event",
            initialName = "",
            initialClient = "",
            initialVenue = "",
            initialDate = todayIsoDate(),
            initialOperator = "",
            initialLocalUri = null,
            initialLocalLabel = null,
            initialDriveUri = defaultDriveUri,
            initialDriveLabel = defaultDriveLabel,
            pickedLocalFolder = pickedLocalFolder,
            pickedDriveFolder = pickedDriveFolder,
            onConsumePickedLocalFolder = onConsumePickedLocalFolder,
            onConsumePickedDriveFolder = onConsumePickedDriveFolder,
            onPickLocalFolder = onPickLocalFolder,
            onPickDriveFolder = onPickDriveFolder,
            onDismiss = {
                onConsumePickedLocalFolder()
                onConsumePickedDriveFolder()
                showCreate = false
            },
            onSubmit = { name, client, venue, date, op, localUri, localLabel, driveUri, driveLabel ->
                onCreateEvent(name, client, venue, date, op, localUri, localLabel, driveUri, driveLabel)
                showCreate = false
            }
        )
    }

    editCandidate?.let { target ->
        EventFormDialog(
            title = "Edit Event",
            submitLabel = "Save Changes",
            initialName = target.name,
            initialClient = target.client.orEmpty(),
            initialVenue = target.venue.orEmpty(),
            initialDate = target.eventDate ?: todayIsoDate(),
            initialOperator = target.operator.orEmpty(),
            initialLocalUri = target.localSafTreeUri,
            initialLocalLabel = target.localSafLabel,
            initialDriveUri = target.driveSafTreeUri,
            initialDriveLabel = target.driveSafLabel,
            pickedLocalFolder = pickedLocalFolder,
            pickedDriveFolder = pickedDriveFolder,
            onConsumePickedLocalFolder = onConsumePickedLocalFolder,
            onConsumePickedDriveFolder = onConsumePickedDriveFolder,
            onPickLocalFolder = onPickLocalFolder,
            onPickDriveFolder = onPickDriveFolder,
            onDismiss = {
                onConsumePickedLocalFolder()
                onConsumePickedDriveFolder()
                editCandidate = null
            },
            onSubmit = { name, client, venue, date, op, localUri, localLabel, driveUri, driveLabel ->
                onUpdateEvent(target.id, name, client, venue, date, op, localUri, localLabel, driveUri, driveLabel)
                editCandidate = null
            }
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = SurfaceRaised,
            title = { Text("Delete Event?", color = Silver100) },
            text = { Text("Delete event \"${target.name}\"? This cannot be undone.", color = Silver400) },
            confirmButton = {
                TextButton(onClick = { onDelete(target.id); deleteCandidate = null }) {
                    Text("Delete", color = StatusDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel", color = Silver300)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventFormDialog(
    title: String,
    submitLabel: String,
    initialName: String,
    initialClient: String,
    initialVenue: String,
    initialDate: String,
    initialOperator: String,
    initialLocalUri: String?,
    initialLocalLabel: String?,
    initialDriveUri: String?,
    initialDriveLabel: String?,
    pickedLocalFolder: PickedEventFolder?,
    pickedDriveFolder: PickedEventFolder?,
    onConsumePickedLocalFolder: () -> Unit,
    onConsumePickedDriveFolder: () -> Unit,
    onPickLocalFolder: () -> Unit,
    onPickDriveFolder: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: suspend (
        name: String,
        client: String?,
        venue: String?,
        date: String?,
        operator: String?,
        localSafTreeUri: String?,
        localSafLabel: String?,
        driveSafTreeUri: String?,
        driveSafLabel: String?
    ) -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initialName) }
    var client by remember { mutableStateOf(initialClient) }
    var venue by remember { mutableStateOf(initialVenue) }
    var eventDate by remember { mutableStateOf(initialDate) }
    var operator by remember { mutableStateOf(initialOperator) }
    var localSafUri by remember { mutableStateOf(initialLocalUri) }
    var localSafLabel by remember { mutableStateOf(initialLocalLabel) }
    var driveSafUri by remember { mutableStateOf(initialDriveUri) }
    var driveSafLabel by remember { mutableStateOf(initialDriveLabel) }
    var showDatePicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(pickedLocalFolder) {
        if (pickedLocalFolder != null) {
            localSafUri = pickedLocalFolder.uri
            localSafLabel = pickedLocalFolder.label
            onConsumePickedLocalFolder()
        }
    }
    LaunchedEffect(pickedDriveFolder) {
        if (pickedDriveFolder != null) {
            driveSafUri = pickedDriveFolder.uri
            driveSafLabel = pickedDriveFolder.label
            onConsumePickedDriveFolder()
        }
    }

    val folderPreview = remember(name) { sanitizePreviewFolderName(name) }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfaceRaised,
            border = BorderStroke(1.dp, Silver300.copy(alpha = 0.16f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = Silver100)
                    IconButton(onClick = { if (!busy) onDismiss() }) {
                        Icon(Icons.Default.Close, "Close", tint = Silver400)
                    }
                }

                EventInputField("Event Name *", name, { name = it }, "e.g. ARAY Wedding Gala")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) { EventInputField("Client", client, { client = it }, "Optional") }
                    Box(modifier = Modifier.weight(1f)) { EventInputField("Operator", operator, { operator = it }, "Optional") }
                }
                EventInputField("Venue", venue, { venue = it }, "Optional")

                // Clickable Event Date picker (never manual text typing)
                Column {
                    Text("Event Date", color = Silver300, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, Silver300.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("create_event_date_picker_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = "Pick event date",
                                tint = Gold300,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = eventDate.ifBlank { "Select Event Date" },
                                color = if (eventDate.isNotBlank()) Silver100 else Silver500,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Pilih",
                                color = PurpleHaze300,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Per-event storage setup (Local & Google Drive) for both Create and Edit
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, PurpleHaze500.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = Gold300, modifier = Modifier.size(18.dp))
                            Text(
                                "Penyimpanan Event",
                                color = Silver100,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Saat event ini diaktifkan kembali, hasil booth otomatis tersimpan ke folder di bawah.",
                            color = Silver400,
                            style = MaterialTheme.typography.bodySmall
                        )

                        // Local Storage Folder (custom SAF folder + default Gallery Pictures/ARAY/)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceRaised,
                            border = BorderStroke(1.dp, Silver300.copy(alpha = 0.14f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = PurpleHaze300, modifier = Modifier.size(16.dp))
                                        Text(
                                            "Folder Lokal (HP / SD / USB)",
                                            color = Silver200,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    if (!localSafUri.isNullOrBlank()) {
                                        IconButton(
                                            onClick = {
                                                localSafUri = null
                                                localSafLabel = null
                                            },
                                            modifier = Modifier.testTag("event_clear_local_folder_button")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Reset folder lokal ke default", tint = Silver400, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = if (!localSafUri.isNullOrBlank()) {
                                        "${localSafLabel ?: "Folder Lokal"}/$folderPreview/"
                                    } else {
                                        "Pictures/ARAY/$folderPreview/ (Galeri HP)"
                                    },
                                    color = if (!localSafUri.isNullOrBlank()) StatusSuccess else PurpleHaze300,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                ArayButton(
                                    text = if (!localSafUri.isNullOrBlank()) "Ganti Lokal" else "Pilih Lokal",
                                    icon = Icons.Default.FolderOpen,
                                    variant = ArayButtonVariant.SILVER,
                                    onClick = onPickLocalFolder,
                                    modifier = Modifier.fillMaxWidth().testTag("event_pick_local_folder_button")
                                )
                            }
                        }

                        // Google Drive / Cloud Folder (SAF)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceRaised,
                            border = BorderStroke(1.dp, Silver300.copy(alpha = 0.14f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.CloudQueue, contentDescription = null, tint = Gold300, modifier = Modifier.size(16.dp))
                                        Text(
                                            "Folder Google Drive / Cloud",
                                            color = Silver200,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    if (!driveSafUri.isNullOrBlank()) {
                                        IconButton(
                                            onClick = {
                                                driveSafUri = null
                                                driveSafLabel = null
                                            },
                                            modifier = Modifier.testTag("event_clear_drive_folder_button")
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Hapus folder Drive event", tint = Silver400, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = if (!driveSafUri.isNullOrBlank()) {
                                        "${driveSafLabel ?: "Google Drive"}/$folderPreview/"
                                    } else {
                                        "Belum dipilih (opsional)"
                                    },
                                    color = if (!driveSafUri.isNullOrBlank()) StatusSuccess else Silver500,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                ArayButton(
                                    text = if (!driveSafUri.isNullOrBlank()) "Ganti Drive" else "Pilih Drive",
                                    icon = Icons.Default.CloudQueue,
                                    variant = ArayButtonVariant.SILVER,
                                    onClick = onPickDriveFolder,
                                    modifier = Modifier.fillMaxWidth().testTag("event_pick_drive_folder_button")
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ArayButton(
                        text = "Cancel",
                        variant = ArayButtonVariant.GHOST,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    ArayButton(
                        text = submitLabel,
                        variant = ArayButtonVariant.GOLD,
                        enabled = name.isNotBlank(),
                        loading = busy,
                        onClick = {
                            if (busy || name.isBlank()) return@ArayButton
                            busy = true
                            scope.launch {
                                onSubmit(
                                    name,
                                    client,
                                    venue,
                                    eventDate,
                                    operator,
                                    localSafUri,
                                    localSafLabel,
                                    driveSafUri,
                                    driveSafLabel
                                )
                                busy = false
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("create_event_submit")
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(eventDate) {
            isoDateToEpochMillis(eventDate) ?: isoDateToEpochMillis(todayIsoDate())
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = SurfaceRaised),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            eventDate = epochMillisToIsoDate(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK", color = Gold300)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", color = Silver300)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = SurfaceRaised,
                    titleContentColor = Silver100,
                    headlineContentColor = Gold300,
                    weekdayContentColor = Silver400,
                    dayContentColor = Silver200,
                    selectedDayContainerColor = PurpleHaze500,
                    selectedDayContentColor = Silver100,
                    todayDateBorderColor = Gold300,
                    todayContentColor = Gold300
                )
            )
        }
    }
}

@Composable
private fun EventInputField(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String) {
    Column {
        Text(label, color = Silver300, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = Silver500, fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PurpleHaze500,
                unfocusedBorderColor = Silver300.copy(alpha = 0.16f),
                focusedTextColor = Silver100,
                unfocusedTextColor = Silver100
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
