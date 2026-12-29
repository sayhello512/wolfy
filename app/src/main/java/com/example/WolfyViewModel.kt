package com.example

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.CookieManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.browser.SnifferJs
import com.example.data.AppSettings
import com.example.data.BrowserBookmark
import com.example.data.BrowserExtension
import com.example.data.BrowserHistoryEntry
import com.example.data.BrowserTabState
import com.example.data.CapturedStream
import com.example.data.DownloadFilter
import com.example.data.DownloadItem
import com.example.data.DownloadSortBy
import com.example.data.DownloadStatusFilter
import com.example.data.DownloadSubfolder
import com.example.data.DownloadType
import com.example.data.DownloadTypeFilter
import com.example.data.FormatUtils
import com.example.data.GrabbedLinkItem
import com.example.data.MainTab
import com.example.data.PendingDownloadRequest
import com.example.data.SearchEngine
import com.example.data.SortDirection
import com.example.data.SubtitleTrack
import com.example.engine.CleanupResult
import com.example.engine.LinkExtractor
import com.example.engine.PlatformExtractors
import com.example.engine.TorrentManager
import com.example.ui.theme.applyWolfyThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

class WolfyViewModel(application: Application) : AndroidViewModel(application) {
    private val container = WolfyAppContainer.get(application)
    val browserStore = container.browserStore
    val downloadEngine = container.downloadEngine

    private val _currentTab = MutableStateFlow(MainTab.HOME)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    val downloads: StateFlow<List<DownloadItem>> = downloadEngine.downloads
    val settings: StateFlow<AppSettings> = downloadEngine.settings

    // Home clipboard banner
    private val _clipboardUrl = MutableStateFlow<String?>(null)
    val clipboardUrl: StateFlow<String?> = _clipboardUrl.asStateFlow()
    private var dismissedClipboardValue: String? = null

    // Multi-tab browser state (persisted across app restarts for non-incognito tabs)
    private val restoredTabsPair = browserStore.loadTabs()
    private val initialTabs = restoredTabsPair.first.ifEmpty { listOf(BrowserTabState()) }
    private val _tabs = MutableStateFlow(initialTabs)
    val tabs: StateFlow<List<BrowserTabState>> = _tabs.asStateFlow()

    private val initialActiveTabId = restoredTabsPair.second
        ?.takeIf { id -> initialTabs.any { it.id == id } }
        ?: initialTabs.first().id
    private val _activeTabId = MutableStateFlow(initialActiveTabId)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private fun persistTabs() {
        browserStore.saveTabs(_tabs.value, _activeTabId.value)
    }

    // Pending URL load trigger for WebView
    private val _pendingBrowserNavigation = MutableStateFlow<Pair<String, String>?>(null)
    val pendingBrowserNavigation: StateFlow<Pair<String, String>?> = _pendingBrowserNavigation.asStateFlow()

    // Persistent browser data
    private val _bookmarks = MutableStateFlow(browserStore.loadBookmarks())
    val bookmarks: StateFlow<List<BrowserBookmark>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow(browserStore.loadHistory())
    val history: StateFlow<List<BrowserHistoryEntry>> = _history.asStateFlow()

    private val _whitelist = MutableStateFlow(browserStore.loadWhitelist())
    val whitelist: StateFlow<Set<String>> = _whitelist.asStateFlow()

    private val _totalBlocked = MutableStateFlow(browserStore.loadTotalBlocked())
    val totalBlocked: StateFlow<Long> = _totalBlocked.asStateFlow()

    private val _extensions = MutableStateFlow(browserStore.loadExtensions())
    val extensions: StateFlow<List<BrowserExtension>> = _extensions.asStateFlow()

    // Downloads UI state (combined status + type filters)
    private val _statusFilter = MutableStateFlow(DownloadStatusFilter.ALL)
    val statusFilter: StateFlow<DownloadStatusFilter> = _statusFilter.asStateFlow()

    private val _typeFilter = MutableStateFlow(DownloadTypeFilter.ALL)
    val typeFilter: StateFlow<DownloadTypeFilter> = _typeFilter.asStateFlow()

    private val _sortBy = MutableStateFlow(DownloadSortBy.DATE)
    val sortBy: StateFlow<DownloadSortBy> = _sortBy.asStateFlow()

    private val _sortDirection = MutableStateFlow(SortDirection.DESC)
    val sortDirection: StateFlow<SortDirection> = _sortDirection.asStateFlow()

    // Dialog / sheet state
    private val _pendingDownload = MutableStateFlow<PendingDownloadRequest?>(null)
    val pendingDownload: StateFlow<PendingDownloadRequest?> = _pendingDownload.asStateFlow()

    private val _previewStream = MutableStateFlow<CapturedStream?>(null)
    val previewStream: StateFlow<CapturedStream?> = _previewStream.asStateFlow()

    private val _inspectedDownload = MutableStateFlow<DownloadItem?>(null)
    val inspectedDownload: StateFlow<DownloadItem?> = _inspectedDownload.asStateFlow()

    private val _inspectedTorrent = MutableStateFlow<DownloadItem?>(null)
    val inspectedTorrent: StateFlow<DownloadItem?> = _inspectedTorrent.asStateFlow()

    private val _extractedStreamsSheet = MutableStateFlow<List<CapturedStream>?>(null)
    val extractedStreamsSheet: StateFlow<List<CapturedStream>?> = _extractedStreamsSheet.asStateFlow()

    private val _isExtractingUrl = MutableStateFlow(false)
    val isExtractingUrl: StateFlow<Boolean> = _isExtractingUrl.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _lastCleanup = MutableStateFlow<CleanupResult?>(null)
    val lastCleanup: StateFlow<CleanupResult?> = _lastCleanup.asStateFlow()

    // Website Grabber state (1DM GrabberActivity pattern)
    private val _grabbedLinks = MutableStateFlow<List<GrabbedLinkItem>?>(null)
    val grabbedLinks: StateFlow<List<GrabbedLinkItem>?> = _grabbedLinks.asStateFlow()
    private val _isGrabbingLinks = MutableStateFlow(false)
    val isGrabbingLinks: StateFlow<Boolean> = _isGrabbingLinks.asStateFlow()

    private val blockedPersistCounter = AtomicInteger(0)

    fun selectMainTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(message: String) {
        _statusMessage.value = message
    }

    // --- Clipboard Banner ---
    fun checkClipboard() {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = runCatching { cm.primaryClip }.getOrNull() ?: return
        if (clip.itemCount <= 0) return
        val text = clip.getItemAt(0)?.coerceToText(getApplication())?.toString()?.trim().orEmpty()
        if (FormatUtils.isValidDownloadOrWebUrl(text) && text != dismissedClipboardValue) {
            _clipboardUrl.value = text
        }
    }

    fun dismissClipboardBanner() {
        dismissedClipboardValue = _clipboardUrl.value
        _clipboardUrl.value = null
    }

    // --- Direct URL / Magnet / Share Sheet handling ---
    fun handleSharedText(rawText: String?) {
        val text = rawText?.trim().orEmpty()
        if (text.isBlank()) return
        val magnetMatch = Regex("""magnet:\?[^\s]+""", RegexOption.IGNORE_CASE).find(text)
        if (magnetMatch != null) {
            openMagnetPreview(magnetMatch.value)
            return
        }
        val urlMatch = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE).find(text)
        if (urlMatch != null) {
            handleDirectInput(urlMatch.value)
        } else {
            showMessage("No downloadable link found in shared text")
        }
    }
    fun handleDirectInput(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            showMessage("Paste a valid URL or magnet link first")
            return
        }
        if (TorrentManager.isMagnetUri(trimmed)) {
            openMagnetPreview(trimmed)
            return
        }
        val normalized = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }

        _isExtractingUrl.value = true
        viewModelScope.launch {
            if (PlatformExtractors.isGoogleDriveUrl(normalized)) {
                val drive = withContext(Dispatchers.IO) {
                    PlatformExtractors.resolveGoogleDriveDownload(downloadEngine.httpClient, normalized)
                }
                _isExtractingUrl.value = false
                when {
                    drive == null -> showMessage("Could not find a valid Google Drive file ID in this link.")
                    drive.requiresLogin -> showMessage("This Drive file is private. Set sharing to 'Anyone with the link' or open in Browser.")
                    else -> {
                        val safeName = FormatUtils.sanitizeFileName(drive.fileName, "GoogleDrive_file")
                        val subfolder = FormatUtils.guessSubfolder(safeName, drive.mimeType, settings.value.defaultSubfolder)
                        val item = DownloadItem(
                            url = drive.downloadUrl,
                            pageUrl = normalized,
                            fileName = safeName,
                            mimeType = drive.mimeType,
                            totalBytes = drive.contentLength,
                            subfolder = subfolder,
                            type = DownloadType.HTTP,
                            threads = settings.value.defaultThreads
                        )
                        downloadEngine.enqueueDownload(item, startImmediately = true)
                        showMessage("Downloading $safeName")
                        _currentTab.value = MainTab.DOWNLOADS
                    }
                }
                return@launch
            }
            val streams = withTimeoutOrNull(12_000L) {
                LinkExtractor.inspectUrl(downloadEngine.httpClient, normalized)
            }.orEmpty().filterNot {
                LinkExtractor.isHtmlEmbedOrPlayerUrl(it.url) || LinkExtractor.isHtmlMimeType(it.mimeType)
            }
            _isExtractingUrl.value = false
            when {
                streams.size == 1 && !streams.first().isHls && !normalized.endsWith(".html", true) -> {
                    openDownloadPreviewFromStream(streams.first())
                }
                streams.size > 1 -> {
                    _extractedStreamsSheet.value = streams
                    probeExtractedStreams(streams)
                }
                streams.size == 1 -> {
                    openDownloadPreviewFromStream(streams.first())
                }
                else -> {
                    if (PlatformExtractors.isYouTubeUrl(normalized)) {
                        showMessage("YouTube blocks direct extraction. Open it in the Browser if signed in.")
                        return@launch
                    }
                    if (LinkExtractor.isHtmlEmbedOrPlayerUrl(normalized) || PlatformExtractors.isSocialVideoPlatform(normalized)) {
                        showMessage("No direct stream found on this page. Open it in the Browser and tap Play to capture.")
                        return@launch
                    }
                    // Fall back to direct Download Preview so user can still download raw endpoints
                    val fileName = FormatUtils.deriveFileName(normalized)
                    _pendingDownload.value = PendingDownloadRequest(
                        url = normalized,
                        suggestedFileName = fileName,
                        suggestedSubfolder = FormatUtils.guessSubfolder(fileName, "", settings.value.defaultSubfolder),
                        type = if (normalized.contains(".m3u8", true)) DownloadType.HLS else DownloadType.HTTP,
                        mimeType = FormatUtils.guessMimeType(fileName),
                        isProbing = true
                    )
                    probePendingDownload(normalized, "", "", "")
                }
            }
        }
    }

    private fun probeExtractedStreams(streams: List<CapturedStream>) {
        val semaphore = Semaphore(4)
        streams.filter { it.isProbing }.forEach { target ->
            viewModelScope.launch {
                semaphore.withPermit {
                    val probe = runCatching {
                        downloadEngine.probeMediaMeta(
                            url = target.url,
                            referer = target.referer,
                            cookies = target.cookies,
                            userAgent = target.userAgent
                        )
                    }.getOrNull()

                    _extractedStreamsSheet.update { list ->
                        if (list == null) return@update null
                        // Remove extracted item if probing reveals it is an HTML webpage
                        if (probe != null && LinkExtractor.isHtmlMimeType(probe.mimeType)) {
                            list.filterNot { it.id == target.id }
                        } else {
                            list.map { item ->
                                if (item.id == target.id) {
                                    val probedMime = probe?.mimeType?.takeIf { it.isNotBlank() } ?: item.mimeType
                                    val probedSize = if ((probe?.contentLength ?: -1L) > 0L) probe!!.contentLength else item.sizeBytes
                                    val derivedTitle = probe?.contentDisposition?.let {
                                        FormatUtils.deriveFileName(probe.finalUrl, it, probedMime)
                                    } ?: item.title
                                    item.copy(
                                        title = derivedTitle,
                                        sizeBytes = probedSize,
                                        isEstimatedSize = (probe?.isHls == true || item.isHls) && probedSize > 0L,
                                        mimeType = probedMime,
                                        segmentCount = probe?.hlsProbe?.segmentUrls?.size ?: item.segmentCount,
                                        isProbing = false
                                    )
                                } else item
                            }
                        }
                    }
                }
            }
        }
    }

    fun openMagnetPreview(magnetUri: String) {
        TorrentManager.parseMagnetUri(magnetUri)
            .onSuccess { meta ->
                _pendingDownload.value = PendingDownloadRequest(
                    url = magnetUri,
                    suggestedFileName = FormatUtils.sanitizeFileName(meta.name, ""),
                    suggestedSubfolder = DownloadSubfolder.WOLFY,
                    type = DownloadType.TORRENT,
                    mimeType = "application/x-bittorrent",
                    sizeBytes = if (meta.totalBytes > 0L) meta.totalBytes else -1L,
                    torrentMetadata = meta,
                    isProbing = false
                )
            }
            .onFailure {
                showMessage(it.message ?: "Invalid magnet link")
            }
    }

    fun handleTorrentFileUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bytes = runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (bytes == null || bytes.isEmpty()) {
                    showMessage("Could not read .torrent file")
                    return@withContext
                }
                TorrentManager.parseTorrentBytes(bytes)
                    .onSuccess { meta ->
                        _pendingDownload.value = PendingDownloadRequest(
                            url = meta.magnetUri,
                            suggestedFileName = FormatUtils.sanitizeFileName(meta.name, ""),
                            suggestedSubfolder = DownloadSubfolder.WOLFY,
                            type = DownloadType.TORRENT,
                            mimeType = "application/x-bittorrent",
                            sizeBytes = meta.totalBytes,
                            torrentMetadata = meta,
                            isProbing = false
                        )
                    }
                    .onFailure {
                        showMessage(it.message ?: "Invalid .torrent file")
                    }
            }
        }
    }

    fun openBatchLinks(rawText: String, subfolder: DownloadSubfolder, threads: Int) {
        val urls = rawText.lineSequence()
            .map { it.trim() }
            .filter { FormatUtils.isValidDownloadOrWebUrl(it) }
            .distinct()
            .toList()
        if (urls.isEmpty()) {
            showMessage("No valid HTTP/HTTPS or magnet links found")
            return
        }
        urls.forEach { url ->
            if (TorrentManager.isMagnetUri(url)) {
                TorrentManager.parseMagnetUri(url).getOrNull()?.let { meta ->
                    downloadEngine.enqueueDownload(
                        DownloadItem(
                            url = url,
                            fileName = FormatUtils.sanitizeFileName(meta.name, ""),
                            subfolder = subfolder,
                            type = DownloadType.TORRENT,
                            totalBytes = meta.totalBytes,
                            mimeType = "application/x-bittorrent",
                            torrentMetadata = meta
                        ),
                        startImmediately = false
                    )
                }
            } else {
                val fileName = FormatUtils.deriveFileName(url)
                downloadEngine.enqueueDownload(
                    DownloadItem(
                        url = url,
                        fileName = fileName,
                        subfolder = subfolder,
                        type = if (url.contains(".m3u8", true)) DownloadType.HLS else DownloadType.HTTP,
                        threads = threads,
                        mimeType = FormatUtils.guessMimeType(fileName)
                    ),
                    startImmediately = true
                )
            }
        }
        showMessage("Queued ${urls.size} link${if (urls.size == 1) "" else "s"}")
        _currentTab.value = MainTab.DOWNLOADS
    }

    fun openDownloadPreviewFromStream(stream: CapturedStream) {
        _extractedStreamsSheet.value = null
        if (LinkExtractor.isHtmlEmbedOrPlayerUrl(stream.url) || LinkExtractor.isHtmlMimeType(stream.mimeType)) {
            showMessage("Server returned a webpage instead of a media file")
            return
        }
        val urlExt = stream.url.substringBefore('?').substringBefore('#').substringAfterLast('.', "").lowercase(Locale.US)
        val mimeLower = stream.mimeType.lowercase(Locale.US)
        val knownExts = setOf(
            "mp4", "m4v", "webm", "mkv", "mov", "avi", "flv", "3gp",
            "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav",
            "pdf", "doc", "docx", "zip", "rar", "7z", "apk", "vtt", "srt", "ass", "ssa"
        )
        val ext = when {
            stream.isSubtitle && stream.isHls -> "srt"
            stream.isSubtitle && urlExt in setOf("vtt", "srt", "ass", "ssa") -> urlExt
            stream.isSubtitle -> "srt"
            stream.isHls -> "ts"
            stream.isDash -> "mp4"
            mimeLower.contains("video/mp4") -> "mp4"
            mimeLower.contains("video/webm") -> "webm"
            mimeLower.contains("video/x-matroska") -> "mkv"
            mimeLower.contains("video/quicktime") -> "mov"
            mimeLower.contains("audio/mpeg") -> "mp3"
            mimeLower.contains("audio/mp4") || mimeLower.contains("audio/x-m4a") -> "m4a"
            mimeLower.contains("audio/aac") -> "aac"
            mimeLower.contains("audio/ogg") -> "ogg"
            mimeLower.contains("audio/flac") -> "flac"
            mimeLower.contains("audio/wav") || mimeLower.contains("audio/x-wav") -> "wav"
            mimeLower.contains("audio/webm") -> "webm"
            mimeLower.contains("application/pdf") -> "pdf"
            mimeLower.contains("android.package-archive") -> "apk"
            mimeLower.contains("zip") -> "zip"
            urlExt in knownExts -> urlExt
            mimeLower.startsWith("video/") -> "mp4"
            mimeLower.startsWith("audio/") -> "mp3"
            stream.isAudio -> "mp3"
            else -> "mp4"
        }
        val baseTitle = stream.title.ifBlank { FormatUtils.deriveFileName(stream.url, null, stream.mimeType) }
        val suffix = when {
            stream.isSubtitle && stream.languageName.isNotBlank() -> "_${stream.language.ifBlank { stream.languageName }}"
            stream.qualityLabel.isNotBlank() &&
                !stream.qualityLabel.equals("Stream", true) &&
                !stream.qualityLabel.equals("HLS", true) &&
                !stream.qualityLabel.equals("Video", true) &&
                !stream.qualityLabel.equals(stream.formatLabel, true) &&
                !baseTitle.contains(stream.qualityLabel, ignoreCase = true) -> "_${stream.qualityLabel}"
            else -> ""
        }
        val fileName = FormatUtils.ensureExtension(baseTitle + suffix, ext)

        val downloadType = when {
            stream.isHls -> DownloadType.HLS
            stream.isDash -> DownloadType.DASH
            else -> DownloadType.HTTP
        }
        val suggestedMime = when {
            stream.isSubtitle && ext == "srt" -> "application/x-subrip"
            stream.isSubtitle -> "text/vtt"
            else -> stream.mimeType.ifBlank { FormatUtils.guessMimeType(fileName) }
        }
        val suggestedFolder = if (stream.isSubtitle) {
            DownloadSubfolder.DOCS
        } else {
            FormatUtils.guessSubfolder(fileName, suggestedMime, settings.value.defaultSubfolder)
        }

        _pendingDownload.value = PendingDownloadRequest(
            url = stream.url,
            suggestedFileName = fileName,
            suggestedSubfolder = suggestedFolder,
            type = downloadType,
            mimeType = suggestedMime,
            qualityLabel = stream.qualityLabel,
            sizeBytes = stream.sizeBytes,
            isEstimatedSize = stream.isEstimatedSize,
            pageUrl = stream.pageUrl,
            referer = stream.referer,
            cookies = stream.cookies,
            userAgent = stream.userAgent,
            segmentCount = stream.segmentCount,
            availableSubtitles = if (stream.isSubtitle) emptyList() else stream.availableSubtitles,
            isProbing = stream.isProbing
        )
        if (stream.isProbing) {
            probePendingDownload(stream.url, stream.referer, stream.cookies, stream.userAgent)
        }
    }

    /**
     * Triggered by WebView.setDownloadListener whenever the user clicks a direct file link
     * (PDF, APK, ZIP, DOC, MP4, etc.) inside the built-in browser.
     */
    fun onBrowserFileDownload(
        url: String,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        referer: String,
        cookies: String,
        userAgent: String
    ) {
        if (TorrentManager.isMagnetUri(url)) {
            openMagnetPreview(url)
            return
        }
        val cleanMime = mimeType?.substringBefore(';')?.trim().orEmpty()
        val fileName = FormatUtils.deriveFileName(url, contentDisposition, cleanMime)
        val isHls = url.contains(".m3u8", true) || cleanMime.contains("mpegurl", true)
        val isDash = SnifferJs.isDashUrl(url) || cleanMime.contains("dash+xml", true)
        _pendingDownload.value = PendingDownloadRequest(
            url = url,
            suggestedFileName = fileName,
            suggestedSubfolder = FormatUtils.guessSubfolder(fileName, cleanMime, settings.value.defaultSubfolder),
            type = when {
                isHls -> DownloadType.HLS
                isDash -> DownloadType.DASH
                else -> DownloadType.HTTP
            },
            mimeType = cleanMime.ifBlank { FormatUtils.guessMimeType(fileName) },
            sizeBytes = contentLength.takeIf { it > 0L } ?: -1L,
            pageUrl = referer,
            referer = referer,
            cookies = cookies,
            userAgent = userAgent,
            isProbing = contentLength <= 0L
        )
        if (contentLength <= 0L) {
            probePendingDownload(url, referer, cookies, userAgent)
        }
    }

    // --- 1DM-style Website Grabber ---
    fun grabPageLinks(pageUrl: String, cookies: String, userAgent: String) {
        if (pageUrl.isBlank()) {
            showMessage("Open a webpage first to grab links")
            return
        }
        _isGrabbingLinks.value = true
        viewModelScope.launch {
            val links = LinkExtractor.crawlPageLinks(downloadEngine.httpClient, pageUrl, cookies, userAgent)
            _isGrabbingLinks.value = false
            if (links.isEmpty()) {
                showMessage("No downloadable files or media links found on this page")
            } else {
                _grabbedLinks.value = links
            }
        }
    }

    fun dismissGrabbedLinks() {
        _grabbedLinks.value = null
    }

    fun downloadGrabbedLinks(items: List<GrabbedLinkItem>, subfolder: DownloadSubfolder, threads: Int, referer: String, cookies: String, userAgent: String) {
        _grabbedLinks.value = null
        if (items.isEmpty()) return
        items.forEach { link ->
            val fileName = FormatUtils.deriveFileName(link.url, null, link.mimeType)
            val type = when {
                link.url.contains(".m3u8", true) -> DownloadType.HLS
                SnifferJs.isDashUrl(link.url) -> DownloadType.DASH
                else -> DownloadType.HTTP
            }
            downloadEngine.enqueueDownload(
                DownloadItem(
                    url = link.url,
                    fileName = fileName,
                    subfolder = FormatUtils.guessSubfolder(fileName, link.mimeType, subfolder),
                    type = type,
                    threads = threads,
                    mimeType = link.mimeType.ifBlank { FormatUtils.guessMimeType(fileName) },
                    pageUrl = referer,
                    referer = referer,
                    cookies = cookies,
                    userAgent = userAgent
                ),
                startImmediately = true
            )
        }
        showMessage("Queued ${items.size} grabbed item${if (items.size == 1) "" else "s"}")
        _currentTab.value = MainTab.DOWNLOADS
    }

    private fun probePendingDownload(url: String, referer: String, cookies: String, userAgent: String) {
        viewModelScope.launch {
            val probe = downloadEngine.probeMediaMeta(url, referer, cookies, userAgent)
            val currentReq = _pendingDownload.value
            val isSocialOrEmbed = LinkExtractor.isHtmlEmbedOrPlayerUrl(url) || PlatformExtractors.isSocialVideoPlatform(url)
            val isUnwantedWebpage = probe != null && (
                LinkExtractor.isHtmlMimeType(probe.mimeType) ||
                    (isSocialOrEmbed && LinkExtractor.isWebpageOrTextMime(probe.mimeType))
                )
            if (currentReq != null && currentReq.url == url && isUnwantedWebpage) {
                _pendingDownload.value = null
                showMessage("Server returned a webpage instead of a media file")
                return@launch
            }
            _pendingDownload.update { current ->
                if (current == null || current.url != url) return@update current
                if (probe == null) return@update current.copy(isProbing = false)
                val updatedName = probe.contentDisposition?.let {
                    FormatUtils.deriveFileName(probe.finalUrl, it, probe.mimeType)
                } ?: current.suggestedFileName
                current.copy(
                    suggestedFileName = updatedName,
                    sizeBytes = if (probe.contentLength > 0L) probe.contentLength else current.sizeBytes,
                    isEstimatedSize = probe.isHls && probe.contentLength > 0L,
                    mimeType = probe.mimeType.ifBlank { current.mimeType },
                    supportsRanges = probe.supportsRanges,
                    type = if (probe.isHls) DownloadType.HLS else current.type,
                    segmentCount = probe.hlsProbe?.segmentUrls?.size ?: current.segmentCount,
                    isProbing = false
                )
            }
        }
    }

    fun dismissPendingDownload() {
        _pendingDownload.value = null
    }

    fun confirmPendingDownload(
        fileName: String,
        subfolder: DownloadSubfolder,
        threads: Int,
        startImmediately: Boolean,
        customReferer: String? = null,
        customUserAgent: String? = null,
        selectedSubtitle: SubtitleTrack? = null
    ) {
        val req = _pendingDownload.value ?: return
        _pendingDownload.value = null
        val mimeLower = req.mimeType.lowercase(Locale.US)
        val fallbackExt = when {
            req.type == DownloadType.HLS && mimeLower.contains("subrip") -> "srt"
            req.type == DownloadType.HLS && mimeLower.contains("vtt") -> "vtt"
            req.type == DownloadType.HLS -> "ts"
            req.type == DownloadType.TORRENT -> ""
            mimeLower.contains("subrip") -> "srt"
            mimeLower.contains("text/vtt") -> "vtt"
            mimeLower.contains("video/mp4") -> "mp4"
            mimeLower.contains("video/webm") -> "webm"
            mimeLower.contains("video/x-matroska") -> "mkv"
            mimeLower.contains("video/quicktime") -> "mov"
            mimeLower.contains("audio/mpeg") -> "mp3"
            mimeLower.contains("audio/mp4") || mimeLower.contains("audio/x-m4a") -> "m4a"
            mimeLower.contains("audio/aac") -> "aac"
            mimeLower.contains("audio/ogg") -> "ogg"
            mimeLower.contains("audio/flac") -> "flac"
            mimeLower.contains("audio/wav") || mimeLower.contains("audio/x-wav") -> "wav"
            mimeLower.contains("application/pdf") -> "pdf"
            mimeLower.contains("android.package-archive") -> "apk"
            mimeLower.contains("zip") -> "zip"
            mimeLower.startsWith("video/") -> "mp4"
            mimeLower.startsWith("audio/") -> "mp3"
            else -> ""
        }
        val finalName = if (req.type == DownloadType.TORRENT) {
            FormatUtils.sanitizeFileName(fileName, "")
        } else {
            FormatUtils.ensureExtension(fileName, fallbackExt)
        }
        val chosenSub = selectedSubtitle ?: req.selectedSubtitle
        val item = DownloadItem(
            url = req.url,
            fileName = finalName,
            subfolder = subfolder,
            type = req.type,
            totalBytes = req.sizeBytes,
            threads = threads.coerceIn(1, 16),
            mimeType = req.mimeType.ifBlank { FormatUtils.guessMimeType(finalName) },
            qualityLabel = req.qualityLabel,
            pageUrl = req.pageUrl,
            referer = customReferer ?: req.referer,
            cookies = req.cookies,
            userAgent = customUserAgent ?: req.userAgent,
            supportsRanges = req.supportsRanges,
            segmentCount = req.segmentCount,
            audioTrackUrl = req.audioTrackUrl,
            subtitleUrl = chosenSub?.url.orEmpty(),
            subtitleLang = chosenSub?.language.orEmpty(),
            subtitleName = chosenSub?.name.orEmpty(),
            torrentMetadata = req.torrentMetadata
        )
        downloadEngine.enqueueDownload(item, startImmediately = startImmediately)
        showMessage(
            when {
                req.type == DownloadType.TORRENT -> "Saved torrent metadata: ${item.fileName}"
                startImmediately -> "Started: ${item.fileName}"
                else -> "Added paused: ${item.fileName}"
            }
        )
        _currentTab.value = MainTab.DOWNLOADS
    }

    // --- Browser Tabs & Navigation ---
    fun openUrlInBrowser(
        url: String,
        inNewTab: Boolean = false,
        incognito: Boolean = false,
        triggerPendingNav: Boolean = true,
        parentTabId: String? = null
    ) {
        val normalized = FormatUtils.normalizeBrowserInput(url, settings.value.searchEngine)
        if (normalized.isBlank()) return
        val tabId = if (inNewTab) {
            val newTab = BrowserTabState(
                url = normalized,
                isIncognito = incognito,
                title = FormatUtils.extractHost(normalized).ifBlank { "Loading…" },
                parentTabId = parentTabId
            )
            _tabs.update { it + newTab }
            _activeTabId.value = newTab.id
            newTab.id
        } else {
            val id = _activeTabId.value
            updateTab(id) {
                it.copy(
                    url = normalized,
                    capturedStreams = emptyList(),
                    blockedOnPage = 0,
                    popupsBlockedOnPage = 0,
                    lastBlockedPopupUrl = "",
                    blockedPopupBannerVisible = false
                )
            }
            id
        }
        _currentTab.value = MainTab.BROWSER
        if (triggerPendingNav) {
            _pendingBrowserNavigation.value = tabId to normalized
        }
    }

    fun consumePendingNavigation(tabId: String) {
        if (_pendingBrowserNavigation.value?.first == tabId) {
            _pendingBrowserNavigation.value = null
        }
    }

    fun addTab(incognito: Boolean = false, parentTabId: String? = null) {
        val tab = BrowserTabState(
            isIncognito = incognito,
            title = if (incognito) "Incognito" else "Speed Dial",
            parentTabId = parentTabId
        )
        _tabs.update { it + tab }
        _activeTabId.value = tab.id
        persistTabs()
    }

    fun selectBrowserTab(tabId: String) {
        if (_tabs.value.any { it.id == tabId }) {
            _activeTabId.value = tabId
            persistTabs()
        }
    }

    fun closeBrowserTab(tabId: String) {
        val current = _tabs.value
        val closed = current.firstOrNull { it.id == tabId }
        if (current.size <= 1) {
            val replacement = BrowserTabState()
            _tabs.value = listOf(replacement)
            _activeTabId.value = replacement.id
            persistTabs()
            return
        }
        val remaining = current.filterNot { it.id == tabId }
        _tabs.value = remaining
        if (_activeTabId.value == tabId) {
            val preferredParent = closed?.parentTabId?.takeIf { pid -> remaining.any { it.id == pid } }
            _activeTabId.value = preferredParent ?: remaining.last().id
        }
        persistTabs()
        if (closed?.isIncognito == true) {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    fun goBrowserHome(tabId: String) {
        updateTab(tabId) {
            it.copy(
                url = "",
                title = if (it.isIncognito) "Incognito" else "Speed Dial",
                isLoading = false,
                canGoBack = false,
                canGoForward = false,
                capturedStreams = emptyList(),
                blockedOnPage = 0,
                popupsBlockedOnPage = 0,
                lastBlockedPopupUrl = "",
                blockedPopupBannerVisible = false
            )
        }
    }

    private val lastAutoExtractedYtByTab = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun isYouTubeVideoPage(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        return (lower.contains("youtube.com/watch") && lower.contains("v=")) ||
            lower.contains("youtube.com/shorts/") ||
            lower.contains("youtu.be/")
    }

    private fun pageIdentityKey(url: String): String {
        if (url.isBlank()) return ""
        val clean = url.substringBefore('#')
        val host = FormatUtils.extractHost(clean)
        val path = clean.substringAfter("://", clean).substringAfter('/', "").substringBefore('?')
        val vParam = Regex("""[?&]v=([^&]+)""").find(clean)?.groupValues?.getOrNull(1)
        return if (vParam != null) "$host/$path?v=$vParam" else "$host/$path"
    }

    fun updateTabNavigation(
        tabId: String,
        url: String,
        title: String,
        isLoading: Boolean,
        progress: Int,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        var shouldPersist = false
        updateTab(tabId) { tab ->
            val clearStreams = tab.url.isNotBlank() && url.isNotBlank() &&
                pageIdentityKey(tab.url) != pageIdentityKey(url)
            if (clearStreams || (url.isNotBlank() && url != tab.url) || (title.isNotBlank() && title != tab.title)) {
                shouldPersist = true
            }
            val cleanTitle = title.ifBlank { FormatUtils.extractHost(url).ifBlank { tab.title } }
            val updatedStreams = if (clearStreams) {
                emptyList()
            } else if (!PlatformExtractors.isGenericTitle(cleanTitle)) {
                // Backfill real page title onto any captured stream that only had a generic site name (e.g. "Dailymotion")
                tab.capturedStreams.map { s ->
                    if (PlatformExtractors.isGenericTitle(s.title)) s.copy(title = cleanTitle) else s
                }
            } else {
                tab.capturedStreams
            }
            tab.copy(
                url = url,
                title = cleanTitle,
                isLoading = isLoading,
                loadProgress = progress,
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                capturedStreams = updatedStreams,
                blockedOnPage = if (clearStreams) 0 else tab.blockedOnPage,
                popupsBlockedOnPage = if (clearStreams) 0 else tab.popupsBlockedOnPage,
                lastBlockedPopupUrl = if (clearStreams) "" else tab.lastBlockedPopupUrl,
                blockedPopupBannerVisible = if (clearStreams) false else tab.blockedPopupBannerVisible
            )
        }
        if (shouldPersist) {
            persistTabs()
        }
        // Automatically extract clean YouTube MP4/M4A formats when playing/opening a YouTube video inside the browser
        if (isYouTubeVideoPage(url)) {
            val key = url.substringBefore('&').substringBefore('#')
            val prev = lastAutoExtractedYtByTab.put(tabId, key)
            if (prev != key) {
                viewModelScope.launch {
                    val ytStreams = runCatching {
                        com.example.engine.NewPipeEngine.extractStreams(downloadEngine.httpClient, url)
                    }.getOrDefault(emptyList())
                    if (ytStreams.isNotEmpty()) {
                        updateTab(tabId) { t ->
                            val existingUrls = t.capturedStreams.map { it.url }.toSet()
                            val fresh = ytStreams.filterNot { it.url in existingUrls }
                            if (fresh.isEmpty()) t else t.copy(capturedStreams = fresh + t.capturedStreams)
                        }
                    }
                }
            }
        }
    }

    fun recordHistoryIfNotIncognito(tabId: String, title: String, url: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.isIncognito || url.isBlank()) return
        _history.value = browserStore.addHistory(title, url)
    }

    fun toggleDesktopMode(tabId: String) {
        updateTab(tabId) { it.copy(isDesktopMode = !it.isDesktopMode) }
    }

    fun setSearchEngine(engine: SearchEngine) {
        updateSettings { it.copy(searchEngine = engine) }
        showMessage("Search engine: ${engine.displayName}")
    }

    fun recordAdBlocked(tabId: String) {
        updateTab(tabId) { it.copy(blockedOnPage = it.blockedOnPage + 1) }
        val next = _totalBlocked.updateAndGet { it + 1 }
        if (blockedPersistCounter.incrementAndGet() % 5 == 0) {
            browserStore.saveTotalBlocked(next)
        }
    }

    fun recordPopupBlocked(tabId: String, popupUrl: String, showBanner: Boolean) {
        val safeUrl = popupUrl.trim().takeIf {
            it.startsWith("http://", true) || it.startsWith("https://", true)
        }.orEmpty()
        val displayBanner = showBanner && safeUrl.isNotBlank() && !SnifferJs.isAdOrTracker(safeUrl)
        updateTab(tabId) { tab ->
            tab.copy(
                popupsBlockedOnPage = tab.popupsBlockedOnPage + 1,
                lastBlockedPopupUrl = safeUrl.ifBlank { tab.lastBlockedPopupUrl },
                blockedPopupBannerVisible = if (displayBanner) true else tab.blockedPopupBannerVisible
            )
        }
        val next = _totalBlocked.updateAndGet { it + 1 }
        if (blockedPersistCounter.incrementAndGet() % 5 == 0) {
            browserStore.saveTotalBlocked(next)
        }
    }

    fun dismissBlockedPopupBanner(tabId: String) {
        updateTab(tabId) { it.copy(blockedPopupBannerVisible = false) }
    }

    fun allowBlockedPopup(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val target = tab.lastBlockedPopupUrl
        updateTab(tabId) { it.copy(blockedPopupBannerVisible = false) }
        if (target.isNotBlank()) {
            openUrlInBrowser(
                url = target,
                inNewTab = true,
                incognito = tab.isIncognito,
                parentTabId = tab.id
            )
        }
    }

    // --- Bookmarks, History & Whitelist ---
    fun toggleBookmark(title: String, url: String) {
        if (url.isBlank()) return
        val existing = _bookmarks.value.firstOrNull { it.url.equals(url, ignoreCase = true) }
        val updated = if (existing != null) {
            showMessage("Bookmark removed")
            _bookmarks.value.filterNot { it.id == existing.id }
        } else {
            showMessage("Bookmarked")
            listOf(BrowserBookmark(title = title.ifBlank { FormatUtils.extractHost(url) }, url = url)) + _bookmarks.value
        }
        _bookmarks.value = updated
        browserStore.saveBookmarks(updated)
    }

    fun removeBookmark(id: String) {
        val updated = _bookmarks.value.filterNot { it.id == id }
        _bookmarks.value = updated
        browserStore.saveBookmarks(updated)
    }

    fun clearHistory() {
        browserStore.clearHistory()
        _history.value = emptyList()
        showMessage("History cleared")
    }

    fun toggleSiteWhitelist(urlOrDomain: String) {
        val host = if (urlOrDomain.contains("://")) FormatUtils.extractHost(urlOrDomain) else urlOrDomain.lowercase(Locale.US)
        if (host.isBlank()) return
        val current = _whitelist.value.toMutableSet()
        if (host in current) {
            current.remove(host)
            showMessage("Shields UP for $host")
        } else {
            current.add(host)
            showMessage("Shields DOWN for $host")
        }
        _whitelist.value = current
        browserStore.saveWhitelist(current)
    }

    fun isSiteWhitelisted(urlOrHost: String): Boolean {
        val host = if (urlOrHost.contains("://")) FormatUtils.extractHost(urlOrHost) else urlOrHost.lowercase(Locale.US)
        if (host.isBlank()) return false
        return _whitelist.value.any { host == it || host.endsWith(".$it") }
    }

    fun shouldBlockUrl(pageUrl: String, requestUrl: String): Boolean {
        if (!settings.value.adBlockEnabled) return false
        if (isSiteWhitelisted(pageUrl)) return false
        return SnifferJs.isAdOrTracker(requestUrl)
    }

    fun shouldBlockPopups(pageUrl: String): Boolean {
        if (!settings.value.blockPopups) return false
        return !isSiteWhitelisted(pageUrl)
    }

    fun upgradeToHttpsIfNeeded(url: String): String? {
        if (!settings.value.httpsUpgrade) return null
        if (!url.startsWith("http://", ignoreCase = true)) return null
        val host = FormatUtils.extractHost(url)
        if (host.isBlank() || FormatUtils.isIpOrLocalhost(host)) return null
        return "https://" + url.substring(7)
    }

    // --- Played-video-only + passive request media capture & async probing ---
    fun onVideoCaptured(
        tabId: String,
        url: String,
        title: String,
        pageUrl: String,
        heightPx: Int,
        durationSec: Double,
        cookies: String,
        userAgent: String,
        isFiltered: Boolean = false
    ) {
        val isSubtitle = SnifferJs.isSubtitleUrl(url)
        val isInitFragment = !isSubtitle && SnifferJs.isInitOrFragmentUrl(url)
        if (!isSubtitle && !isInitFragment && LinkExtractor.isHtmlEmbedOrPlayerUrl(url)) return
        val effectiveFiltered = isFiltered || isInitFragment || (!isSubtitle && SnifferJs.isNoiseUrl(url))
        val lower = url.lowercase(Locale.US)
        val inferredHeight = if (heightPx > 0) heightPx else SnifferJs.inferHeightFromUrl(url)
        val isHls = lower.contains(".m3u8")
        val isDash = SnifferJs.isDashUrl(url)
        val isAudio = !isSubtitle && SnifferJs.isAudioUrl(url)

        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val existing = tab.capturedStreams.firstOrNull { it.url == url }
        if (existing != null) {
            // Upgrade resolution/duration label live as loadedmetadata/playing/resize fire
            if (inferredHeight > existing.heightPx || (durationSec > 0 && existing.durationSec <= 0) || (existing.isFiltered && !effectiveFiltered)) {
                updateTab(tabId) { t ->
                    t.copy(
                        capturedStreams = t.capturedStreams.map { s ->
                            if (s.url == url) s.copy(
                                heightPx = maxOf(s.heightPx, inferredHeight),
                                qualityLabel = if (inferredHeight > s.heightPx) "${inferredHeight}p" else s.qualityLabel,
                                durationSec = if (durationSec > 0) durationSec else s.durationSec,
                                title = if (title.isNotBlank()) title else s.title,
                                isFiltered = s.isFiltered && effectiveFiltered
                            ) else s
                        }
                    )
                }
            }
            return
        }

        val rawExt = url.substringBefore('?').substringBefore('#').substringAfterLast('.', "")
            .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
        val extLabel = rawExt?.uppercase(Locale.US)?.take(4) ?: "STREAM"
        val initialStream = CapturedStream(
            url = url,
            title = title.ifBlank { FormatUtils.deriveFileName(url) },
            pageUrl = pageUrl,
            mimeType = when {
                isSubtitle -> if (lower.endsWith(".srt")) "application/x-subrip" else "text/vtt"
                isHls -> "application/vnd.apple.mpegurl"
                isDash -> "application/dash+xml"
                else -> FormatUtils.guessMimeType(url)
            },
            formatLabel = when {
                isSubtitle -> if (lower.endsWith(".srt")) "SRT" else "VTT"
                isHls -> "HLS"
                isDash -> "DASH"
                else -> extLabel
            },
            qualityLabel = when {
                isSubtitle -> if (lower.endsWith(".srt")) "SRT" else "VTT"
                inferredHeight > 0 -> "${inferredHeight}p"
                isHls -> "HLS"
                isDash -> "DASH"
                isAudio -> "Audio"
                else -> "Video"
            },
            heightPx = inferredHeight,
            isHls = isHls,
            isDash = isDash,
            isSubtitle = isSubtitle,
            isAudio = isAudio,
            isFiltered = effectiveFiltered,
            referer = pageUrl,
            cookies = cookies,
            userAgent = userAgent,
            durationSec = durationSec,
            isProbing = !isSubtitle && !isInitFragment
        )

        updateTab(tabId) { t ->
            val hasRealTitle = !PlatformExtractors.isGenericTitle(initialStream.title)
            val existing = if (hasRealTitle) {
                t.capturedStreams.map { s ->
                    if (PlatformExtractors.isGenericTitle(s.title)) s.copy(title = initialStream.title) else s
                }
            } else {
                t.capturedStreams
            }
            t.copy(capturedStreams = listOf(initialStream) + existing)
        }

        if (isSubtitle || isInitFragment) return

        // Async probe to confirm MIME/size, resolve real video titles if generic, and expand HLS/DASH variants + subtitles
        viewModelScope.launch {
            val resolvedTitle = if (PlatformExtractors.isGenericTitle(initialStream.title) && pageUrl.startsWith("http", true)) {
                withTimeoutOrNull(4_500L) {
                    withContext(Dispatchers.IO) {
                        PlatformExtractors.fetchPageVideoTitle(downloadEngine.httpClient, pageUrl, userAgent)
                    }
                } ?: initialStream.title
            } else {
                initialStream.title
            }
            if (resolvedTitle != initialStream.title) {
                updateTab(tabId) { t ->
                    t.copy(capturedStreams = t.capturedStreams.map {
                        if (it.url == url) it.copy(title = resolvedTitle) else it
                    })
                }
            }
            val probe = withTimeoutOrNull(10_000L) {
                downloadEngine.probeMediaMeta(url, pageUrl, cookies, userAgent)
            }
            if (probe == null) {
                // Keep unprobed streams visible so users can still attempt download
                updateTab(tabId) { t ->
                    t.copy(capturedStreams = t.capturedStreams.map {
                        if (it.url == url) it.copy(title = resolvedTitle, isProbing = false) else it
                    })
                }
                return@launch
            }

            // Expand HLS master playlists into selectable resolution variants + subtitle rows
            if (probe.isHls && probe.hlsProbe?.isMaster == true && probe.hlsProbe.variants.isNotEmpty()) {
                val subtitles = probe.hlsProbe.subtitles
                val expandedVideos = probe.hlsProbe.variants.map { v ->
                    CapturedStream(
                        url = v.url,
                        title = resolvedTitle,
                        pageUrl = pageUrl,
                        mimeType = "video/mp4",
                        formatLabel = "HLS",
                        qualityLabel = when {
                            v.heightPx > 0 -> "${v.heightPx}p"
                            v.bandwidthBps > 0 -> "${v.bandwidthBps / 1000} kbps"
                            else -> "HLS"
                        },
                        resolution = v.resolution,
                        heightPx = v.heightPx,
                        sizeBytes = v.estimatedSizeBytes,
                        isEstimatedSize = v.estimatedSizeBytes > 0L,
                        isHls = true,
                        referer = pageUrl,
                        cookies = cookies,
                        userAgent = userAgent,
                        isProbing = false,
                        durationSec = v.totalDurationSec,
                        segmentCount = v.segmentCount,
                        availableSubtitles = subtitles
                    )
                }
                val expandedSubtitles = subtitles.map { sub ->
                    CapturedStream(
                        url = sub.url,
                        title = "$resolvedTitle (${sub.name})",
                        pageUrl = pageUrl,
                        mimeType = sub.mimeType,
                        formatLabel = if (sub.isHls || sub.mimeType.contains("vtt", true)) "VTT" else "SRT",
                        qualityLabel = sub.language.uppercase(Locale.US).ifBlank { "SUB" },
                        sizeBytes = sub.sizeBytes,
                        isEstimatedSize = sub.sizeBytes > 0L && sub.isHls,
                        isHls = sub.isHls,
                        isSubtitle = true,
                        language = sub.language,
                        languageName = sub.name,
                        referer = pageUrl,
                        cookies = cookies,
                        userAgent = userAgent,
                        isProbing = false,
                        durationSec = sub.durationSec,
                        segmentCount = sub.segmentCount
                    )
                }
                val expanded = expandedVideos + expandedSubtitles
                updateTab(tabId) { t ->
                    val others = t.capturedStreams.filterNot { it.url == url || expanded.any { e -> e.url == it.url } }
                    t.copy(capturedStreams = expanded + others)
                }
                return@launch
            }

            // Expand DASH .mpd manifests into video/audio representations
            if (probe.isDash && probe.dashProbe != null) {
                val expanded = LinkExtractor.dashProbeToStreams(
                    rootUrl = url,
                    title = resolvedTitle,
                    referer = pageUrl,
                    cookies = cookies,
                    userAgent = userAgent,
                    probe = probe.dashProbe
                )
                updateTab(tabId) { t ->
                    val others = t.capturedStreams.filterNot { it.url == url || expanded.any { e -> e.url == it.url } }
                    t.copy(capturedStreams = expanded + others)
                }
                return@launch
            }

            // Drop only definite HTML pages; mark tiny or non-standard MIME items as filtered so "Show all" reveals them
            val mime = probe.mimeType.lowercase(Locale.US)
            if (LinkExtractor.isHtmlMimeType(mime)) {
                updateTab(tabId) { t ->
                    t.copy(capturedStreams = t.capturedStreams.filterNot { it.url == url })
                }
                return@launch
            }
            val isMediaMime = mime.startsWith("video/") || mime.startsWith("audio/") || probe.isHls || probe.isDash || mime.contains("octet-stream") || mime.isBlank()
            val isTinyJunk = !probe.isHls && !probe.isDash && probe.contentLength in 1L..(150 * 1024L - 1)
            val markFiltered = !isMediaMime || isTinyJunk

            updateTab(tabId) { t ->
                t.copy(
                    capturedStreams = t.capturedStreams.map { s ->
                        if (s.url == url) {
                            s.copy(
                                sizeBytes = if (probe.contentLength > 0L) probe.contentLength else s.sizeBytes,
                                isEstimatedSize = (probe.isHls || probe.isDash) && probe.contentLength > 0L,
                                mimeType = probe.mimeType.ifBlank { s.mimeType },
                                isHls = probe.isHls,
                                isDash = probe.isDash,
                                isFiltered = s.isFiltered || markFiltered,
                                formatLabel = when {
                                    probe.isHls -> "HLS"
                                    probe.isDash -> "DASH"
                                    else -> s.formatLabel
                                },
                                segmentCount = probe.hlsProbe?.segmentUrls?.size ?: s.segmentCount,
                                durationSec = probe.hlsProbe?.totalDurationSec?.takeIf { it > 0.0 } ?: s.durationSec,
                                isProbing = false
                            )
                        } else s
                    }
                )
            }
        }
    }

    fun clearCapturedStreams(tabId: String) {
        lastAutoExtractedYtByTab.remove(tabId)
        updateTab(tabId) { it.copy(capturedStreams = emptyList()) }
    }

    fun dismissExtractedStreams() {
        _extractedStreamsSheet.value = null
    }

    fun openVideoPreview(stream: CapturedStream) {
        _previewStream.value = stream
    }

    fun dismissVideoPreview() {
        _previewStream.value = null
    }

    // --- Downloads Sort / Filter / Inspector ---
    fun setStatusFilter(filter: DownloadStatusFilter) {
        _statusFilter.value = filter
    }

    fun setTypeFilter(filter: DownloadTypeFilter) {
        _typeFilter.value = filter
    }

    fun setSort(by: DownloadSortBy, direction: SortDirection? = null) {
        if (direction != null) {
            _sortBy.value = by
            _sortDirection.value = direction
        } else if (_sortBy.value == by) {
            _sortDirection.value = if (_sortDirection.value == SortDirection.DESC) SortDirection.ASC else SortDirection.DESC
        } else {
            _sortBy.value = by
            _sortDirection.value = if (by == DownloadSortBy.NAME) SortDirection.ASC else SortDirection.DESC
        }
    }

    fun inspectDownload(item: DownloadItem?) {
        if (item == null) {
            _inspectedDownload.value = null
            _inspectedTorrent.value = null
        } else if (item.type == DownloadType.TORRENT) {
            _inspectedTorrent.value = item
        } else {
            _inspectedDownload.value = item
        }
    }

    fun refreshLinkInBrowser(item: DownloadItem) {
        _inspectedDownload.value = null
        val target = item.pageUrl.ifBlank { item.referer }.ifBlank { item.url }
        openUrlInBrowser(target, inNewTab = true)
        showMessage("Opened source page — play the video to recapture its link")
    }

    fun openDownloadsWithFilter(filter: DownloadFilter) {
        when (filter) {
            DownloadFilter.ALL -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.ALL
            }
            DownloadFilter.ACTIVE -> {
                _statusFilter.value = DownloadStatusFilter.ACTIVE
                _typeFilter.value = DownloadTypeFilter.ALL
            }
            DownloadFilter.COMPLETED -> {
                _statusFilter.value = DownloadStatusFilter.COMPLETED
                _typeFilter.value = DownloadTypeFilter.ALL
            }
            DownloadFilter.VIDEOS -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.VIDEOS
            }
            DownloadFilter.MUSIC -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.MUSIC
            }
            DownloadFilter.DOCS -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.DOCS
            }
            DownloadFilter.APKS -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.APKS
            }
            DownloadFilter.TORRENTS -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.TORRENTS
            }
            DownloadFilter.IMAGES -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.IMAGES
            }
            DownloadFilter.ARCHIVES -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.ARCHIVES
            }
            DownloadFilter.OTHERS -> {
                _statusFilter.value = DownloadStatusFilter.ALL
                _typeFilter.value = DownloadTypeFilter.OTHERS
            }
        }
        _currentTab.value = MainTab.DOWNLOADS
    }

    // --- Browser JS Userscript Extensions ---
    fun importExtensionFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            val displayName = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "extension_${System.currentTimeMillis() % 10000}.js"

            val script = runCatching {
                resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()

            withContext(Dispatchers.Main) {
                if (script.isNullOrBlank()) {
                    showMessage("Could not read JavaScript extension file")
                    return@withContext
                }
                if (script.length > 512_000) {
                    showMessage("Extension script is too large (max 500 KB)")
                    return@withContext
                }
                // Detect optional @name / @match userscript metadata headers
                val parsedName = Regex("""//\s*@name\s+(.+)""").find(script)?.groupValues?.get(1)?.trim()
                    ?: displayName.substringBeforeLast('.')
                val parsedMatch = Regex("""//\s*@match\s+(.+)""").find(script)?.groupValues?.get(1)?.trim()
                    ?: "*"
                val ext = BrowserExtension(
                    name = parsedName,
                    scriptContent = script,
                    matchPattern = parsedMatch,
                    enabled = true,
                    sourceLabel = displayName
                )
                val updated = listOf(ext) + _extensions.value
                _extensions.value = updated
                browserStore.saveExtensions(updated)
                showMessage("Loaded extension: ${ext.name}")
            }
        }
    }

    fun addQuickExtension(name: String, matchPattern: String, scriptContent: String) {
        val trimmedName = name.trim()
        val trimmedScript = scriptContent.trim()
        if (trimmedName.isBlank() || trimmedScript.isBlank()) {
            showMessage("Name and script content are required")
            return
        }
        val ext = BrowserExtension(
            name = trimmedName,
            matchPattern = matchPattern.trim().ifBlank { "*" },
            scriptContent = trimmedScript,
            enabled = true,
            sourceLabel = "Custom script"
        )
        val updated = listOf(ext) + _extensions.value
        _extensions.value = updated
        browserStore.saveExtensions(updated)
        showMessage("Added extension: ${ext.name}")
    }

    fun toggleExtension(id: String) {
        val updated = _extensions.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        _extensions.value = updated
        browserStore.saveExtensions(updated)
    }

    fun deleteExtension(id: String) {
        val updated = _extensions.value.filterNot { it.id == id }
        _extensions.value = updated
        browserStore.saveExtensions(updated)
        showMessage("Extension removed")
    }

    fun matchingExtensionsForUrl(url: String): List<BrowserExtension> {
        if (url.isBlank()) return emptyList()
        val lower = url.lowercase(Locale.US)
        val host = FormatUtils.extractHost(url)
        return _extensions.value.filter { ext ->
            if (!ext.enabled) return@filter false
            val pat = ext.matchPattern.trim().lowercase(Locale.US)
            pat.isBlank() || pat == "*" || pat == "*://*/*" ||
                host.contains(pat.removePrefix("*.").removePrefix("*")) ||
                lower.contains(pat.replace("*", ""))
        }
    }

    // --- Settings ---
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(settings.value)
        applyWolfyThemePalette(updated.appTheme)
        downloadEngine.updateSettings(updated)
    }

    fun setDomainPartLimit(domain: String, threads: Int) {
        val clean = if (domain.contains("://")) FormatUtils.extractHost(domain) else domain.trim().lowercase(Locale.US).removePrefix("www.")
        if (clean.isBlank()) return
        updateSettings { s ->
            s.copy(domainPartLimits = s.domainPartLimits + (clean to threads.coerceIn(1, 16)))
        }
        showMessage("Limited $clean to ${threads.coerceIn(1, 16)}x parts")
    }

    fun removeDomainPartLimit(domain: String) {
        val clean = domain.trim().lowercase(Locale.US)
        updateSettings { s ->
            s.copy(domainPartLimits = s.domainPartLimits - clean)
        }
    }

    fun runTempCleanup() {
        viewModelScope.launch {
            val result = downloadEngine.cleanupOrphanTempFiles()
            _lastCleanup.value = result
            if (result.removedFiles == 0) {
                showMessage("No leftover temp files found")
            } else {
                showMessage("Cleaned ${result.removedFiles} temp item(s), freed ${FormatUtils.formatBytes(result.reclaimedBytes)}")
            }
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTabState) -> BrowserTabState) {
        _tabs.update { list -> list.map { if (it.id == tabId) transform(it) else it } }
    }
}
