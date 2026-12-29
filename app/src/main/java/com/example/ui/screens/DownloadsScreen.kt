package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.runtime.mutableStateListOf
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DownloadItem
import com.example.data.DownloadSortBy
import com.example.data.DownloadStatus
import com.example.data.DownloadStatusFilter
import com.example.data.DownloadSubfolder
import com.example.data.DownloadType
import com.example.data.DownloadTypeFilter
import com.example.data.FormatUtils
import com.example.data.SortDirection
import com.example.ui.components.FileCategory
import com.example.ui.components.FileTypeVisuals
import com.example.ui.components.IllustratedFileIcon
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.IncognitoContainer
import com.example.ui.theme.OledBackground
import com.example.ui.theme.OledSurfaceContainer
import com.example.ui.theme.OledSurfaceContainerHigh
import com.example.ui.theme.OledSurfaceContainerLow

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    downloads: List<DownloadItem>,
    statusFilter: DownloadStatusFilter,
    typeFilter: DownloadTypeFilter,
    sortBy: DownloadSortBy,
    sortDirection: SortDirection,
    onSelectStatusFilter: (DownloadStatusFilter) -> Unit,
    onSelectTypeFilter: (DownloadTypeFilter) -> Unit,
    onSelectSort: (DownloadSortBy) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onItemClick: (DownloadItem) -> Unit,
    onPauseResume: (DownloadItem) -> Unit,
    onBulkPause: (List<String>) -> Unit = {},
    onBulkResume: (List<String>) -> Unit = {},
    onBulkDelete: (List<String>, Boolean) -> Unit = { _, _ -> }
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var openFolderName by remember { mutableStateOf<String?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }
    val isSelectionMode = selectedIds.isNotEmpty()
    var showBulkDeleteDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = isSelectionMode || openFolderName != null) {
        if (isSelectionMode) {
            selectedIds.clear()
        } else {
            openFolderName = null
        }
    }

    val filteredSorted = remember(downloads, statusFilter, typeFilter, sortBy, sortDirection) {
        val filtered = downloads.filter {
            FileTypeVisuals.matchesStatus(it, statusFilter) &&
                FileTypeVisuals.matchesType(it, typeFilter)
        }
        val comparator = when (sortBy) {
            DownloadSortBy.DATE -> compareBy<DownloadItem> { it.createdAt }
            DownloadSortBy.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.fileName }
            DownloadSortBy.SIZE -> compareBy<DownloadItem> { maxOf(it.totalBytes, it.downloadedBytes) }
        }
        if (sortDirection == SortDirection.DESC) filtered.sortedWith(comparator.reversed())
        else filtered.sortedWith(comparator)
    }

    val visibleItems = remember(filteredSorted, openFolderName) {
        val folder = openFolderName
        if (folder == null) filteredSorted else filteredSorted.filter { it.customSubdir == folder }
    }

    val displayEntries = remember(filteredSorted, openFolderName) {
        if (openFolderName != null) {
            emptyList()
        } else {
            val result = mutableListOf<DownloadListEntry>()
            val folderBuckets = linkedMapOf<String, MutableList<DownloadItem>>()
            val folderIndex = mutableMapOf<String, Int>()
            for (item in filteredSorted) {
                val sub = item.customSubdir.trim()
                if (sub.isEmpty()) {
                    result.add(DownloadListEntry.Single(item))
                } else {
                    val bucket = folderBuckets[sub]
                    if (bucket == null) {
                        val list = mutableListOf(item)
                        folderBuckets[sub] = list
                        folderIndex[sub] = result.size
                        result.add(DownloadListEntry.Folder(sub, list))
                    } else {
                        bucket.add(item)
                    }
                }
            }
            result
        }
    }

    val scopedItems = if (openFolderName != null) visibleItems else downloads
    val activeItems = scopedItems.filter { it.isActive }
    val totalSpeed = activeItems.sumOf { it.speedBytesPerSec }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Header (switches to contextual bulk action bar during multi-select)
            if (isSelectionMode) {
                val visibleIds = visibleItems.map { it.id }
                val allVisibleSelected = visibleIds.isNotEmpty() && visibleIds.all { it in selectedIds }
                Surface(
                    color = OledSurfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { selectedIds.clear() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = MaterialTheme.colorScheme.onBackground)
                            }
                            Text(
                                text = "${selectedIds.size} selected",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldBright
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = {
                                if (allVisibleSelected) {
                                    selectedIds.removeAll(visibleIds.toSet())
                                } else {
                                    visibleIds.forEach { id -> if (id !in selectedIds) selectedIds.add(id) }
                                }
                            }) {
                                Icon(Icons.Rounded.SelectAll, contentDescription = "Select all", tint = MaterialTheme.colorScheme.onBackground)
                            }
                            IconButton(onClick = {
                                onBulkResume(selectedIds.toList())
                                selectedIds.clear()
                            }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume selected", tint = EmeraldBright)
                            }
                            IconButton(onClick = {
                                onBulkPause(selectedIds.toList())
                                selectedIds.clear()
                            }) {
                                Icon(Icons.Rounded.Pause, contentDescription = "Pause selected", tint = AmberWarning)
                            }
                            IconButton(onClick = { showBulkDeleteDialog = true }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete selected", tint = ErrorRed)
                            }
                        }
                    }
                }
            } else Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (openFolderName != null) 8.dp else 20.dp, end = 8.dp, top = 16.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (openFolderName != null) {
                        IconButton(onClick = { openFolderName = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to downloads",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = openFolderName ?: stringResource(R.string.nav_downloads),
                            style = if (openFolderName != null) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val doneInScope = scopedItems.count { it.status == DownloadStatus.COMPLETED }
                        val summary = when {
                            openFolderName != null && activeItems.isNotEmpty() ->
                                "$doneInScope/${scopedItems.size} done • ${FormatUtils.formatSpeed(totalSpeed)}"
                            openFolderName != null ->
                                "$doneInScope/${scopedItems.size} done"
                            activeItems.isNotEmpty() ->
                                "${activeItems.size} active • ${FormatUtils.formatSpeed(totalSpeed)}"
                            downloads.isNotEmpty() ->
                                "${downloads.size} item${if (downloads.size == 1) "" else "s"}"
                            else -> "Queue is empty"
                        }
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (activeItems.isNotEmpty()) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val failedItems = scopedItems.filter { it.status == DownloadStatus.FAILED }
                    if (activeItems.isNotEmpty()) {
                        TextButton(onClick = {
                            if (openFolderName != null) {
                                onBulkPause(activeItems.map { it.id })
                            } else {
                                onPauseAll()
                            }
                        }) {
                            Text("Pause All", color = AmberWarning)
                        }
                    } else if (failedItems.isNotEmpty()) {
                        TextButton(onClick = {
                            onBulkResume(failedItems.map { it.id })
                        }) {
                            Text("Retry Failed", color = ErrorRed)
                        }
                    } else if (scopedItems.any { it.status == DownloadStatus.PAUSED }) {
                        TextButton(onClick = {
                            if (openFolderName != null) {
                                val resumable = scopedItems
                                    .filter { it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED }
                                    .map { it.id }
                                onBulkResume(resumable)
                            } else {
                                onResumeAll()
                            }
                        }) {
                            Text("Resume All", color = EmeraldBright)
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.testTag("downloads_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = stringResource(R.string.cd_sort),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                            containerColor = OledSurfaceContainerHigh
                        ) {
                            DownloadSortBy.entries.forEach { option ->
                                val selected = option == sortBy
                                DropdownMenuItem(
                                    text = {
                                        val dirLabel = if (selected) " (${if (sortDirection == SortDirection.ASC) "↑" else "↓"})" else ""
                                        Text("${option.label}$dirLabel")
                                    },
                                    trailingIcon = if (selected) {
                                        { Icon(Icons.Rounded.Check, null, tint = EmeraldBright, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    onClick = {
                                        onSelectSort(option)
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Combined Two-Row Filters (Row 1: Status AND Row 2: Type)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DownloadStatusFilter.entries.forEach { option ->
                        val selected = option == statusFilter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStatusFilter(option) },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldContainer,
                                selectedLabelColor = EmeraldBright,
                                containerColor = OledSurfaceContainerLow,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderHairline,
                                selectedBorderColor = EmeraldPrimary.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("status_filter_chip_${option.name.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DownloadTypeFilter.entries.forEach { option ->
                        val selected = option == typeFilter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTypeFilter(option) },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldContainer,
                                selectedLabelColor = EmeraldBright,
                                containerColor = OledSurfaceContainerLow,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderHairline,
                                selectedBorderColor = EmeraldPrimary.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("type_filter_chip_${option.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderHairline)

            if (visibleItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(OledSurfaceContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        val emptyLabel = when {
                            openFolderName != null -> "No matching files in folder"
                            statusFilter == DownloadStatusFilter.ALL && typeFilter == DownloadTypeFilter.ALL ->
                                "No downloads here"
                            statusFilter != DownloadStatusFilter.ALL && typeFilter != DownloadTypeFilter.ALL ->
                                "No ${statusFilter.label} ${typeFilter.label}"
                            statusFilter != DownloadStatusFilter.ALL ->
                                "No ${statusFilter.label} downloads"
                            else -> "No ${typeFilter.label} found"
                        }
                        Text(emptyLabel, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (statusFilter == DownloadStatusFilter.ALL && typeFilter == DownloadTypeFilter.ALL) {
                                "Start a download from Home or capture a video in the Browser."
                            } else {
                                "Adjust the status or type filter rows above to see more items."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else if (openFolderName != null) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleItems, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        DownloadCard(
                            item = item,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelectionMode) {
                                    if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                                } else {
                                    onItemClick(item)
                                }
                            },
                            onLongClick = {
                                if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                            },
                            onPauseResume = { onPauseResume(item) }
                        )
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayEntries, key = { it.key }) { entry ->
                        when (entry) {
                            is DownloadListEntry.Single -> {
                                val item = entry.item
                                val isSelected = item.id in selectedIds
                                DownloadCard(
                                    item = item,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (isSelectionMode) {
                                            if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                                        } else {
                                            onItemClick(item)
                                        }
                                    },
                                    onLongClick = {
                                        if (isSelected) selectedIds.remove(item.id) else selectedIds.add(item.id)
                                    },
                                    onPauseResume = { onPauseResume(item) }
                                )
                            }
                            is DownloadListEntry.Folder -> {
                                val folderIds = entry.items.map { it.id }
                                val allSelected = folderIds.isNotEmpty() && folderIds.all { it in selectedIds }
                                FolderCard(
                                    folderName = entry.name,
                                    items = entry.items,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = allSelected,
                                    onClick = {
                                        if (isSelectionMode) {
                                            if (allSelected) {
                                                selectedIds.removeAll(folderIds.toSet())
                                            } else {
                                                folderIds.forEach { id -> if (id !in selectedIds) selectedIds.add(id) }
                                            }
                                        } else {
                                            openFolderName = entry.name
                                        }
                                    },
                                    onLongClick = {
                                        if (allSelected) {
                                            selectedIds.removeAll(folderIds.toSet())
                                        } else {
                                            folderIds.forEach { id -> if (id !in selectedIds) selectedIds.add(id) }
                                        }
                                    },
                                    onPauseResumeFolder = {
                                        val activeIds = entry.items.filter { it.isActive }.map { it.id }
                                        if (activeIds.isNotEmpty()) {
                                            onBulkPause(activeIds)
                                        } else {
                                            val resumableIds = entry.items
                                                .filter { it.status != DownloadStatus.COMPLETED }
                                                .map { it.id }
                                            if (resumableIds.isNotEmpty()) {
                                                onBulkResume(resumableIds)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showBulkDeleteDialog) {
        val count = selectedIds.size
        AlertDialog(
            onDismissRequest = { showBulkDeleteDialog = false },
            containerColor = OledSurfaceContainerHigh,
            title = { Text("Delete $count selected item${if (count == 1) "" else "s"}?") },
            text = { Text("Choose whether to remove them only from the list or also delete the downloaded files from storage.") },
            confirmButton = {
                TextButton(onClick = {
                    onBulkDelete(selectedIds.toList(), true)
                    selectedIds.clear()
                    showBulkDeleteDialog = false
                }) {
                    Text("Delete files", color = ErrorRed)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onBulkDelete(selectedIds.toList(), false)
                        selectedIds.clear()
                        showBulkDeleteDialog = false
                    }) {
                        Text("List only", color = EmeraldBright)
                    }
                    TextButton(onClick = { showBulkDeleteDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadCard(
    item: DownloadItem,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPauseResume: () -> Unit
) {
    val accent = when {
        item.pausedByNetwork -> AmberWarning
        item.status == DownloadStatus.COMPLETED -> EmeraldPrimary
        item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.PROBING -> EmeraldBright
        item.status == DownloadStatus.MERGING || item.status == DownloadStatus.PAUSED -> AmberWarning
        item.status == DownloadStatus.FAILED -> ErrorRed
        item.status == DownloadStatus.TORRENT_READY -> IncognitoAccent
        else -> MaterialTheme.colorScheme.secondary
    }
    val visual = FileTypeVisuals.forItem(item)
    val iconBg = if (item.type == DownloadType.TORRENT) IncognitoContainer else visual.tint.copy(alpha = 0.14f)
    val icon = visual.icon

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) EmeraldContainer.copy(alpha = 0.35f) else OledSurfaceContainer,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) EmeraldPrimary else BorderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("download_item_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(checkedColor = EmeraldPrimary, checkmarkColor = OledBackground)
                    )
                }
                IllustratedFileIcon(
                    category = visual.category,
                    badgeLabel = visual.badge,
                    isFolder = false,
                    isFailed = item.status == DownloadStatus.FAILED,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TagChip(
                            if (item.pausedByNetwork) "Auto-resume" else item.status.label,
                            accent.copy(alpha = 0.14f),
                            accent
                        )
                        TagChip(visual.badge, OledSurfaceContainerHigh, visual.tint)
                        if (item.type != DownloadType.TORRENT && item.type != DownloadType.HLS) {
                            val tLabel = if (item.usedSingleStreamFallback) "1x fallback" else "${item.threads}x"
                            TagChip(tLabel, OledSurfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (item.qualityLabel.isNotBlank() && !item.qualityLabel.equals(visual.badge, ignoreCase = true)) {
                            TagChip(item.qualityLabel, OledSurfaceContainerHigh, MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
                if (item.status != DownloadStatus.COMPLETED) {
                    IconButton(
                        onClick = onPauseResume,
                        modifier = Modifier.testTag("download_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.PROBING)
                                Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (item.status == DownloadStatus.DOWNLOADING)
                                stringResource(R.string.cd_pause) else stringResource(R.string.cd_resume),
                            tint = EmeraldBright
                        )
                    }
                }
            }

            if (item.status != DownloadStatus.COMPLETED) {
                Spacer(Modifier.height(10.dp))
                val hasDeterminateProgress = item.totalBytes > 0L ||
                    (item.type == DownloadType.HLS && item.completedSegments > 0 && item.segmentCount > 0)
                if (hasDeterminateProgress) {
                    LinearProgressIndicator(
                        progress = { item.progress },
                        color = accent,
                        trackColor = OledSurfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                } else if (
                    item.status == DownloadStatus.DOWNLOADING ||
                    item.status == DownloadStatus.PROBING ||
                    item.status == DownloadStatus.MERGING
                ) {
                    LinearProgressIndicator(
                        color = accent,
                        trackColor = OledSurfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val leftText = when {
                    item.type == DownloadType.TORRENT && item.status == DownloadStatus.TORRENT_READY -> {
                        val filesCount = item.torrentMetadata?.files?.size ?: 0
                        val trCount = item.torrentMetadata?.trackers?.size ?: 0
                        "${FormatUtils.formatBytes(item.totalBytes)} • $filesCount file(s) • $trCount trackers"
                    }
                    item.type == DownloadType.HLS && item.segmentCount > 0 && item.status != DownloadStatus.COMPLETED ->
                        "${item.completedSegments}/${item.segmentCount} segs • ${FormatUtils.formatBytes(item.downloadedBytes)}"
                    item.totalBytes > 0L ->
                        "${FormatUtils.formatBytes(item.downloadedBytes)} / ${FormatUtils.formatBytes(item.totalBytes)}"
                    else -> FormatUtils.formatBytes(item.downloadedBytes)
                }
                Text(
                    text = leftText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val rightText = when {
                    item.status == DownloadStatus.DOWNLOADING ->
                        "${FormatUtils.formatSpeed(item.speedBytesPerSec)} • ETA ${FormatUtils.formatEta(item.etaSeconds)}"
                    item.status == DownloadStatus.COMPLETED -> item.subfolder.label
                    item.status == DownloadStatus.FAILED -> item.errorMessage.take(28)
                    else -> ""
                }
                if (rightText.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = rightText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.status == DownloadStatus.FAILED) ErrorRed else EmeraldBright
                    )
                }
            }
        }
    }
}

private sealed interface DownloadListEntry {
    val key: String

    data class Single(val item: DownloadItem) : DownloadListEntry {
        override val key: String get() = "item:${item.id}"
    }

    data class Folder(val name: String, val items: List<DownloadItem>) : DownloadListEntry {
        override val key: String get() = "folder:$name"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderCard(
    folderName: String,
    items: List<DownloadItem>,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPauseResumeFolder: () -> Unit
) {
    val totalCount = items.size
    val doneCount = items.count { it.status == DownloadStatus.COMPLETED }
    val activeCount = items.count { it.isActive }
    val failedCount = items.count { it.status == DownloadStatus.FAILED }
    val allCompleted = totalCount > 0 && doneCount == totalCount

    val totalBytes = items.sumOf { maxOf(it.totalBytes, if (it.status == DownloadStatus.COMPLETED) it.downloadedBytes else 0L) }
    val downloadedBytes = items.sumOf { if (it.status == DownloadStatus.COMPLETED && it.totalBytes > 0L) maxOf(it.downloadedBytes, it.totalBytes) else it.downloadedBytes }
    val combinedSpeed = items.filter { it.isActive }.sumOf { it.speedBytesPerSec }
    val combinedEta = if (combinedSpeed > 0L && totalBytes > downloadedBytes) {
        (totalBytes - downloadedBytes) / combinedSpeed
    } else -1L

    val folderStatusLabel = when {
        allCompleted -> "Completed"
        activeCount > 0 -> "Downloading"
        failedCount > 0 && doneCount + failedCount == totalCount -> "Failed"
        items.any { it.status == DownloadStatus.PAUSED } -> "Paused"
        failedCount > 0 -> "$failedCount failed"
        else -> "Queued"
    }

    val accent = when {
        allCompleted -> EmeraldPrimary
        activeCount > 0 -> EmeraldBright
        failedCount > 0 -> ErrorRed
        items.any { it.status == DownloadStatus.PAUSED } -> AmberWarning
        else -> MaterialTheme.colorScheme.secondary
    }

    val progress = when {
        allCompleted -> 1f
        totalBytes > 0L -> (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        totalCount > 0 -> (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) EmeraldContainer.copy(alpha = 0.35f) else OledSurfaceContainer,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) EmeraldPrimary else BorderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("download_folder_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() },
                        colors = CheckboxDefaults.colors(checkedColor = EmeraldPrimary, checkmarkColor = OledBackground)
                    )
                }
                IllustratedFileIcon(
                    category = FileCategory.OTHER,
                    isFolder = true,
                    isFailed = failedCount > 0 && doneCount + failedCount == totalCount,
                    size = 44.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TagChip(folderStatusLabel, accent.copy(alpha = 0.14f), accent)
                        TagChip("$doneCount/$totalCount", OledSurfaceContainerHigh, MaterialTheme.colorScheme.onBackground)
                        TagChip("Folder", OledSurfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (!allCompleted) {
                    IconButton(onClick = onPauseResumeFolder) {
                        Icon(
                            imageVector = if (activeCount > 0) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (activeCount > 0) "Pause folder" else "Resume folder",
                            tint = EmeraldBright
                        )
                    }
                }
            }

            if (!allCompleted) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = accent,
                    trackColor = OledSurfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val leftText = when {
                    totalBytes > 0L ->
                        "${FormatUtils.formatBytes(downloadedBytes)} / ${FormatUtils.formatBytes(totalBytes)}"
                    downloadedBytes > 0L ->
                        "${FormatUtils.formatBytes(downloadedBytes)} • $doneCount/$totalCount files"
                    else -> "$doneCount/$totalCount files"
                }
                Text(
                    text = leftText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val rightText = when {
                    activeCount > 0 && combinedEta > 0L ->
                        "${FormatUtils.formatSpeed(combinedSpeed)} • ETA ${FormatUtils.formatEta(combinedEta)}"
                    activeCount > 0 -> FormatUtils.formatSpeed(combinedSpeed)
                    allCompleted -> "Open folder"
                    else -> "Tap to view"
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = rightText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeCount > 0) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TagChip(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
