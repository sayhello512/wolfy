package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.WifiOff
import com.example.R
import com.example.data.DownloadFilter
import com.example.data.DownloadItem
import com.example.data.DownloadStatus
import com.example.data.FormatUtils
import com.example.ui.components.FileTypeVisuals
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.OledBackground
import com.example.ui.theme.OledSurfaceContainer
import com.example.ui.theme.OledSurfaceContainerHigh
import com.example.ui.theme.OledSurfaceContainerLow

@Composable
fun HomeScreen(
    clipboardUrl: String?,
    recentDownloads: List<DownloadItem>,
    isExtractingUrl: Boolean,
    onLoadClipboardUrl: (String) -> Unit,
    onDismissClipboard: () -> Unit,
    onSubmitUrl: (String) -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenMagnetDialog: () -> Unit,
    onPickTorrentFile: () -> Unit,
    onOpenBatchDialog: () -> Unit,
    onOpenDownloadsTab: () -> Unit,
    onOpenCategory: (DownloadFilter) -> Unit,
    onDownloadClick: (DownloadItem) -> Unit,
    onPauseResume: (DownloadItem) -> Unit
) {
    var urlText by rememberSaveable { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current
    val activeCount = recentDownloads.count { it.isActive }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBackground)
            .drawBehind {
                // Subtle emerald atmosphere glow in top-right corner
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EmeraldPrimary.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.06f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.85f, size.height * 0.06f)
                )
            }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Minimal Brand Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.wolfy_launcher_fg_1798452935811),
                            contentDescription = stringResource(R.string.cd_app_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Fast media & file downloads",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (activeCount > 0) {
                        Surface(
                            onClick = onOpenDownloadsTab,
                            shape = RoundedCornerShape(999.dp),
                            color = EmeraldContainer,
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("home_active_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldBright)
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = "$activeCount active",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldBright
                                )
                            }
                        }
                    }
                }
            }

            // 1-Tap Clipboard Link Banner
            item {
                AnimatedVisibility(
                    visible = !clipboardUrl.isNullOrBlank(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    val clip = clipboardUrl.orEmpty()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = EmeraldContainer.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clipboard_link_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Link in clipboard",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldBright
                                )
                                Text(
                                    text = clip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { onLoadClipboardUrl(clip) },
                                modifier = Modifier.testTag("clipboard_load_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_paste_load),
                                    color = EmeraldBright,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = onDismissClipboard,
                                modifier = Modifier.testTag("clipboard_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_dismiss),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Direct URL Input Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = OledSurfaceContainer,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Direct Link or Video Page",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        OutlinedTextField(
                            value = urlText,
                            onValueChange = { urlText = it },
                            placeholder = {
                                Text(
                                    text = "Paste HTTP, HLS (.m3u8), or magnet link",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = {
                                    if (urlText.isNotBlank()) onSubmitUrl(urlText)
                                }
                            ),
                            trailingIcon = {
                                if (urlText.isNotEmpty()) {
                                    IconButton(onClick = { urlText = "" }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            clipboardManager.getText()?.text?.trim()?.let {
                                                if (it.isNotBlank()) urlText = it
                                            }
                                        },
                                        modifier = Modifier.testTag("paste_url_icon_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentPaste,
                                            contentDescription = "Paste",
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldPrimary,
                                unfocusedBorderColor = BorderHairline,
                                focusedContainerColor = OledSurfaceContainerLow,
                                unfocusedContainerColor = OledSurfaceContainerLow,
                                cursorColor = EmeraldPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_url_input")
                        )

                        Button(
                            onClick = { onSubmitUrl(urlText) },
                            enabled = !isExtractingUrl && urlText.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = OledBackground,
                                disabledContainerColor = OledSurfaceContainerHigh,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("home_fetch_button")
                        ) {
                            if (isExtractingUrl) {
                                CircularProgressIndicator(
                                    color = OledBackground,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Inspecting link…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Grab & Download", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Quick Action Tiles
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "Browser",
                        icon = Icons.Rounded.Public,
                        accent = EmeraldPrimary,
                        onClick = onOpenBrowser,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_browser")
                    )
                    QuickActionTile(
                        title = "Magnet",
                        icon = Icons.Rounded.SatelliteAlt,
                        accent = IncognitoAccent,
                        onClick = onOpenMagnetDialog,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_magnet")
                    )
                    QuickActionTile(
                        title = ".torrent",
                        icon = Icons.Rounded.FolderOpen,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = onPickTorrentFile,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_torrent")
                    )
                    QuickActionTile(
                        title = "Batch",
                        icon = Icons.Rounded.PlaylistAdd,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenBatchDialog,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_batch")
                    )
                }
            }

            // Category Overview Tiles with live counts
            item {
                val activeCatCount = recentDownloads.count { FileTypeVisuals.matchesFilter(it, DownloadFilter.ACTIVE) }
                val doneCatCount = recentDownloads.count { FileTypeVisuals.matchesFilter(it, DownloadFilter.COMPLETED) }
                val videoCatCount = recentDownloads.count { FileTypeVisuals.matchesFilter(it, DownloadFilter.VIDEOS) }
                val musicCatCount = recentDownloads.count { FileTypeVisuals.matchesFilter(it, DownloadFilter.MUSIC) }
                val docsCatCount = recentDownloads.count { FileTypeVisuals.matchesFilter(it, DownloadFilter.DOCS) }
                val apkCatCount = recentDownloads.count { FileTypeVisuals.matchesFilter(it, DownloadFilter.APKS) }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Categories",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryCountTile("Active", activeCatCount, Icons.Rounded.Download, EmeraldBright, { onOpenCategory(DownloadFilter.ACTIVE) }, Modifier.weight(1f))
                        CategoryCountTile("Done", doneCatCount, Icons.Rounded.CheckCircle, EmeraldPrimary, { onOpenCategory(DownloadFilter.COMPLETED) }, Modifier.weight(1f))
                        CategoryCountTile("Videos", videoCatCount, Icons.Rounded.VideoFile, EmeraldPrimary, { onOpenCategory(DownloadFilter.VIDEOS) }, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryCountTile("Music", musicCatCount, Icons.Rounded.MusicNote, Color(0xFF38BDF8), { onOpenCategory(DownloadFilter.MUSIC) }, Modifier.weight(1f))
                        CategoryCountTile("Docs", docsCatCount, Icons.Rounded.Description, CyanAccent, { onOpenCategory(DownloadFilter.DOCS) }, Modifier.weight(1f))
                        CategoryCountTile("APKs", apkCatCount, Icons.Rounded.Android, EmeraldBright, { onOpenCategory(DownloadFilter.APKS) }, Modifier.weight(1f))
                    }
                }
            }

            // Recent Downloads Section Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Recent Downloads",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (recentDownloads.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenDownloadsTab,
                            modifier = Modifier.testTag("home_see_all_downloads")
                        ) {
                            Text("See all", color = EmeraldPrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (recentDownloads.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = OledSurfaceContainerLow,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "Ready to grab",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Paste a direct URL above or play a video inside the built-in Browser to capture streams automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(recentDownloads.take(6), key = { it.id }) { item ->
                    CompactDownloadRow(
                        item = item,
                        onClick = { onDownloadClick(item) },
                        onPauseResume = { onPauseResume(item) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = OledSurfaceContainer,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier.height(82.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryCountTile(
    label: String,
    count: Int,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = OledSurfaceContainer,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            }
            Column {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CompactDownloadRow(
    item: DownloadItem,
    onClick: () -> Unit,
    onPauseResume: () -> Unit
) {
    val visual = FileTypeVisuals.forItem(item)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = OledSurfaceContainer,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(visual.tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.pausedByNetwork) Icons.Rounded.WifiOff else visual.icon,
                    contentDescription = visual.badge,
                    tint = if (item.pausedByNetwork) AmberWarning else visual.tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val meta = when {
                    item.pausedByNetwork ->
                        "Waiting for internet • will auto-resume"
                    item.status == DownloadStatus.DOWNLOADING ->
                        "${visual.badge} • ${FormatUtils.formatSpeed(item.speedBytesPerSec)} • ${(item.progress * 100).toInt()}%"
                    item.status == DownloadStatus.COMPLETED ->
                        "${visual.badge} • ${FormatUtils.formatBytes(item.totalBytes)}"
                    item.status == DownloadStatus.TORRENT_READY ->
                        "Torrent • ${item.torrentMetadata?.trackers?.size ?: 0} trackers"
                    item.status == DownloadStatus.FAILED ->
                        "Failed • ${item.errorMessage.ifBlank { "Tap to inspect" }}"
                    else -> "${visual.badge} • ${item.status.label} • ${FormatUtils.formatBytes(item.downloadedBytes)}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.pausedByNetwork) AmberWarning else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) {
                TextButton(onClick = onPauseResume) {
                    Text(
                        text = if (item.status == DownloadStatus.DOWNLOADING) "Pause" else "Resume",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldBright
                    )
                }
            }
        }
    }
}
