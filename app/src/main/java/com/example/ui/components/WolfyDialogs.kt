package com.example.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CapturedStream
import com.example.data.DownloadItem
import com.example.data.DownloadStatus
import com.example.data.DownloadSubfolder
import com.example.data.DownloadType
import com.example.data.FormatUtils
import com.example.data.PendingDownloadRequest
import com.example.data.SubtitleTrack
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

@Composable
fun DownloadPreviewDialog(
    request: PendingDownloadRequest,
    defaultThreads: Int,
    onDismiss: () -> Unit,
    onConfirm: (fileName: String, subfolder: DownloadSubfolder, threads: Int, startImmediately: Boolean, referer: String?, userAgent: String?, selectedSubtitle: SubtitleTrack?) -> Unit
) {
    var fileName by remember(request.url, request.suggestedFileName) { mutableStateOf(request.suggestedFileName) }
    var selectedFolder by remember(request.url) { mutableStateOf(request.suggestedSubfolder) }
    var selectedThreads by remember(request.url) { mutableIntStateOf(defaultThreads.coerceIn(1, 16)) }
    var selectedSubtitle by remember(request.url) { mutableStateOf(request.selectedSubtitle) }
    var showAdvanced by remember { mutableStateOf(false) }
    var referer by remember(request.url) { mutableStateOf(request.referer) }
    var userAgent by remember(request.url) { mutableStateOf(request.userAgent) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OledSurfaceContainer,
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("download_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (request.type == DownloadType.TORRENT) "Torrent Preview" else "New Download",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cd_close))
                    }
                }

                // Live Media Summary Pill Row
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = OledSurfaceContainerLow,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                InfoPill(
                                    request.type.label,
                                    if (request.type == DownloadType.TORRENT) IncognitoContainer else EmeraldContainer,
                                    if (request.type == DownloadType.TORRENT) IncognitoAccent else EmeraldBright
                                )
                                if (request.qualityLabel.isNotBlank()) {
                                    InfoPill(request.qualityLabel, OledSurfaceContainerHigh, MaterialTheme.colorScheme.onBackground)
                                }
                                if (request.segmentCount > 0) {
                                    InfoPill("${request.segmentCount} segs", OledSurfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            val sizeLine = when {
                                request.isProbing -> "Probing size & headers…"
                                request.sizeBytes > 0L ->
                                    (if (request.isEstimatedSize) "~" else "") + FormatUtils.formatBytes(request.sizeBytes) +
                                        if (request.supportsRanges) " • Resumable" else ""
                                else -> "Size unknown"
                            }
                            Text(sizeLine, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (request.isProbing) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = EmeraldBright, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("Filename") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = BorderHairline,
                        focusedContainerColor = OledSurfaceContainerLow,
                        unfocusedContainerColor = OledSurfaceContainerLow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preview_filename_input")
                )

                Text("Save to folder", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DownloadSubfolder.entries.forEach { folder ->
                        val selected = folder == selectedFolder
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFolder = folder },
                            label = { Text(folder.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldContainer,
                                selectedLabelColor = EmeraldBright,
                                containerColor = OledSurfaceContainerLow
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = BorderHairline,
                                selectedBorderColor = EmeraldPrimary
                            ),
                            modifier = Modifier.testTag("preview_folder_${folder.name.lowercase()}")
                        )
                    }
                }

                if (request.type != DownloadType.TORRENT) {
                    Text("Connections (threads)", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 4, 8, 16).forEach { count ->
                            val selected = selectedThreads == count
                            FilterChip(
                                selected = selected,
                                onClick = { selectedThreads = count },
                                label = { Text("${count}x") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = BorderHairline,
                                    selectedBorderColor = EmeraldPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("preview_threads_${count}x")
                            )
                        }
                    }

                    if (request.availableSubtitles.isNotEmpty()) {
                        Text("Subtitle (optional • saves .srt beside video)", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val noneSelected = selectedSubtitle == null
                            FilterChip(
                                selected = noneSelected,
                                onClick = { selectedSubtitle = null },
                                label = { Text("None", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = noneSelected,
                                    borderColor = BorderHairline,
                                    selectedBorderColor = EmeraldPrimary
                                ),
                                modifier = Modifier.testTag("preview_subtitle_none")
                            )
                            request.availableSubtitles.forEach { sub ->
                                val isSubSelected = selectedSubtitle?.url == sub.url
                                FilterChip(
                                    selected = isSubSelected,
                                    onClick = { selectedSubtitle = sub },
                                    label = {
                                        Text(
                                            sub.name.ifBlank { sub.language.uppercase().ifBlank { "Sub" } },
                                            maxLines = 1
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldContainer,
                                        selectedLabelColor = EmeraldBright,
                                        containerColor = OledSurfaceContainerLow
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isSubSelected,
                                        borderColor = BorderHairline,
                                        selectedBorderColor = EmeraldPrimary
                                    ),
                                    modifier = Modifier.testTag("preview_subtitle_${sub.language.ifBlank { "sub" }}")
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Advanced Headers",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = referer,
                                onValueChange = { referer = it },
                                label = { Text("Referer") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = userAgent,
                                onValueChange = { userAgent = it },
                                label = { Text("User-Agent") },
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    Text(
                        text = "${request.torrentMetadata?.files?.size ?: 0} file(s) • ${request.torrentMetadata?.trackers?.size ?: 0} tracker(s). Wolfy inspects full torrent metadata and lets you hand off the magnet link to a P2P client.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("preview_cancel_button")
                    ) {
                        Text(stringResource(R.string.action_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (request.type != DownloadType.TORRENT) {
                        OutlinedButton(
                            onClick = {
                                onConfirm(
                                    fileName,
                                    selectedFolder,
                                    selectedThreads,
                                    false,
                                    referer.takeIf { it.isNotBlank() },
                                    userAgent.takeIf { it.isNotBlank() },
                                    selectedSubtitle
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_add_paused_button")
                        ) {
                            Text("Paused", color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
                        }
                    }
                    Button(
                        onClick = {
                            onConfirm(
                                fileName,
                                selectedFolder,
                                selectedThreads,
                                true,
                                referer.takeIf { it.isNotBlank() },
                                userAgent.takeIf { it.isNotBlank() },
                                selectedSubtitle
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (request.type == DownloadType.TORRENT) IncognitoAccent else EmeraldPrimary,
                            contentColor = OledBackground
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("preview_start_button")
                    ) {
                        Text(
                            if (request.type == DownloadType.TORRENT) "Save" else "Start",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPreviewDialog(
    stream: CapturedStream,
    onDismiss: () -> Unit,
    onDownload: (CapturedStream) -> Unit
) {
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isBuffering by remember { mutableStateOf(true) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = OledSurfaceContainer,
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stream.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cd_close))
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                videoViewRef = this
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                val headers = buildMap {
                                    if (stream.referer.isNotBlank()) put("Referer", stream.referer)
                                    if (stream.cookies.isNotBlank()) put("Cookie", stream.cookies)
                                    if (stream.userAgent.isNotBlank()) put("User-Agent", stream.userAgent)
                                }
                                runCatching {
                                    setVideoURI(Uri.parse(stream.url), headers)
                                }.onFailure {
                                    errorMsg = it.message ?: "Unable to preview stream"
                                    isBuffering = false
                                }
                                setOnPreparedListener {
                                    isBuffering = false
                                    start()
                                }
                                setOnErrorListener { _, what, extra ->
                                    isBuffering = false
                                    errorMsg = "Preview unavailable (code $what/$extra). You can still download the stream."
                                    true
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isBuffering && errorMsg == null) {
                        CircularProgressIndicator(color = EmeraldBright)
                    }
                    if (errorMsg != null) {
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = listOfNotNull(
                            stream.formatLabel,
                            stream.qualityLabel.takeIf { it.isNotBlank() },
                            FormatUtils.formatDuration(stream.durationSec).takeIf { it.isNotBlank() },
                            if (stream.sizeBytes > 0L) FormatUtils.formatBytes(stream.sizeBytes) else null
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            onDismiss()
                            onDownload(stream)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = OledBackground)
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadInspectorSheet(
    item: DownloadItem,
    onDismiss: () -> Unit,
    onPauseResume: () -> Unit,
    onCancelDownload: () -> Unit,
    onRefreshLink: () -> Unit,
    onUpdateLink: (String) -> Unit,
    onRedownload: () -> Unit,
    onRename: (String) -> Unit,
    onOpenFile: () -> Unit,
    onShareFile: () -> Unit,
    onDelete: (Boolean) -> Unit
) {
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember(item.fileName) { mutableStateOf(item.fileName) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showUpdateLinkDialog by remember { mutableStateOf(false) }
    var updatedUrlText by remember(item.url) { mutableStateOf(item.url) }
    val clipboard = LocalClipboardManager.current

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBottomPadding = rememberSheetBottomPadding()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = OledSurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = sheetBottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(item.fileName, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                text = (if (item.pausedByNetwork) "Waiting for internet (auto-resume)" else item.status.label) +
                    " • ${FormatUtils.formatBytes(item.downloadedBytes)}" +
                    if (item.totalBytes > 0L) " / ${FormatUtils.formatBytes(item.totalBytes)}" else "",
                style = MaterialTheme.typography.labelMedium,
                color = EmeraldBright
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.status == DownloadStatus.COMPLETED) {
                    ActionButton("Open", Icons.AutoMirrored.Rounded.OpenInNew, EmeraldPrimary, onOpenFile, Modifier.weight(1f))
                    ActionButton("Share", Icons.Rounded.Share, MaterialTheme.colorScheme.secondary, onShareFile, Modifier.weight(1f))
                } else {
                    ActionButton(
                        if (item.isActive) "Pause" else "Resume",
                        if (item.isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        EmeraldPrimary,
                        onPauseResume,
                        Modifier.weight(1f)
                    )
                    ActionButton("Cancel", Icons.Rounded.Close, ErrorRed, onCancelDownload, Modifier.weight(1f))
                }
                ActionButton("Rename", Icons.Rounded.DriveFileRenameOutline, MaterialTheme.colorScheme.onBackground, { showRenameDialog = true }, Modifier.weight(1f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionButton("Show Link", Icons.Rounded.Link, MaterialTheme.colorScheme.secondary, { showLinkDialog = true }, Modifier.weight(1f))
                ActionButton("Update Link", Icons.Rounded.Edit, MaterialTheme.colorScheme.tertiary, { showUpdateLinkDialog = true }, Modifier.weight(1f))
                ActionButton("Refresh", Icons.Rounded.Refresh, EmeraldBright, onRefreshLink, Modifier.weight(1f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionButton("Redownload", Icons.Rounded.Replay, MaterialTheme.colorScheme.secondary, onRedownload, Modifier.weight(1f))
                ActionButton("Delete", Icons.Rounded.DeleteOutline, ErrorRed, { onDelete(true) }, Modifier.weight(1f))
            }

            HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 4.dp))
            Text("Properties", style = MaterialTheme.typography.titleSmall)

            PropertyRow("Type", item.type.label)
            PropertyRow("Folder", "Downloads/${item.subfolder.folderName}")
            PropertyRow("Threads", if (item.usedSingleStreamFallback) "1x (429/503 fallback)" else "${item.threads}x")
            if (item.qualityLabel.isNotBlank()) PropertyRow("Quality", item.qualityLabel)
            PropertyRow("MIME", item.mimeType)
            if (item.errorMessage.isNotBlank()) PropertyRow("Note", item.errorMessage)
            PropertyRow("Source URL", item.url)
            if (item.referer.isNotBlank()) PropertyRow("Referer", item.referer)
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = OledSurfaceContainer,
            title = { Text("Rename file") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.isNotBlank()) onRename(renameText)
                    showRenameDialog = false
                }) { Text("Save", color = EmeraldBright) }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            containerColor = OledSurfaceContainer,
            title = { Text("Download Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = item.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (item.referer.isNotBlank()) {
                        Text(
                            text = "Referer: ${item.referer}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(item.url))
                    showLinkDialog = false
                }) { Text("Copy Link", color = EmeraldBright) }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("Close") }
            }
        )
    }

    if (showUpdateLinkDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateLinkDialog = false },
            containerColor = OledSurfaceContainer,
            title = { Text("Update Download Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a fresh URL to resume this download from where it stopped.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = updatedUrlText,
                        onValueChange = { updatedUrlText = it },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (updatedUrlText.isNotBlank()) {
                        onUpdateLink(updatedUrlText.trim())
                    }
                    showUpdateLinkDialog = false
                }) { Text("Update & Resume", color = EmeraldBright) }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateLinkDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentDetailsSheet(
    item: DownloadItem,
    onDismiss: () -> Unit,
    onOpenExternalMagnet: (String) -> Unit,
    onDelete: () -> Unit
) {
    val meta = item.torrentMetadata ?: return
    val clipboard = LocalClipboardManager.current

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBottomPadding = rememberSheetBottomPadding()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = OledSurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = sheetBottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SatelliteAlt, null, tint = IncognitoAccent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(meta.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            PropertyRow("Info Hash", meta.infoHash)
            PropertyRow("Total Size", if (meta.totalBytes > 0L) FormatUtils.formatBytes(meta.totalBytes) else "Unknown")
            if (meta.pieceLength > 0L) PropertyRow("Piece Length", FormatUtils.formatBytes(meta.pieceLength))
            if (meta.comment.isNotBlank()) PropertyRow("Comment", meta.comment)
            if (meta.createdBy.isNotBlank()) PropertyRow("Created By", meta.createdBy)

            Text("Files (${meta.files.size})", style = MaterialTheme.typography.titleSmall)
            if (meta.files.isEmpty()) {
                Text("Magnet link metadata only (no file tree included yet).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(meta.files) { f ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(f.path, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(FormatUtils.formatBytes(f.lengthBytes), style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                        }
                    }
                }
            }

            if (meta.trackers.isNotEmpty()) {
                Text("Trackers (${meta.trackers.size})", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = meta.trackers.take(6).joinToString("\n"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { clipboard.setText(AnnotatedString(meta.magnetUri)) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Magnet")
                }
                Button(
                    onClick = { onOpenExternalMagnet(meta.magnetUri) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IncognitoAccent, contentColor = OledBackground),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Client")
                }
            }
            TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Remove from list", color = ErrorRed)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
fun MagnetInputDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledSurfaceContainer,
        icon = { Icon(Icons.Rounded.SatelliteAlt, null, tint = IncognitoAccent) },
        title = { Text("Add Magnet Link") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("magnet:?xt=urn:btih:…") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onSubmit(text)
                onDismiss()
            }) { Text("Inspect", color = IncognitoAccent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BatchGrabberDialog(
    defaultSubfolder: DownloadSubfolder,
    defaultThreads: Int,
    onDismiss: () -> Unit,
    onSubmit: (String, DownloadSubfolder, Int) -> Unit
) {
    var rawUrls by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf(defaultSubfolder) }
    var threads by remember { mutableIntStateOf(defaultThreads) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledSurfaceContainer,
        title = { Text("Batch Link Grabber") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Paste one HTTP/HTTPS or magnet link per line.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = rawUrls,
                    onValueChange = { rawUrls = it },
                    placeholder = { Text("https://example.com/a.mp4\nhttps://example.com/b.mp4") },
                    minLines = 4,
                    maxLines = 7,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DownloadSubfolder.entries.forEach { f ->
                        FilterChip(
                            selected = folder == f,
                            onClick = { folder = f },
                            label = { Text(f.label, maxLines = 1) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 4, 8, 16).forEach { n ->
                        FilterChip(
                            selected = threads == n,
                            onClick = { threads = n },
                            label = { Text("${n}x") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSubmit(rawUrls, folder, threads)
                onDismiss()
            }) { Text("Queue All", color = EmeraldBright) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ActionButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = OledSurfaceContainerLow,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier.height(64.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun InfoPill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
