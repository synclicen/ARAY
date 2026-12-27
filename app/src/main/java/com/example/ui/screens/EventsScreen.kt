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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.db.EventEntity
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
import com.example.ui.components.ArayLogo
import com.example.ui.components.ArayLogoSize
import com.example.ui.theme.Gold400
import com.example.ui.theme.PurpleHaze300
import com.example.ui.theme.PurpleHaze500
import com.example.ui.theme.Silver100
import com.example.ui.theme.Silver300
import com.example.ui.theme.Silver400
import com.example.ui.theme.Silver500
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceRaised
import kotlinx.coroutines.launch

@Composable
fun EventsScreen(
    events: List<EventEntity>,
    activeEventId: String?,
    onSetActive: (String) -> Unit,
    onCreateEvent: suspend (name: String, client: String?, venue: String?, date: String?, operator: String?) -> Unit,
    onDuplicate: (String) -> Unit,
    onArchive: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var showCreate by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<EventEntity?>(null) }

    val filtered = remember(events, search) {
        if (search.isBlank()) events else {
            val q = search.lowercase()
            events.filter {
                it.name.lowercase().contains(q) ||
                    it.code.lowercase().contains(q) ||
                    (it.client ?: "").lowercase().contains(q)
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
                                        text = { Text("Duplicate", color = Silver100) },
                                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = Silver300, modifier = Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; onDuplicate(event.id) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Archive", color = Silver100) },
                                        leadingIcon = { Icon(Icons.Default.Archive, null, tint = Silver300, modifier = Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; onArchive(event.id) }
                                    )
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
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var client by remember { mutableStateOf("") }
        var venue by remember { mutableStateOf("") }
        var eventDate by remember { mutableStateOf("") }
        var operator by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }

        Dialog(onDismissRequest = { if (!busy) showCreate = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceRaised,
                border = BorderStroke(1.dp, Silver300.copy(alpha = 0.16f))
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Create New Event", style = MaterialTheme.typography.titleLarge, color = Silver100)
                        IconButton(onClick = { showCreate = false }) {
                            Icon(Icons.Default.Close, "Close", tint = Silver400)
                        }
                    }
                    EventInputField("Event Name *", name, { name = it }, "e.g. ARAY Wedding Gala")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.weight(1f)) { EventInputField("Client", client, { client = it }, "Optional") }
                        Box(modifier = Modifier.weight(1f)) { EventInputField("Operator", operator, { operator = it }, "Optional") }
                    }
                    EventInputField("Venue", venue, { venue = it }, "Optional")
                    EventInputField("Event Date", eventDate, { eventDate = it }, "YYYY-MM-DD")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        ArayButton(
                            text = "Cancel",
                            variant = ArayButtonVariant.GHOST,
                            onClick = { showCreate = false },
                            modifier = Modifier.weight(1f)
                        )
                        ArayButton(
                            text = "Create Event",
                            variant = ArayButtonVariant.GOLD,
                            enabled = name.isNotBlank(),
                            loading = busy,
                            onClick = {
                                if (busy || name.isBlank()) return@ArayButton
                                busy = true
                                scope.launch {
                                    onCreateEvent(name, client, venue, eventDate, operator)
                                    busy = false
                                    showCreate = false
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("create_event_submit")
                        )
                    }
                }
            }
        }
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
