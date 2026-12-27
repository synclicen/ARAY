package com.example.ui.screens

import android.app.Activity
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.db.MediaEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.model.SyncStatus
import com.example.data.model.extractQueueNumber
import com.example.ui.components.ArayBadge
import com.example.ui.components.ArayBadgeVariant
import com.example.ui.components.ArayButton
import com.example.ui.components.ArayButtonVariant
import com.example.ui.components.ArayCard
import com.example.ui.components.ArayGradientTitle
import com.example.ui.components.AraySyncStatusPill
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
import com.example.ui.theme.SurfaceBase
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceRaised
import com.example.ui.viewmodel.ArayViewModel
import java.io.File

private const val PAGE_SIZE = 50

@Composable
fun GalleryScreen(viewModel: ArayViewModel) {
    val context = LocalContext.current
    val activity = context as? Activity
    val allMedia by viewModel.media.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()

    var typeFilter by remember { mutableStateOf("all") }
    var eventFilterId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sortNewest by remember { mutableStateOf(true) }
    var pageCount by remember { mutableIntStateOf(PAGE_SIZE) }
    var selectMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }
    var showEventDropdown by remember { mutableStateOf(false) }
    var detailItem by remember { mutableStateOf<MediaEntity?>(null) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }
    var showCleanupRawDialog by remember { mutableStateOf(false) }

    val eventNames = remember(events) { events.associate { it.id to it.name } }

    val filtered by produceState<List<MediaEntity>>(
        initialValue = emptyList(),
        allMedia,
        typeFilter,
        eventFilterId,
        searchQuery,
        sortNewest,
        eventNames
    ) {
        value = withContext(Dispatchers.Default) {
            val q = searchQuery.trim().lowercase()
            val deduped = allMedia.distinctBy { it.originalPath }
            deduped
                .filter { item ->
                    val typeOk = typeFilter == "all" || item.type == typeFilter
                    val eventOk = eventFilterId == null || item.eventId == eventFilterId
                    val searchOk = if (q.isEmpty()) true else {
                        val fileName = File(item.originalPath).name.lowercase()
                        val queueStr = extractQueueNumber(item.originalPath)?.lowercase().orEmpty()
                        queueStr.contains(q.removePrefix("#")) ||
                            fileName.contains(q) ||
                            (eventNames[item.eventId]?.lowercase()?.contains(q) == true)
                    }
                    typeOk && eventOk && searchOk
                }
                .let { list ->
                    if (sortNewest) list.sortedByDescending { it.createdAt } else list.sortedBy { it.createdAt }
                }
        }
    }
    val rawShotIds by produceState<List<String>>(initialValue = emptyList(), allMedia) {
        value = withContext(Dispatchers.Default) {
            allMedia
                .distinctBy { it.originalPath }
                .filter { it.originalPath.contains("/Original/") && it.type == "photo" }
                .map { it.id }
        }
    }
    val paged = remember(filtered, pageCount) { filtered.take(pageCount) }

    val types = listOf(
        "all" to "All",
        "photo" to "Photos",
        "gif" to "GIFs",
        "boomerang" to "Boomerang",
        "video" to "Videos"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                ArayGradientTitle(text = "Gallery")
                Text(
                    text = "${filtered.size} items stored locally",
                    color = Silver400,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = { sortNewest = !sortNewest },
                    modifier = Modifier.testTag("gallery_sort_button")
                ) {
                    Icon(Icons.Default.Sort, contentDescription = "Toggle sort order", tint = Silver200)
                }
                IconButton(
                    onClick = {
                        selectMode = !selectMode
                        if (!selectMode) selectedIds.clear()
                    },
                    modifier = Modifier.testTag("gallery_select_mode_button")
                ) {
                    Icon(
                        Icons.Default.SelectAll,
                        contentDescription = "Toggle select mode",
                        tint = if (selectMode) Gold300 else Silver200
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Search by queue number (e.g. 001), filename, or event
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Cari no. antrean (mis. 001) atau nama file...", color = Silver500) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Silver400) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = Silver300)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Gold400,
                unfocusedBorderColor = Silver300.copy(alpha = 0.2f),
                focusedTextColor = Silver100,
                unfocusedTextColor = Silver200,
                focusedContainerColor = SurfaceRaised,
                unfocusedContainerColor = SurfaceRaised
            ),
            modifier = Modifier.fillMaxWidth().testTag("gallery_search_input")
        )

        Spacer(Modifier.height(8.dp))

        // Type filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            types.forEach { (key, label) ->
                FilterChip(
                    selected = typeFilter == key,
                    onClick = { typeFilter = key },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PurpleHaze500.copy(alpha = 0.3f),
                        selectedLabelColor = Silver100
                    ),
                    modifier = Modifier.testTag("gallery_filter_$key")
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Event filter & raw cleanup actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    onClick = { showEventDropdown = true },
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceRaised,
                    modifier = Modifier.height(48.dp).testTag("gallery_event_filter")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = null, tint = PurpleHaze300, modifier = Modifier.size(16.dp))
                        Text(
                            text = eventFilterId?.let { eventNames[it] ?: "Event" } ?: "All Events",
                            color = Silver200,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                DropdownMenu(expanded = showEventDropdown, onDismissRequest = { showEventDropdown = false }) {
                    DropdownMenuItem(
                        text = { Text("All Events") },
                        onClick = { eventFilterId = null; showEventDropdown = false }
                    )
                    events.forEach { ev ->
                        DropdownMenuItem(
                            text = { Text(ev.name) },
                            onClick = { eventFilterId = ev.id; showEventDropdown = false }
                        )
                    }
                }
            }

            if (rawShotIds.isNotEmpty()) {
                Surface(
                    onClick = { showCleanupRawDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceRaised,
                    modifier = Modifier.height(48.dp).testTag("gallery_cleanup_raw_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, tint = Gold300, modifier = Modifier.size(16.dp))
                        Text("Clean raw (${rawShotIds.size})", color = Gold300, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (selectMode) {
            Spacer(Modifier.height(8.dp))
            ArayCard(
                backgroundColor = SurfaceElevated,
                borderColor = Gold400.copy(alpha = 0.35f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${selectedIds.size} selected", color = Silver100, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                if (selectedIds.size == filtered.size) selectedIds.clear()
                                else {
                                    selectedIds.clear()
                                    selectedIds.addAll(filtered.map { it.id })
                                }
                            }
                        ) {
                            Text(if (selectedIds.size == filtered.size) "Clear" else "Select All", color = Gold300)
                        }
                        TextButton(
                            enabled = selectedIds.isNotEmpty(),
                            onClick = { showBulkDeleteDialog = true }
                        ) {
                            Text("Delete", color = StatusDanger)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Collections, contentDescription = null, tint = Silver500, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No media captured yet", color = Silver300, style = MaterialTheme.typography.titleMedium)
                    Text("Launch the Booth to snap your first ARAY strip.", color = Silver500, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(paged, key = { it.id }) { item ->
                    val isSelected = selectedIds.contains(item.id)
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceRaised)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Gold400 else Silver300.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (selectMode) {
                                    if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                                } else {
                                    detailItem = item
                                }
                            }
                            .testTag("gallery_item_${item.id}")
                    ) {
                        val displayFile = item.thumbnailPath?.takeIf { File(it).exists() } ?: item.originalPath
                        val thumbRequest = remember(displayFile) {
                            ImageRequest.Builder(context)
                                .data(File(displayFile))
                                .size(360)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = thumbRequest,
                            contentDescription = "Captured ${item.type}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (item.type == "video") {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Video", tint = Color.White)
                            }
                        }
                        AraySyncStatusPill(
                            status = SyncStatus.fromKey(item.syncStatus),
                            compact = true,
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                        )
                        val queueNum = extractQueueNumber(item.originalPath)
                        if (queueNum != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .border(1.dp, Gold400.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "#$queueNum",
                                    color = Gold300,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (selectMode) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) Gold400 else Color.Black.copy(alpha = 0.55f))
                                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
                if (filtered.size > paged.size) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ArayButton(
                            text = "Load More (${filtered.size - paged.size} left)",
                            variant = ArayButtonVariant.SILVER,
                            onClick = { pageCount += PAGE_SIZE },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("gallery_load_more")
                        )
                    }
                }
            }
        }
    }

    // Detail Viewer Modal
    detailItem?.let { current ->
        val currentIdx = filtered.indexOfFirst { it.id == current.id }
        Dialog(
            onDismissRequest = { detailItem = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SurfaceBase)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArayBadge(text = current.type.uppercase(), variant = ArayBadgeVariant.PURPLE)
                        AraySyncStatusPill(status = SyncStatus.fromKey(current.syncStatus))
                    }
                    IconButton(onClick = { detailItem = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Close viewer", tint = Silver100)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (current.type == "video") {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoPath(current.originalPath)
                                    setOnPreparedListener { mp ->
                                        mp.isLooping = true
                                        start()
                                    }
                                }
                            },
                            update = { vv ->
                                vv.setVideoPath(current.originalPath)
                                vv.start()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val fullRequest = remember(current.originalPath) {
                            ImageRequest.Builder(context)
                                .data(File(current.originalPath))
                                .size(1920)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = fullRequest,
                            contentDescription = "Full media preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                val detailQueue = extractQueueNumber(current.originalPath)
                val detailFileName = File(current.originalPath).name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (detailQueue != null) {
                        ArayBadge(text = "Antrean #$detailQueue", variant = ArayBadgeVariant.GOLD)
                    }
                    Text(
                        text = detailFileName,
                        color = Silver100,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "${eventNames[current.eventId] ?: "Event"} · ${current.createdAt.take(16).replace("T", " ")}",
                    color = Silver400,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        enabled = currentIdx > 0,
                        onClick = { if (currentIdx > 0) detailItem = filtered[currentIdx - 1] }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.NavigateBefore,
                            contentDescription = "Previous",
                            tint = if (currentIdx > 0) Silver100 else Silver500
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (current.type != "video") {
                            ArayButton(
                                text = "Print",
                                icon = Icons.Default.Print,
                                variant = ArayButtonVariant.SILVER,
                                onClick = { if (activity != null) viewModel.printMedia(activity, current) }
                            )
                        }
                        ArayButton(
                            text = "Share",
                            icon = Icons.Default.Share,
                            variant = ArayButtonVariant.PRIMARY,
                            onClick = { viewModel.shareMediaFile(current.originalPath) }
                        )
                        IconButton(
                            onClick = {
                                viewModel.deleteMedia(current.id)
                                detailItem = null
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete media", tint = StatusDanger)
                        }
                    }
                    IconButton(
                        enabled = currentIdx in 0 until filtered.lastIndex,
                        onClick = { if (currentIdx in 0 until filtered.lastIndex) detailItem = filtered[currentIdx + 1] }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.NavigateNext,
                            contentDescription = "Next",
                            tint = if (currentIdx in 0 until filtered.lastIndex) Silver100 else Silver500
                        )
                    }
                }
            }
        }
    }

    if (showBulkDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            containerColor = SurfaceElevated,
            title = { Text("Delete ${selectedIds.size} item(s)?", color = Silver100) },
            text = { Text("This removes the selected records and local files.", color = Silver300) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.bulkDeleteMedia(selectedIds.toList())
                    selectedIds.clear()
                    selectMode = false
                    showBulkDeleteDialog = false
                }) { Text("Delete", color = StatusDanger, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDeleteDialog = false }) { Text("Cancel", color = Silver300) }
            }
        )
    }

    if (showCleanupRawDialog) {
        AlertDialog(
            onDismissRequest = { showCleanupRawDialog = false },
            containerColor = SurfaceElevated,
            title = { Text("Clean up raw shots?", color = Silver100) },
            text = { Text("Removes ${rawShotIds.size} individual raw photos from Original folders while keeping composite strips.", color = Silver300) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.cleanupRawShots(rawShotIds)
                    showCleanupRawDialog = false
                }) { Text("Clean Up", color = Gold300, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCleanupRawDialog = false }) { Text("Cancel", color = Silver300) }
            }
        )
    }
}
