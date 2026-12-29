package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.CapturedStream
import com.example.data.DownloadItem
import com.example.data.DownloadSubfolder
import com.example.data.DownloadType
import com.example.data.FormatUtils
import com.example.engine.LinkExtractor
import com.example.engine.NewPipeEngine
import com.example.engine.PlatformExtractors
import com.example.engine.PlaylistEntry
import com.example.engine.TorrentManager
import com.example.engine.YtDlpEngine
import com.example.ui.components.rememberSheetBottomPadding
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.OledBackground
import com.example.ui.theme.OledSurfaceContainer
import com.example.ui.theme.OledSurfaceContainerHigh
import com.example.ui.theme.OledSurfaceContainerLow
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.WolfyPalettes
import com.example.ui.theme.WolfyTheme
import com.example.ui.theme.applyWolfyThemePalette
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * SnapTube-style translucent floating share popup.
 * Handles ACTION_SEND (text/plain) directly over YouTube/Facebook/Chrome without
 * switching away from the calling app, then finishes immediately after enqueueing.
 */
class SharePopupActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = WolfyAppContainer.get(applicationContext)
        val activeTheme = container.browserStore.loadSettings().appTheme
        applyWolfyThemePalette(activeTheme)
        val palette = WolfyPalettes.forTheme(activeTheme)
        val navColor = palette.background.toArgb()
        enableEdgeToEdge(
            statusBarStyle = if (palette.isLight) {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            } else {
                SystemBarStyle.dark(Color.TRANSPARENT)
            },
            navigationBarStyle = if (palette.isLight) {
                SystemBarStyle.light(navColor, navColor)
            } else {
                SystemBarStyle.dark(navColor)
            }
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        @Suppress("DEPRECATION")
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
        @Suppress("DEPRECATION")
        window.navigationBarColor = navColor
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = palette.isLight
            isAppearanceLightNavigationBars = palette.isLight
        }

        val sharedText = buildString {
            intent?.getStringExtra(Intent.EXTRA_TEXT)?.let { append(it).append('\n') }
            intent?.getStringExtra(Intent.EXTRA_SUBJECT)?.let { append(it) }
        }.trim()

        val extractedMagnet = Regex("""magnet:\?[^\s]+""", RegexOption.IGNORE_CASE).find(sharedText)?.value
        val extractedUrl = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE).find(sharedText)?.value

        if (extractedMagnet == null && extractedUrl == null) {
            Toast.makeText(this, "No downloadable link found in shared text", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setContent {
            WolfyTheme(appTheme = activeTheme) {
                FloatingShareOverlay(
                    container = container,
                    magnetUri = extractedMagnet,
                    targetUrl = extractedUrl.orEmpty(),
                    onDismiss = { finish() },
                    onOpenApp = {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                        }
                        startActivity(openIntent)
                        finish()
                    },
                    onOpenInBrowser = { url ->
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            putExtra(MainActivity.EXTRA_OPEN_BROWSER_URL, url)
                            addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                            )
                        }
                        startActivity(openIntent)
                        finish()
                    },
                    onStarted = { message ->
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                        finish()
                    }
                )
            }
        }
    }
}

private sealed interface SharePopupState {
    data object Loading : SharePopupState
    data class Ready(val streams: List<CapturedStream>, val isMagnet: Boolean = false) : SharePopupState
    data class PlaylistReady(val title: String, val entries: List<PlaylistEntry>) : SharePopupState
    data class Unavailable(val url: String, val message: String) : SharePopupState
}

@Composable
private fun FloatingShareOverlay(
    container: WolfyAppContainer,
    magnetUri: String?,
    targetUrl: String,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onStarted: (String) -> Unit
) {
    val sheetBottom = rememberSheetBottomPadding(extraBottom = 16.dp)
    val defaultSettings = container.downloadEngine.settings.value
    var state by remember { mutableStateOf<SharePopupState>(SharePopupState.Loading) }
    val liveStreams = remember { mutableStateListOf<CapturedStream>() }
    val subtitleTracks = remember { mutableStateListOf<com.example.data.SubtitleTrack>() }
    var selectedSubtitle by remember { mutableStateOf<com.example.data.SubtitleTrack?>(null) }
    var selectedIndex by remember { mutableIntStateOf(0) }
    var fileName by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf(defaultSettings.defaultSubfolder) }

    LaunchedEffect(magnetUri, targetUrl) {
        if (magnetUri != null) {
            TorrentManager.parseMagnetUri(magnetUri)
                .onSuccess { meta ->
                    val pseudoStream = CapturedStream(
                        url = magnetUri,
                        pageUrl = magnetUri,
                        title = meta.name,
                        mimeType = "application/x-bittorrent",
                        formatLabel = "TORRENT",
                        qualityLabel = "Magnet",
                        sizeBytes = meta.totalBytes,
                        isProbing = false
                    )
                    liveStreams.clear()
                    liveStreams.add(pseudoStream)
                    fileName = FormatUtils.sanitizeFileName(meta.name, "")
                    selectedFolder = DownloadSubfolder.WOLFY
                    state = SharePopupState.Ready(listOf(pseudoStream), isMagnet = true)
                }
                .onFailure {
                    state = SharePopupState.Unavailable(magnetUri, it.message ?: "Invalid magnet link")
                }
            return@LaunchedEffect
        }

        val isYouTube = PlatformExtractors.isYouTubeUrl(targetUrl)
        if (isYouTube && NewPipeEngine.isPlaylistUrl(targetUrl)) {
            val playlist = withTimeoutOrNull(12_000L) {
                NewPipeEngine.extractPlaylist(container.downloadEngine.httpClient, targetUrl)
            }
            if (playlist != null && playlist.entries.isNotEmpty()) {
                selectedFolder = DownloadSubfolder.VIDEOS
                state = SharePopupState.PlaylistReady(playlist.title, playlist.entries)
                return@LaunchedEffect
            }
            state = SharePopupState.Unavailable(
                targetUrl,
                "Could not load YouTube playlist items. Open it in Wolfy Browser or try again."
            )
            return@LaunchedEffect
        }

        val fastInspected = if (isYouTube) {
            // 1. Fast SnapTube-style NewPipeExtractor first (~1-2s, pure JVM)
            withTimeoutOrNull(10_000L) {
                NewPipeEngine.extractStreams(container.downloadEngine.httpClient, targetUrl)
            }.orEmpty()
        } else {
            withTimeoutOrNull(6_000L) {
                LinkExtractor.inspectUrl(container.downloadEngine.httpClient, targetUrl)
            }.orEmpty().filterNot {
                LinkExtractor.isHtmlEmbedOrPlayerUrl(it.url) || LinkExtractor.isHtmlMimeType(it.mimeType)
            }
        }

        val inspected = if (fastInspected.isNotEmpty()) {
            fastInspected
        } else {
            // 2. Fallback to yt-dlp only when NewPipe / fast extractor fails
            withTimeoutOrNull(25_000L) {
                YtDlpEngine.extractStreams(container.contextForYtDlp(), targetUrl)
            }.orEmpty()
        }

        val videoStreams = inspected.filterNot { it.isSubtitle }
        val discoveredSubs = buildList {
            videoStreams.forEach { addAll(it.availableSubtitles) }
            inspected.filter { it.isSubtitle }.forEach { s ->
                add(
                    com.example.data.SubtitleTrack(
                        url = s.url,
                        name = s.languageName.ifBlank { s.qualityLabel.ifBlank { "Subtitle" } },
                        language = s.language,
                        mimeType = s.mimeType.ifBlank { "text/vtt" },
                        isHls = s.isHls,
                        segmentCount = s.segmentCount,
                        durationSec = s.durationSec
                    )
                )
            }
        }.distinctBy { it.url }

        val displayStreams = if (videoStreams.isNotEmpty()) videoStreams else inspected

        if (displayStreams.isEmpty()) {
            val message = when {
                PlatformExtractors.isYouTubeUrl(targetUrl) ->
                    "YouTube protects direct streams with bot checks. Open in Wolfy Browser or use a supported link."
                PlatformExtractors.isSocialVideoPlatform(targetUrl) ->
                    "No direct media stream could be extracted from this page (or request timed out). Open it in Wolfy Browser and tap Play to capture."
                else ->
                    "This link returned a webpage or timed out instead of a downloadable file."
            }
            state = SharePopupState.Unavailable(targetUrl, message)
            return@LaunchedEffect
        }

        liveStreams.clear()
        liveStreams.addAll(displayStreams)
        subtitleTracks.clear()
        subtitleTracks.addAll(discoveredSubs)
        selectedSubtitle = null
        selectedIndex = 0
        val first = displayStreams.first()
        fileName = suggestFileNameFor(first)
        selectedFolder = FormatUtils.guessSubfolder(fileName, first.mimeType, defaultSettings.defaultSubfolder)
        state = SharePopupState.Ready(displayStreams)

        // Probe real sizes asynchronously without blocking the popup
        val semaphore = Semaphore(4)
        inspected.filter { it.isProbing }.forEach { target ->
            launch {
                semaphore.withPermit {
                    val probe = runCatching {
                        withTimeoutOrNull(6_000L) {
                            container.downloadEngine.probeMediaMeta(
                                target.url, target.referer, target.cookies, target.userAgent
                            )
                        }
                    }.getOrNull()
                    val idx = liveStreams.indexOfFirst { it.id == target.id }
                    if (idx >= 0) {
                        if (probe != null && LinkExtractor.isHtmlMimeType(probe.mimeType)) {
                            liveStreams.removeAt(idx)
                            if (liveStreams.isEmpty()) {
                                state = SharePopupState.Unavailable(
                                    targetUrl,
                                    "Server returned a webpage instead of a media file."
                                )
                            } else if (selectedIndex >= liveStreams.size) {
                                selectedIndex = 0
                            }
                        } else {
                            val current = liveStreams[idx]
                            val newSize = if ((probe?.contentLength ?: -1L) > 0L) probe!!.contentLength else current.sizeBytes
                            val newMime = probe?.mimeType?.takeIf { it.isNotBlank() } ?: current.mimeType
                            liveStreams[idx] = current.copy(
                                sizeBytes = newSize,
                                mimeType = newMime,
                                isEstimatedSize = (probe?.isHls == true || current.isHls) && newSize > 0L,
                                isProbing = false
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.52f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = OledSurfaceContainer,
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = sheetBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Wolfy Quick Download",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = onOpenApp, modifier = Modifier.testTag("share_popup_open_app")) {
                        Text("Open App", color = EmeraldBright, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("share_popup_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                when (val s = state) {
                    is SharePopupState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(
                                color = EmeraldBright,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text("Inspecting shared link…", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = targetUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    is SharePopupState.Unavailable -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = OledSurfaceContainerLow,
                            border = BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        s.url,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Cancel", color = MaterialTheme.colorScheme.onBackground)
                            }
                            if (s.url.startsWith("http://", true) || s.url.startsWith("https://", true)) {
                                Button(
                                    onClick = { onOpenInBrowser(s.url) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPrimary,
                                        contentColor = OledBackground
                                    ),
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .height(48.dp)
                                        .testTag("share_popup_open_browser")
                                ) {
                                    Icon(Icons.Rounded.OpenInBrowser, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open in Browser", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }

                    is SharePopupState.PlaylistReady -> {
                        val checked = remember(s.entries) {
                            mutableStateListOf<Boolean>().apply { repeat(s.entries.size) { add(true) } }
                        }
                        var qualityChoice by remember { mutableStateOf("720p") }
                        var saveInFolder by remember { mutableStateOf(true) }
                        var playlistFolderName by remember(s.title) { mutableStateOf(s.title) }
                        val selectedCount = checked.count { it }
                        val allChecked = selectedCount == s.entries.size && s.entries.isNotEmpty()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${s.entries.size} videos • $selectedCount selected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldBright
                                )
                            }
                            TextButton(onClick = {
                                val next = !allChecked
                                for (i in checked.indices) checked[i] = next
                            }) {
                                Text(if (allChecked) "None" else "Select All", color = EmeraldBright)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("1080p", "720p", "480p", "360p", "Audio").forEach { q ->
                                val selected = qualityChoice == q
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        qualityChoice = q
                                        selectedFolder = if (q == "Audio") DownloadSubfolder.MUSIC else DownloadSubfolder.VIDEOS
                                    },
                                    label = { Text(q, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldContainer,
                                        selectedLabelColor = EmeraldBright,
                                        containerColor = OledSurfaceContainerLow
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = saveInFolder,
                                onClick = { saveInFolder = true },
                                label = { Text("Playlist folder", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                )
                            )
                            FilterChip(
                                selected = !saveInFolder,
                                onClick = { saveInFolder = false },
                                label = { Text("Separate files", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                )
                            )
                        }

                        if (saveInFolder) {
                            OutlinedTextField(
                                value = playlistFolderName,
                                onValueChange = { playlistFolderName = it },
                                label = { Text("Playlist folder name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldPrimary,
                                    unfocusedBorderColor = BorderHairline
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = !allChecked
                                    for (i in checked.indices) checked[i] = next
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = allChecked,
                                onCheckedChange = { next ->
                                    for (i in checked.indices) checked[i] = next
                                },
                                colors = CheckboxDefaults.colors(checkedColor = EmeraldPrimary, checkmarkColor = OledBackground)
                            )
                            Text(
                                text = "Select all ($selectedCount/${s.entries.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(s.entries, key = { idx, e -> "${idx}_${e.url}" }) { idx, entry ->
                                val isChecked = checked.getOrElse(idx) { false }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = OledSurfaceContainerLow,
                                    border = BorderStroke(1.dp, if (isChecked) EmeraldPrimary else BorderHairline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { if (idx in checked.indices) checked[idx] = !checked[idx] }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { c -> if (idx in checked.indices) checked[idx] = c },
                                            colors = CheckboxDefaults.colors(checkedColor = EmeraldPrimary, checkmarkColor = OledBackground)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (entry.durationSec > 0L) {
                                                Text(
                                                    FormatUtils.formatDuration(entry.durationSec.toDouble()),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Cancel", color = MaterialTheme.colorScheme.onBackground)
                            }
                            Button(
                                onClick = {
                                    val isAudio = qualityChoice == "Audio"
                                    val ext = if (isAudio) "m4a" else "mp4"
                                    val h = qualityChoice.removeSuffix("p").toIntOrNull() ?: 720
                                    val formatId = if (isAudio) {
                                        "bestaudio[ext=m4a]/bestaudio"
                                    } else {
                                        "bestvideo[height<=$h][ext=mp4]+bestaudio[ext=m4a]/best[height<=$h][ext=mp4]/best[height<=$h]"
                                    }
                                    val subdir = if (saveInFolder) {
                                        FormatUtils.sanitizeFileName(playlistFolderName.ifBlank { s.title }, "").take(60)
                                    } else ""
                                    var queued = 0
                                    val padWidth = if (selectedCount >= 100) 3 else 2
                                    s.entries.forEachIndexed { idx, entry ->
                                        if (checked.getOrElse(idx) { false }) {
                                            queued++
                                            val prefix = if (saveInFolder) "${queued.toString().padStart(padWidth, '0')} - " else ""
                                            val fName = FormatUtils.ensureExtension(
                                                FormatUtils.sanitizeFileName("$prefix${entry.title}", ext),
                                                ext
                                            )
                                            container.downloadEngine.enqueueDownload(
                                                DownloadItem(
                                                    url = entry.url,
                                                    fileName = fName,
                                                    subfolder = selectedFolder,
                                                    type = DownloadType.YTDLP,
                                                    mimeType = if (isAudio) "audio/mp4" else "video/mp4",
                                                    qualityLabel = qualityChoice,
                                                    pageUrl = entry.url,
                                                    ytDlpFormatId = formatId,
                                                    customSubdir = subdir
                                                ),
                                                startImmediately = true
                                            )
                                        }
                                    }
                                    onStarted("Queued $queued video${if (queued == 1) "" else "s"} from playlist")
                                },
                                enabled = selectedCount > 0,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = OledBackground
                                ),
                                modifier = Modifier
                                    .weight(1.6f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download ($selectedCount)", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }

                    is SharePopupState.Ready -> {
                        val activeStream = liveStreams.getOrNull(selectedIndex) ?: liveStreams.firstOrNull()
                        if (activeStream != null) {
                            val videoIndices = liveStreams.indices.filter { !liveStreams[it].isAudio }
                            val audioIndices = liveStreams.indices.filter { liveStreams[it].isAudio }
                            if (liveStreams.size > 1) {
                                if (videoIndices.isNotEmpty()) {
                                    Text("Video", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        itemsIndexed(videoIndices, key = { _, streamIdx -> "v_${liveStreams[streamIdx].id}" }) { _, streamIdx ->
                                            val stream = liveStreams[streamIdx]
                                            val isSelected = streamIdx == selectedIndex
                                            val sizeLabel = if (stream.sizeBytes > 0L) {
                                                " • ${(if (stream.isEstimatedSize) "~" else "")}${FormatUtils.formatBytes(stream.sizeBytes)}"
                                            } else ""
                                            val chipLabel = buildString {
                                                append(stream.qualityLabel.ifBlank { stream.formatLabel })
                                                if (stream.qualityLabel.isNotBlank() && !stream.qualityLabel.equals(stream.formatLabel, true)) {
                                                    append(" ")
                                                    append(stream.formatLabel)
                                                }
                                                append(sizeLabel)
                                            }
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    selectedIndex = streamIdx
                                                    fileName = suggestFileNameFor(stream)
                                                    selectedFolder = FormatUtils.guessSubfolder(fileName, stream.mimeType, defaultSettings.defaultSubfolder)
                                                },
                                                label = { Text(chipLabel, maxLines = 1) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = EmeraldContainer,
                                                    selectedLabelColor = EmeraldBright,
                                                    containerColor = OledSurfaceContainerLow
                                                ),
                                                border = FilterChipDefaults.filterChipBorder(
                                                    enabled = true,
                                                    selected = isSelected,
                                                    borderColor = BorderHairline,
                                                    selectedBorderColor = EmeraldPrimary
                                                )
                                            )
                                        }
                                    }
                                }
                                if (audioIndices.isNotEmpty()) {
                                    Text("Audio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        itemsIndexed(audioIndices, key = { _, streamIdx -> "a_${liveStreams[streamIdx].id}" }) { _, streamIdx ->
                                            val stream = liveStreams[streamIdx]
                                            val isSelected = streamIdx == selectedIndex
                                            val sizeLabel = if (stream.sizeBytes > 0L) {
                                                " • ${(if (stream.isEstimatedSize) "~" else "")}${FormatUtils.formatBytes(stream.sizeBytes)}"
                                            } else ""
                                            val chipLabel = buildString {
                                                append(stream.qualityLabel.ifBlank { stream.formatLabel })
                                                if (stream.qualityLabel.isNotBlank() && !stream.qualityLabel.equals(stream.formatLabel, true)) {
                                                    append(" ")
                                                    append(stream.formatLabel)
                                                }
                                                append(sizeLabel)
                                            }
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    selectedIndex = streamIdx
                                                    fileName = suggestFileNameFor(stream)
                                                    selectedFolder = DownloadSubfolder.MUSIC
                                                },
                                                label = { Text(chipLabel, maxLines = 1) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = EmeraldContainer,
                                                    selectedLabelColor = EmeraldBright,
                                                    containerColor = OledSurfaceContainerLow
                                                ),
                                                border = FilterChipDefaults.filterChipBorder(
                                                    enabled = true,
                                                    selected = isSelected,
                                                    borderColor = BorderHairline,
                                                    selectedBorderColor = EmeraldPrimary
                                                )
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = OledSurfaceContainerLow,
                                    border = BorderStroke(1.dp, BorderHairline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = EmeraldContainer) {
                                            Text(
                                                activeStream.formatLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldBright,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (activeStream.qualityLabel.isNotBlank() && !activeStream.qualityLabel.equals(activeStream.formatLabel, true)) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = OledSurfaceContainerHigh) {
                                                Text(
                                                    activeStream.qualityLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        if (activeStream.isProbing) {
                                            CircularProgressIndicator(strokeWidth = 1.5.dp, color = EmeraldBright, modifier = Modifier.size(12.dp))
                                        } else if (activeStream.sizeBytes > 0L) {
                                            Text(
                                                (if (activeStream.isEstimatedSize) "~" else "") + FormatUtils.formatBytes(activeStream.sizeBytes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = fileName,
                                onValueChange = { fileName = it },
                                label = { Text("File name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = EmeraldPrimary,
                                    unfocusedBorderColor = BorderHairline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DownloadSubfolder.entries.forEach { folder ->
                                    val selected = selectedFolder == folder
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedFolder = folder },
                                        label = { Text(folder.label, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = EmeraldContainer,
                                            selectedLabelColor = EmeraldBright,
                                            containerColor = OledSurfaceContainerLow
                                        )
                                    )
                                }
                            }

                            if (subtitleTracks.isNotEmpty() && !s.isMagnet) {
                                Text("Subtitle (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedSubtitle == null,
                                        onClick = { selectedSubtitle = null },
                                        label = { Text("None", maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = EmeraldContainer,
                                            selectedLabelColor = EmeraldBright,
                                            containerColor = OledSurfaceContainerLow
                                        )
                                    )
                                    subtitleTracks.forEach { sub ->
                                        val isSubSelected = selectedSubtitle?.url == sub.url
                                        FilterChip(
                                            selected = isSubSelected,
                                            onClick = { selectedSubtitle = sub },
                                            label = { Text(sub.name, maxLines = 1) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = EmeraldContainer,
                                                selectedLabelColor = EmeraldBright,
                                                containerColor = OledSurfaceContainerLow
                                            )
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, BorderHairline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.onBackground)
                                }
                                Button(
                                    onClick = {
                                        val finalType = when {
                                            s.isMagnet -> DownloadType.TORRENT
                                            activeStream.isYtDlp -> DownloadType.YTDLP
                                            activeStream.audioTrackUrl.isNotBlank() -> DownloadType.MUXED
                                            activeStream.isHls -> DownloadType.HLS
                                            activeStream.isDash -> DownloadType.DASH
                                            else -> DownloadType.HTTP
                                        }
                                        val fallbackExt = when {
                                            s.isMagnet -> ""
                                            activeStream.isYtDlp && activeStream.isAudio -> "m4a"
                                            activeStream.isYtDlp -> "mp4"
                                            activeStream.isHls -> "ts"
                                            activeStream.isAudio -> "mp3"
                                            else -> "mp4"
                                        }
                                        val item = DownloadItem(
                                            url = activeStream.url,
                                            fileName = FormatUtils.ensureExtension(fileName, fallbackExt),
                                            subfolder = selectedFolder,
                                            type = finalType,
                                            totalBytes = activeStream.sizeBytes,
                                            threads = defaultSettings.defaultThreads,
                                            mimeType = activeStream.mimeType.ifBlank { FormatUtils.guessMimeType(fileName) },
                                            qualityLabel = activeStream.qualityLabel,
                                            pageUrl = activeStream.pageUrl,
                                            referer = activeStream.referer,
                                            cookies = activeStream.cookies,
                                            userAgent = activeStream.userAgent,
                                            segmentCount = activeStream.segmentCount,
                                            audioTrackUrl = activeStream.audioTrackUrl,
                                            subtitleUrl = selectedSubtitle?.url.orEmpty(),
                                            subtitleLang = selectedSubtitle?.language.orEmpty(),
                                            subtitleName = selectedSubtitle?.name.orEmpty(),
                                            ytDlpFormatId = activeStream.ytDlpFormatId,
                                            torrentMetadata = if (s.isMagnet) TorrentManager.parseMagnetUri(activeStream.url).getOrNull() else null
                                        )
                                        container.downloadEngine.enqueueDownload(item, startImmediately = true)
                                        onStarted("Downloading ${item.fileName}")
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPrimary,
                                        contentColor = OledBackground
                                    ),
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(48.dp)
                                        .testTag("share_popup_download_button")
                                ) {
                                    Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun suggestFileNameFor(stream: CapturedStream): String {
    val urlExt = stream.url.substringBefore('?').substringBefore('#').substringAfterLast('.', "").lowercase(Locale.US)
    val mimeLower = stream.mimeType.lowercase(Locale.US)
    val ext = when {
        stream.isSubtitle -> if (urlExt == "srt" || mimeLower.contains("subrip")) "srt" else "vtt"
        stream.isYtDlp && stream.isAudio -> "m4a"
        stream.isYtDlp -> "mp4"
        stream.isHls -> "ts"
        stream.isDash -> "mp4"
        mimeLower.contains("video/mp4") -> "mp4"
        mimeLower.contains("video/webm") -> "webm"
        mimeLower.contains("audio/mpeg") -> "mp3"
        mimeLower.contains("audio/mp4") -> "m4a"
        mimeLower.contains("application/pdf") -> "pdf"
        urlExt in setOf("mp4", "m4v", "webm", "mkv", "mov", "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "pdf", "apk", "zip") -> urlExt
        mimeLower.startsWith("video/") -> "mp4"
        mimeLower.startsWith("audio/") -> "mp3"
        else -> "mp4"
    }
    val base = stream.title.ifBlank { FormatUtils.deriveFileName(stream.url, null, stream.mimeType) }
    val withQuality = if (stream.qualityLabel.isNotBlank() && !stream.qualityLabel.equals("Stream", true) && !base.contains(stream.qualityLabel, true)) {
        "${base}_${stream.qualityLabel}"
    } else {
        base
    }
    return FormatUtils.ensureExtension(withQuality, ext)
}
