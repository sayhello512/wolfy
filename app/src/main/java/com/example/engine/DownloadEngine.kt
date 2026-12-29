package com.example.engine

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.data.AppSettings
import com.example.data.BrowserStore
import com.example.data.DownloadFailureReason
import com.example.data.DownloadItem
import com.example.data.DownloadStatus
import com.example.data.DownloadSubfolder
import com.example.data.DownloadType
import com.example.data.FormatUtils
import com.example.engine.LinkExtractor.applyHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class CleanupResult(val removedFiles: Int, val reclaimedBytes: Long)

class DownloadEngine(
    private val context: Context,
    private val browserStore: BrowserStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(okhttp3.Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        })
        .connectionPool(okhttp3.ConnectionPool(24, 5, TimeUnit.MINUTES))
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    // Dedicated fast-fail client for media metadata probing (shares ConnectionPool & Dispatcher)
    private val probeClient: OkHttpClient by lazy {
        httpClient.newBuilder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .callTimeout(9, TimeUnit.SECONDS)
            .build()
    }

    private fun effectiveUserAgent(url: String, provided: String): String {
        return if (url.contains("googlevideo.com", ignoreCase = true)) {
            NewPipeEngine.USER_AGENT
        } else {
            provided
        }
    }

    private val _downloads = MutableStateFlow<List<DownloadItem>>(browserStore.loadDownloads())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    private val _settings = MutableStateFlow(browserStore.loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val lastPersistMs = AtomicLong(0L)

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            scope.launch {
                // Brief settle so DNS/routing stabilizes after reconnect
                delay(1200L)
                resumeNetworkPausedDownloads()
            }
        }
    }

    init {
        // Automatically clean leftover orphan temp files on engine startup
        scope.launch {
            cleanupOrphanTempFiles()
        }
        registerNetworkMonitor()
    }

    private fun registerNetworkMonitor() {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, networkCallback)
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun resumeNetworkPausedDownloads() {
        if (_settings.value.wifiOnly && !isOnWifi()) return
        var resumedAny = false
        _downloads.update { list ->
            list.map { item ->
                if (item.pausedByNetwork && item.status == DownloadStatus.PAUSED) {
                    resumedAny = true
                    item.copy(
                        status = DownloadStatus.QUEUED,
                        pausedByNetwork = false,
                        errorMessage = "",
                        updatedAt = System.currentTimeMillis()
                    )
                } else item
            }
        }
        if (resumedAny) {
            persistDownloads(force = true)
            scheduleNextQueued()
            DownloadService.startOrUpdate(context)
        }
    }

    private fun baseDownloadsRoot(): File {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val hasWritePerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            val pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (hasWritePerm && pub != null && (pub.exists() || pub.mkdirs()) && pub.canWrite()) {
                return pub
            }
        }
        val ext = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        return ext ?: File(context.filesDir, "Downloads")
    }

    fun tempRoot(): File = File(context.filesDir, ".wolfy_tmp").apply { mkdirs() }

    private fun wolfyRelativePath(subfolder: DownloadSubfolder, cleanSubdir: String): String {
        val base = if (subfolder == DownloadSubfolder.WOLFY) {
            "${Environment.DIRECTORY_DOWNLOADS}/Wolfy"
        } else {
            "${Environment.DIRECTORY_DOWNLOADS}/Wolfy/${subfolder.folderName}"
        }
        return if (cleanSubdir.isNotBlank()) "$base/$cleanSubdir" else base
    }

    fun ensureWolfyFoldersCreated() {
        runCatching {
            val wolfyRoot = File(baseDownloadsRoot(), "Wolfy").apply { mkdirs() }
            DownloadSubfolder.entries.forEach { sf ->
                if (sf != DownloadSubfolder.WOLFY) {
                    File(wolfyRoot, sf.folderName).mkdirs()
                }
            }
        }
    }

    private fun subfolderDir(subfolder: DownloadSubfolder, customSubdir: String = ""): File {
        val wolfyRoot = File(baseDownloadsRoot(), "Wolfy").apply { mkdirs() }
        val base = if (subfolder == DownloadSubfolder.WOLFY) {
            wolfyRoot
        } else {
            File(wolfyRoot, subfolder.folderName).apply { mkdirs() }
        }
        val clean = if (customSubdir.isBlank()) "" else FormatUtils.sanitizeFileName(customSubdir, "").trim()
        return if (clean.isNotBlank()) File(base, clean).apply { mkdirs() } else base
    }

    private fun stagingDir(id: String): File {
        return File(tempRoot(), id).apply { mkdirs() }
    }

    /**
     * Publishes a finished local file into the user-visible public Downloads/<subfolder>
     * folder on Android 10+ via MediaStore (returns content:// URI string). On older Android,
     * indexes the public file via MediaScannerConnection and returns its absolute path.
     */
    private fun publishToPublicDownloads(
        stagedFile: File,
        fileName: String,
        subfolder: DownloadSubfolder,
        mimeType: String,
        customSubdir: String = ""
    ): Pair<String, Long> {
        val finalSize = stagedFile.length()
        val safeName = FormatUtils.sanitizeFileName(fileName, "")
        val safeMime = mimeType.ifBlank { FormatUtils.guessMimeType(safeName) }
        val cleanSubdir = if (customSubdir.isBlank()) "" else FormatUtils.sanitizeFileName(customSubdir, "").trim()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relativePath = wolfyRelativePath(subfolder, cleanSubdir)
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, safeMime)
                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = runCatching {
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()

            if (uri != null) {
                val copied = runCatching {
                    resolver.openOutputStream(uri)?.use { out ->
                        BufferedOutputStream(out, 64 * 1024).use { bufOut ->
                            FileInputStream(stagedFile).use { input ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    bufOut.write(buf, 0, read)
                                }
                            }
                        }
                    } ?: error("Null MediaStore output stream")
                }.isSuccess

                if (copied) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    runCatching { resolver.update(uri, doneValues, null, null) }
                    return uri.toString() to finalSize
                } else {
                    runCatching { resolver.delete(uri, null, null) }
                }
            }
        }

        // Legacy Android (< Q) or fallback: move into public/app Downloads/<subfolder>[/<customSubdir>]
        val targetDir = subfolderDir(subfolder, cleanSubdir)
        var dest = File(targetDir, safeName)
        if (dest.exists()) {
            val base = safeName.substringBeforeLast('.', safeName)
            val ext = safeName.substringAfterLast('.', "")
            var idx = 1
            while (dest.exists()) {
                val nextName = if (ext.isNotBlank()) "$base ($idx).$ext" else "$base ($idx)"
                dest = File(targetDir, nextName)
                idx++
            }
        }
        dest.parentFile?.mkdirs()
        if (!stagedFile.renameTo(dest)) {
            stagedFile.copyTo(dest, overwrite = true)
            stagedFile.delete()
        }
        indexMediaFile(dest)
        return dest.absolutePath to dest.length()
    }

    fun getDisplaySavePath(subfolder: DownloadSubfolder): String {
        return if (subfolder == DownloadSubfolder.WOLFY) {
            "Downloads/Wolfy"
        } else {
            "Downloads/Wolfy/${subfolder.folderName}"
        }
    }

    fun updateSettings(newSettings: AppSettings) {
        _settings.value = newSettings
        browserStore.saveSettings(newSettings)
        scheduleNextQueued()
    }

    /**
     * Authenticated media metadata probe (carries page cookies and Referer).
     */
    suspend fun probeMediaMeta(
        url: String,
        referer: String = "",
        cookies: String = "",
        userAgent: String = ""
    ): MediaMetaProbe? = withContext(Dispatchers.IO) {
        val ua = effectiveUserAgent(url, userAgent)
        val lower = url.lowercase(Locale.US)
        if (lower.contains(".m3u8")) {
            val hls = LinkExtractor.probeHlsPlaylist(probeClient, url, referer, cookies, ua)
            return@withContext MediaMetaProbe(
                finalUrl = url,
                contentLength = hls?.estimatedSizeBytes ?: hls?.variants?.firstOrNull()?.estimatedSizeBytes ?: -1L,
                mimeType = "application/vnd.apple.mpegurl",
                contentDisposition = null,
                supportsRanges = false,
                isHls = true,
                hlsProbe = hls
            )
        }
        if (com.example.browser.SnifferJs.isDashUrl(url)) {
            val dash = LinkExtractor.probeDashManifest(probeClient, url, referer, cookies, ua)
            return@withContext MediaMetaProbe(
                finalUrl = url,
                contentLength = dash?.representations?.firstOrNull()?.estimatedSizeBytes ?: -1L,
                mimeType = "application/dash+xml",
                contentDisposition = null,
                supportsRanges = false,
                isHls = false,
                isDash = true,
                dashProbe = dash
            )
        }

        // Try HEAD first
        val headReq = Request.Builder().url(url).applyHeaders(referer, cookies, ua).head().build()
        val headResult = runCatching {
            probeClient.newCall(headReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val mime = resp.header("Content-Type")?.substringBefore(';').orEmpty().trim()
                val disp = resp.header("Content-Disposition")
                val acceptRanges = resp.header("Accept-Ranges")?.contains("bytes", true) == true
                MediaMetaProbe(
                    finalUrl = resp.request.url.toString(),
                    contentLength = len,
                    mimeType = mime,
                    contentDisposition = disp,
                    supportsRanges = acceptRanges,
                    isHls = mime.contains("mpegurl", true)
                )
            }
        }.getOrNull()

        if (headResult != null && (headResult.contentLength > 0L || headResult.isHls || LinkExtractor.isHtmlMimeType(headResult.mimeType))) {
            if (headResult.isHls) {
                val hls = LinkExtractor.probeHlsPlaylist(probeClient, headResult.finalUrl, referer, cookies, ua)
                return@withContext headResult.copy(hlsProbe = hls, contentLength = hls?.estimatedSizeBytes ?: -1L)
            }
            return@withContext headResult
        }

        // Fallback to single-byte Range GET probe (many CDNs reject HEAD or omit Accept-Ranges)
        val rangeReq = Request.Builder()
            .url(url)
            .applyHeaders(referer, cookies, ua)
            .header("Range", "bytes=0-0")
            .get()
            .build()

        runCatching {
            probeClient.newCall(rangeReq).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 206) return@use null
                val contentRange = resp.header("Content-Range")
                val totalFromRange = contentRange?.substringAfter('/')?.toLongOrNull()
                val len = totalFromRange ?: resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val mime = resp.header("Content-Type")?.substringBefore(';').orEmpty().trim()
                val disp = resp.header("Content-Disposition")
                val supportsRanges = resp.code == 206 || contentRange != null
                MediaMetaProbe(
                    finalUrl = resp.request.url.toString(),
                    contentLength = len,
                    mimeType = mime,
                    contentDisposition = disp,
                    supportsRanges = supportsRanges,
                    isHls = mime.contains("mpegurl", true)
                )
            }
        }.getOrNull()
    }

    suspend fun probeHlsVariants(
        playlistUrl: String,
        referer: String = "",
        cookies: String = "",
        userAgent: String = ""
    ): HlsPlaylistProbe? = withContext(Dispatchers.IO) {
        LinkExtractor.probeHlsPlaylist(httpClient, playlistUrl, referer, cookies, userAgent)
    }

    fun enqueueDownload(item: DownloadItem, startImmediately: Boolean = true) {
        val initialStatus = when {
            startImmediately -> DownloadStatus.QUEUED
            else -> DownloadStatus.PAUSED
        }
        val prepared = item.copy(
            status = initialStatus,
            updatedAt = System.currentTimeMillis()
        )
        _downloads.update { listOf(prepared) + it }
        persistDownloads(force = true)

        if (startImmediately) {
            scheduleNextQueued()
            DownloadService.startOrUpdate(context)
        }
    }

    fun pauseDownload(id: String) {
        YtDlpEngine.cancel(id)
        LibTorrentEngine.pause(id)
        activeJobs.remove(id)?.cancel()
        updateItem(id) {
            it.copy(
                status = if (it.status == DownloadStatus.COMPLETED) it.status else DownloadStatus.PAUSED,
                pausedByNetwork = false,
                speedBytesPerSec = 0L,
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        scheduleNextQueued()
    }

    fun resumeDownload(id: String) {
        val item = _downloads.value.firstOrNull { it.id == id } ?: return
        if (item.status == DownloadStatus.COMPLETED) return
        updateItem(id) {
            it.copy(
                status = DownloadStatus.QUEUED,
                pausedByNetwork = false,
                errorMessage = "",
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        scheduleNextQueued()
        DownloadService.startOrUpdate(context)
    }

    /**
     * Cancels an active or paused download, removes partial temp files, and marks it removed.
     */
    fun cancelDownload(id: String) {
        deleteDownload(id, deleteFile = true)
    }

    /**
     * Replaces the download URL (e.g., when a signed CDN link expires) while preserving
     * filename, folder, and any partial progress already downloaded.
     */
    fun updateDownloadUrl(id: String, newUrl: String, restartNow: Boolean = false) {
        val trimmed = newUrl.trim()
        if (!trimmed.startsWith("http://", true) && !trimmed.startsWith("https://", true)) return
        activeJobs.remove(id)?.cancel()
        updateItem(id) {
            it.copy(
                url = trimmed,
                pausedByNetwork = false,
                errorMessage = "",
                speedBytesPerSec = 0L,
                status = if (restartNow) DownloadStatus.QUEUED else it.status,
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        if (restartNow) {
            scheduleNextQueued()
            DownloadService.startOrUpdate(context)
        }
    }

    fun redownload(id: String) {
        val item = _downloads.value.firstOrNull { it.id == id } ?: return
        if (item.type == DownloadType.TORRENT) return
        activeJobs.remove(id)?.cancel()
        deleteTempFor(id)
        if (item.savedPath.isNotBlank()) {
            runCatching { File(item.savedPath).delete() }
        }
        updateItem(id) {
            it.copy(
                status = DownloadStatus.QUEUED,
                downloadedBytes = 0L,
                completedSegments = 0,
                speedBytesPerSec = 0L,
                errorMessage = "",
                usedSingleStreamFallback = false,
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        scheduleNextQueued()
        DownloadService.startOrUpdate(context)
    }

    fun renameDownload(id: String, newName: String) {
        val sanitized = FormatUtils.sanitizeFileName(newName, "")
        val item = _downloads.value.firstOrNull { it.id == id } ?: return
        var updatedPath = item.savedPath
        if (item.savedPath.startsWith("content://")) {
            val uri = Uri.parse(item.savedPath)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, sanitized)
            }
            runCatching { context.contentResolver.update(uri, values, null, null) }
        } else if (item.savedPath.isNotBlank()) {
            val oldFile = File(item.savedPath)
            if (oldFile.exists()) {
                val target = File(oldFile.parentFile ?: subfolderDir(item.subfolder), sanitized)
                if (oldFile.renameTo(target)) {
                    updatedPath = target.absolutePath
                    indexMediaFile(target)
                }
            }
        }
        updateItem(id) {
            it.copy(
                fileName = sanitized,
                savedPath = updatedPath,
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
    }

    fun deleteDownload(id: String, deleteFile: Boolean = true) {
        LibTorrentEngine.remove(id, deleteFile)
        activeJobs.remove(id)?.cancel()
        val item = _downloads.value.firstOrNull { it.id == id }
        deleteTempFor(id)
        if (deleteFile && item != null && item.savedPath.isNotBlank()) {
            if (item.savedPath.startsWith("content://")) {
                runCatching { context.contentResolver.delete(Uri.parse(item.savedPath), null, null) }
            } else {
                runCatching { File(item.savedPath).delete() }
            }
        }
        _downloads.update { list -> list.filterNot { it.id == id } }
        persistDownloads(force = true)
        scheduleNextQueued()
    }

    fun pauseAll() {
        activeJobs.keys.forEach {
            YtDlpEngine.cancel(it)
            LibTorrentEngine.pause(it)
        }
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        _downloads.update { list ->
            list.map { item ->
                if (item.isActive) item.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L)
                else item
            }
        }
        persistDownloads(force = true)
    }

    fun resumeAll() {
        _downloads.update { list ->
            list.map { item ->
                if (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) {
                    item.copy(status = DownloadStatus.QUEUED, errorMessage = "")
                } else item
            }
        }
        persistDownloads(force = true)
        scheduleNextQueued()
        DownloadService.startOrUpdate(context)
    }

    private fun isYouTubeRelated(item: DownloadItem): Boolean {
        val u = item.url.lowercase(Locale.US)
        val p = item.pageUrl.lowercase(Locale.US)
        return u.contains("googlevideo.com") || u.contains("youtube.com/") || u.contains("youtu.be/") ||
            p.contains("youtube.com/") || p.contains("youtu.be/")
    }

    private fun scheduleNextQueued() {
        val currentSettings = _settings.value
        if (currentSettings.wifiOnly && !isOnWifi()) {
            return
        }
        val maxConcurrent = currentSettings.maxConcurrentDownloads.coerceIn(1, 5)
        while (activeJobs.size < maxConcurrent) {
            val activeYtCount = _downloads.value.count { it.id in activeJobs.keys && isYouTubeRelated(it) }
            val next = _downloads.value.firstOrNull { cand ->
                cand.status == DownloadStatus.QUEUED &&
                    !activeJobs.containsKey(cand.id) &&
                    (!isYouTubeRelated(cand) || activeYtCount < 2)
            } ?: break
            startJob(next)
        }
    }

    private fun startJob(item: DownloadItem) {
        val job = scope.launch {
            try {
                when (item.type) {
                    DownloadType.HLS -> runHlsDownload(item)
                    DownloadType.DASH -> {
                        // Resolve direct BaseURL if available, otherwise report clearly instead of saving raw XML
                        val dash = LinkExtractor.probeDashManifest(httpClient, item.url, item.referer, item.cookies, item.userAgent)
                        val directRep = dash?.representations?.firstOrNull { !it.isAudio && it.isDirectBaseUrl }
                            ?: dash?.representations?.firstOrNull { it.isDirectBaseUrl }
                        if (directRep != null && dash?.isDrmProtected != true) {
                            runHttpDownload(item.copy(url = directRep.url, mimeType = directRep.mimeType, type = DownloadType.HTTP))
                        } else {
                            val msg = if (dash?.isDrmProtected == true) {
                                "DRM-protected DASH stream cannot be downloaded"
                            } else {
                                "Segmented DASH (.mpd) requires a direct MP4/HLS link"
                            }
                            throw UnsupportedStreamException(msg)
                        }
                    }
                    DownloadType.MUXED -> runMuxedDownload(item)
                    DownloadType.YTDLP -> runYtDlpDownload(item)
                    DownloadType.HTTP -> runHttpDownload(item)
                    DownloadType.TORRENT -> runTorrentDownload(item)
                }
            } catch (_: CancellationException) {
                // Intentionally paused/cancelled
            } catch (e: Exception) {
                val (reason, friendlyMsg) = classifyFailure(e)
                updateItem(item.id) {
                    if (reason == DownloadFailureReason.NETWORK_OFFLINE) {
                        // Preserve partial files and mark pausedByNetwork so NetworkCallback resumes automatically
                        it.copy(
                            status = DownloadStatus.PAUSED,
                            pausedByNetwork = true,
                            speedBytesPerSec = 0L,
                            failureReason = reason,
                            errorMessage = "Waiting for internet — will auto-resume",
                            updatedAt = System.currentTimeMillis()
                        )
                    } else {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            pausedByNetwork = false,
                            speedBytesPerSec = 0L,
                            failureReason = reason,
                            errorMessage = friendlyMsg,
                            updatedAt = System.currentTimeMillis()
                        )
                    }
                }
                persistDownloads(force = true)
            } finally {
                activeJobs.remove(item.id)
                scheduleNextQueued()
                DownloadService.startOrUpdate(context)
            }
        }
        activeJobs[item.id] = job
    }

    private class UnsupportedStreamException(message: String) : IllegalStateException(message)

    private fun classifyFailure(e: Exception): Pair<DownloadFailureReason, String> {
        val msg = e.message.orEmpty()
        return when {
            e is UnsupportedStreamException -> DownloadFailureReason.UNSUPPORTED_STREAM to msg
            !isNetworkAvailable() ||
                e is UnknownHostException ||
                e is ConnectException ||
                e is SocketTimeoutException -> DownloadFailureReason.NETWORK_OFFLINE to "Waiting for internet — will auto-resume"
            msg.contains("HTTP 403", true) -> DownloadFailureReason.LINK_EXPIRED to "Link expired (HTTP 403) — tap Refresh Link or Update Link"
            msg.contains("HTTP 404", true) -> DownloadFailureReason.NOT_FOUND to "File not found on server (HTTP 404)"
            msg.contains("HTTP 429", true) || msg.contains("HTTP 503", true) -> DownloadFailureReason.RATE_LIMITED to "Server rate-limited the request — try fewer threads"
            msg.contains("ENOSPC", true) || msg.contains("space", true) -> DownloadFailureReason.STORAGE_ERROR to "Not enough storage space"
            msg.contains("HTTP 5", true) -> DownloadFailureReason.SERVER_ERROR to "Server error ($msg)"
            else -> DownloadFailureReason.UNKNOWN to (msg.ifBlank { "Download failed" })
        }
    }

    private fun effectiveThreadsFor(url: String, requested: Int): Int {
        val host = FormatUtils.extractHost(url)
        val limits = _settings.value.domainPartLimits
        val domainCap = limits.entries
            .firstOrNull { (domain, _) -> host == domain || host.endsWith(".$domain") }
            ?.value
        return if (domainCap != null) minOf(requested, domainCap).coerceIn(1, 16)
        else requested.coerceIn(1, 16)
    }

    private val MEDIA_EXTENSIONS = setOf(
        "mp4", "m4v", "webm", "mkv", "mov", "avi", "flv", "3gp", "ts", "m3u8", "mpd",
        "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav"
    )

    private fun isExpectingMedia(item: DownloadItem): Boolean {
        val ext = item.fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = item.mimeType.lowercase(Locale.US)
        return item.type == DownloadType.HLS ||
            item.type == DownloadType.DASH ||
            item.type == DownloadType.MUXED ||
            item.subfolder == DownloadSubfolder.VIDEOS ||
            item.subfolder == DownloadSubfolder.MUSIC ||
            mime.startsWith("video/") ||
            mime.startsWith("audio/") ||
            ext in MEDIA_EXTENSIONS
    }

    private fun rejectIfUnexpectedHtml(item: DownloadItem, contentType: String?) {
        if (LinkExtractor.isHtmlMimeType(contentType) && isExpectingMedia(item)) {
            throw UnsupportedStreamException("Server returned a webpage instead of a media file")
        }
    }

    private suspend fun tryRefreshYouTubeItem(item: DownloadItem): DownloadItem? {
        val pageUrl = item.pageUrl.trim()
        val lowerPage = pageUrl.lowercase(Locale.US)
        if (!lowerPage.contains("youtube.com/") && !lowerPage.contains("youtu.be/")) return null
        val fresh = runCatching {
            NewPipeEngine.extractStreams(httpClient, pageUrl, forceRefresh = true)
        }.getOrDefault(emptyList())
        if (fresh.isEmpty()) return null
        val isAudio = item.mimeType.startsWith("audio/", ignoreCase = true) ||
            item.qualityLabel.equals("Audio", ignoreCase = true) ||
            item.subfolder == DownloadSubfolder.MUSIC
        val desiredHeight = item.qualityLabel.removeSuffix("p").toIntOrNull() ?: 720
        val chosen = if (isAudio) {
            fresh.firstOrNull { it.isAudio } ?: fresh.first()
        } else {
            val videos = fresh.filterNot { it.isAudio }
            videos.filter { it.heightPx in 1..desiredHeight }.maxByOrNull { it.heightPx }
                ?: videos.minByOrNull { kotlin.math.abs(it.heightPx - desiredHeight) }
                ?: fresh.first()
        }
        return item.copy(
            url = chosen.url,
            audioTrackUrl = chosen.audioTrackUrl,
            mimeType = chosen.mimeType.ifBlank { item.mimeType },
            referer = chosen.referer.ifBlank { "https://www.youtube.com/" },
            userAgent = NewPipeEngine.USER_AGENT
        )
    }

    private fun ensureSufficientStorage(requiredBytes: Long) {
        if (requiredBytes <= 0L) return
        val available = runCatching {
            val stat = android.os.StatFs(tempRoot().absolutePath)
            stat.availableBytes
        }.getOrDefault(-1L)
        if (available in 1L until (requiredBytes + 10L * 1024L * 1024L)) {
            throw IOException("Not enough storage space (need ${FormatUtils.formatBytes(requiredBytes)}, free ${FormatUtils.formatBytes(available)})")
        }
    }

    private suspend fun runHttpDownload(initial: DownloadItem, allowRefresh: Boolean = true): Unit {
        updateItem(initial.id) { it.copy(status = DownloadStatus.PROBING, errorMessage = "") }
        val effectiveUa = effectiveUserAgent(initial.url, initial.userAgent)
        val meta = probeMediaMeta(initial.url, initial.referer, initial.cookies, effectiveUa)
        rejectIfUnexpectedHtml(initial, meta?.mimeType)
        val effectiveUrl = meta?.finalUrl ?: initial.url
        val totalBytes = if ((meta?.contentLength ?: -1L) > 0L) meta!!.contentLength else initial.totalBytes
        ensureSufficientStorage(totalBytes)
        val supportsRanges = meta?.supportsRanges ?: initial.supportsRanges
        val mime = meta?.mimeType?.takeIf { it.isNotBlank() } ?: initial.mimeType
        val itemWithUa = initial.copy(userAgent = effectiveUa)

        val dirTmp = stagingDir(initial.id)
        val stagedFile = File(dirTmp, "completed_" + FormatUtils.sanitizeFileName(initial.fileName, ""))

        updateItem(initial.id) {
            it.copy(
                url = effectiveUrl,
                totalBytes = totalBytes,
                supportsRanges = supportsRanges,
                mimeType = mime,
                status = DownloadStatus.DOWNLOADING
            )
        }
        persistDownloads(force = true)

        val desiredThreads = effectiveThreadsFor(effectiveUrl, initial.threads)
        val canSegment = supportsRanges && totalBytes >= 512 * 1024L && desiredThreads > 1 && !initial.usedSingleStreamFallback

        try {
            if (canSegment) {
                val result = trySegmentedDownload(initial.id, effectiveUrl, dirTmp, stagedFile, totalBytes, desiredThreads, itemWithUa)
                if (result == SegmentOutcome.FALLBACK_SINGLE) {
                    updateItem(initial.id) {
                        it.copy(
                            usedSingleStreamFallback = true,
                            threads = 1,
                            errorMessage = "Rate-limited (429/503) — fell back to 1x stream"
                        )
                    }
                    delay(1800)
                    runSingleStreamDownload(initial.id, effectiveUrl, File(dirTmp, "single.part"), stagedFile, totalBytes, itemWithUa)
                }
            } else {
                runSingleStreamDownload(initial.id, effectiveUrl, File(dirTmp, "single.part"), stagedFile, totalBytes, itemWithUa)
            }
        } catch (e: Exception) {
            if (allowRefresh && e.message?.contains("HTTP 403", true) == true && effectiveUrl.contains("googlevideo.com", true)) {
                val refreshed = tryRefreshYouTubeItem(itemWithUa)
                if (refreshed != null) {
                    if (refreshed.url != effectiveUrl) {
                        deleteTempFor(initial.id)
                        updateItem(initial.id) { it.copy(downloadedBytes = 0L, speedBytesPerSec = 0L) }
                    }
                    runHttpDownload(refreshed, allowRefresh = false)
                    return
                }
            }
            throw e
        }

        if (isExpectingMedia(initial) && stagedFile.length() < 1024L) {
            throw IllegalStateException("Downloaded file is empty or incomplete (${stagedFile.length()} B)")
        }

        val (publishedPath, finalSize) = publishToPublicDownloads(
            stagedFile,
            initial.fileName,
            initial.subfolder,
            mime,
            initial.customSubdir
        )
        if (initial.subtitleUrl.isNotBlank()) {
            downloadCompanionSubtitle(initial, initial.fileName)
        }
        deleteTempFor(initial.id)
        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.COMPLETED,
                savedPath = publishedPath,
                downloadedBytes = finalSize,
                totalBytes = finalSize,
                speedBytesPerSec = 0L,
                errorMessage = "",
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        DownloadService.notifyCompleted(context, initial.fileName, finalSize, initial.id)
    }

    private enum class SegmentOutcome { SUCCESS, FALLBACK_SINGLE }

    private suspend fun trySegmentedDownload(
        id: String,
        url: String,
        dirTmp: File,
        targetFile: File,
        totalBytes: Long,
        threadCount: Int,
        item: DownloadItem,
        partPrefix: String = "part",
        externalProgressBytes: AtomicLong? = null,
        externalTotalBytes: Long = -1L,
        externalLastSampleTime: AtomicLong? = null,
        externalLastSampleBytes: AtomicLong? = null
    ): SegmentOutcome = coroutineScope {
        val isGoogleVideo = url.contains("googlevideo.com", ignoreCase = true)
        val progressBytes = externalProgressBytes ?: AtomicLong(0L)
        val lastSampleTime = externalLastSampleTime ?: AtomicLong(System.currentTimeMillis())
        val lastSampleBytes = externalLastSampleBytes ?: AtomicLong(0L)
        val reportTotal = if (externalTotalBytes > 0L) externalTotalBytes else totalBytes
        val rateLimited = java.util.concurrent.atomic.AtomicBoolean(false)

        if (isGoogleVideo) {
            // Use YouTube's native ?range=start-end query parameter with ~2 MB chunks (NewPipe method).
            // This avoids googlevideo.com Range-header throttling (~30 KB/s) and prevents a slow 9 MB tail.
            val chunkSize = 2L * 1024L * 1024L
            val numChunks = ((totalBytes + chunkSize - 1L) / chunkSize).toInt().coerceAtLeast(1)
            val effectiveWorkers = threadCount.coerceIn(1, 4).coerceAtMost(numChunks)
            val chunkFiles = (0 until numChunks).map { idx ->
                val start = idx * chunkSize
                val end = minOf(totalBytes - 1L, start + chunkSize - 1L)
                Triple(idx, start..end, File(dirTmp, "${partPrefix}_chunk_$idx.tmp"))
            }
            val existingTotal = chunkFiles.sumOf { if (it.third.exists()) it.third.length() else 0L }
            if (externalProgressBytes == null) {
                progressBytes.set(existingTotal)
                lastSampleBytes.set(existingTotal)
            } else if (existingTotal > 0L) {
                progressBytes.addAndGet(existingTotal)
            }

            val nextChunkIdx = AtomicInteger(0)
            val maxRetries = _settings.value.maxRetries.coerceIn(1, 10)
            val baseDelayMs = (_settings.value.retryDelaySec.coerceIn(1, 30) * 1000L)
            val reqUa = effectiveUserAgent(url, item.userAgent)

            val workers = (0 until effectiveWorkers).map {
                async(Dispatchers.IO) {
                    while (isActive && !rateLimited.get()) {
                        val idx = nextChunkIdx.getAndIncrement()
                        if (idx >= numChunks) break
                        val (_, range, partFile) = chunkFiles[idx]
                        val expectedLen = range.last - range.first + 1
                        var existing = if (partFile.exists()) partFile.length() else 0L
                        if (existing >= expectedLen) continue

                        var attempt = 0
                        var chunkDone = false
                        while (attempt < maxRetries && isActive && !rateLimited.get() && !chunkDone) {
                            val reqStart = range.first + existing
                            val rangeSep = if (url.contains('?')) "&" else "?"
                            val rangedUrl = if (url.contains("range=", ignoreCase = true)) {
                                url.replace(Regex("""([?&])range=\d+-\d*""", RegexOption.IGNORE_CASE), "$1range=$reqStart-${range.last}")
                            } else {
                                "$url${rangeSep}range=$reqStart-${range.last}"
                            }
                            val req = Request.Builder()
                                .url(rangedUrl)
                                .applyHeaders(item.referer, item.cookies, reqUa)
                                .get()
                                .build()
                            try {
                                httpClient.newCall(req).execute().use { resp ->
                                    if (resp.code == 429 || resp.code == 503) {
                                        rateLimited.set(true)
                                        return@use
                                    }
                                    if (resp.code == 403 || resp.code == 404) {
                                        android.util.Log.w("WolfyDownload", "googlevideo HTTP ${resp.code} on chunk $idx")
                                        // Fail fast instead of sleeping in a retry loop on a dead/blocked URL
                                        throw UnsupportedStreamException("HTTP ${resp.code}")
                                    }
                                    if (resp.code != 206 && resp.code != 200) {
                                        throw IllegalStateException("HTTP ${resp.code}")
                                    }
                                    rejectIfUnexpectedHtml(item, resp.header("Content-Type"))
                                    val body = resp.body ?: throw IllegalStateException("Empty body")
                                    val append = (resp.code == 206 || rangedUrl.contains("range=", ignoreCase = true)) && existing > 0L
                                    RandomAccessFile(partFile, "rw").use { raf ->
                                        if (append) raf.seek(existing) else {
                                            raf.setLength(0L)
                                            progressBytes.addAndGet(-existing)
                                            existing = 0L
                                        }
                                        val buf = ByteArray(64 * 1024)
                                        val stream = body.byteStream()
                                        while (isActive && !rateLimited.get()) {
                                            val read = stream.read(buf)
                                            if (read == -1) break
                                            raf.write(buf, 0, read)
                                            existing += read
                                            val totalNow = progressBytes.addAndGet(read.toLong())
                                            applySpeedLimit(read, effectiveWorkers)
                                            maybeReportProgress(id, totalNow, reportTotal, lastSampleTime, lastSampleBytes)
                                        }
                                    }
                                    if (existing >= expectedLen) {
                                        chunkDone = true
                                    } else if (!rateLimited.get()) {
                                        throw IOException("Incomplete chunk $idx ($existing/$expectedLen)")
                                    }
                                }
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (ue: UnsupportedStreamException) {
                                throw ue
                            } catch (e: Exception) {
                                attempt++
                                if (attempt >= maxRetries) throw e
                                delay((baseDelayMs * attempt).coerceAtMost(15_000L))
                            }
                        }
                        if (!chunkDone && !rateLimited.get()) {
                            throw IOException("Chunk $idx failed after retries")
                        }
                    }
                }
            }

            workers.awaitAll()
            if (rateLimited.get()) {
                return@coroutineScope SegmentOutcome.FALLBACK_SINGLE
            }

            if (externalProgressBytes == null) {
                updateItem(id) { it.copy(status = DownloadStatus.MERGING, speedBytesPerSec = 0L) }
            }
            BufferedOutputStream(FileOutputStream(targetFile), 64 * 1024).use { out ->
                val buf = ByteArray(64 * 1024)
                for ((_, _, partFile) in chunkFiles) {
                    if (!partFile.exists() || partFile.length() == 0L) {
                        throw IOException("Missing downloaded chunk ${partFile.name}")
                    }
                    FileInputStream(partFile).use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            out.write(buf, 0, read)
                        }
                    }
                }
            }
            return@coroutineScope SegmentOutcome.SUCCESS
        }

        val partSize = totalBytes / threadCount

        val parts = (0 until threadCount).map { idx ->
            val start = idx * partSize
            val end = if (idx == threadCount - 1) totalBytes - 1 else (start + partSize - 1)
            val partFile = File(dirTmp, "${partPrefix}_$idx.tmp")
            Triple(idx, start..end, partFile)
        }

        // Pre-seed progress from existing partial files
        val existingTotal = parts.sumOf { if (it.third.exists()) it.third.length() else 0L }
        if (externalProgressBytes == null) {
            progressBytes.set(existingTotal)
            lastSampleBytes.set(existingTotal)
        } else if (existingTotal > 0L) {
            progressBytes.addAndGet(existingTotal)
        }

        val jobs = parts.map { (_, range, partFile) ->
            async(Dispatchers.IO) {
                val expectedLen = range.last - range.first + 1
                var existing = if (partFile.exists()) partFile.length() else 0L
                if (existing >= expectedLen) return@async

                val maxRetries = _settings.value.maxRetries.coerceIn(1, 10)
                val baseDelayMs = (_settings.value.retryDelaySec.coerceIn(1, 30) * 1000L)
                var attempt = 0
                while (attempt < maxRetries && isActive && !rateLimited.get()) {
                    val reqStart = range.first + existing
                    val req = Request.Builder()
                        .url(url)
                        .applyHeaders(item.referer, item.cookies, item.userAgent)
                        .header("Range", "bytes=$reqStart-${range.last}")
                        .get()
                        .build()
                    try {
                        httpClient.newCall(req).execute().use { resp ->
                            if (resp.code == 429 || resp.code == 503) {
                                rateLimited.set(true)
                                return@async
                            }
                            if (resp.code != 206 && resp.code != 200) {
                                throw IllegalStateException("HTTP ${resp.code}")
                            }
                            rejectIfUnexpectedHtml(item, resp.header("Content-Type"))
                            val body = resp.body ?: throw IllegalStateException("Empty body")
                            val append = resp.code == 206 && existing > 0L
                            RandomAccessFile(partFile, "rw").use { raf ->
                                if (append) raf.seek(existing) else {
                                    raf.setLength(0L)
                                    progressBytes.addAndGet(-existing)
                                    existing = 0L
                                }
                                val buf = ByteArray(64 * 1024)
                                val stream = body.byteStream()
                                while (isActive && !rateLimited.get()) {
                                    val read = stream.read(buf)
                                    if (read == -1) break
                                    raf.write(buf, 0, read)
                                    existing += read
                                    val totalNow = progressBytes.addAndGet(read.toLong())
                                    applySpeedLimit(read, threadCount)
                                    maybeReportProgress(id, totalNow, reportTotal, lastSampleTime, lastSampleBytes)
                                }
                            }
                        }
                        return@async
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (ue: UnsupportedStreamException) {
                        throw ue
                    } catch (e: Exception) {
                        attempt++
                        if (attempt >= maxRetries) throw e
                        delay((baseDelayMs * attempt).coerceAtMost(15_000L))
                    }
                }
            }
        }

        jobs.awaitAll()
        if (rateLimited.get()) {
            return@coroutineScope SegmentOutcome.FALLBACK_SINGLE
        }

        if (externalProgressBytes == null) {
            updateItem(id) { it.copy(status = DownloadStatus.MERGING, speedBytesPerSec = 0L) }
        }
        BufferedOutputStream(FileOutputStream(targetFile), 64 * 1024).use { out ->
            val buf = ByteArray(64 * 1024)
            for ((_, _, partFile) in parts) {
                FileInputStream(partFile).use { input ->
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        out.write(buf, 0, read)
                    }
                }
            }
        }
        SegmentOutcome.SUCCESS
    }

    private suspend fun runSingleStreamDownload(
        id: String,
        url: String,
        tempFile: File,
        targetFile: File,
        knownTotal: Long,
        item: DownloadItem,
        externalProgressBytes: AtomicLong? = null,
        externalTotalBytes: Long = -1L,
        externalLastSampleTime: AtomicLong? = null,
        externalLastSampleBytes: AtomicLong? = null
    ) = withContext(Dispatchers.IO) {
        val maxRetries = _settings.value.maxRetries.coerceIn(1, 10)
        var attempt = 0
        var backoffMs = (_settings.value.retryDelaySec.coerceIn(1, 30) * 1000L)
        var lastError: Exception? = null
        var seededExternal = false
        while (attempt < maxRetries && isActive) {
            val existing = if (tempFile.exists()) tempFile.length() else 0L
            val reqBuilder = Request.Builder()
                .url(url)
                .applyHeaders(item.referer, item.cookies, item.userAgent)
                .get()
            if (existing > 0L) {
                reqBuilder.header("Range", "bytes=$existing-")
            }

            try {
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code == 429 || resp.code == 503) {
                        attempt++
                        lastError = IllegalStateException("Server returned HTTP ${resp.code}")
                        if (attempt >= maxRetries) {
                            throw lastError!!
                        }
                        val retryAfterSec = resp.header("Retry-After")?.toLongOrNull()
                        val waitMs = if (retryAfterSec != null) (retryAfterSec * 1000L).coerceIn(1000L, 15_000L) else backoffMs
                        updateItem(id) {
                            it.copy(
                                speedBytesPerSec = 0L,
                                errorMessage = "Server busy (HTTP ${resp.code}), retrying in ${waitMs / 1000}s…"
                            )
                        }
                        delay(waitMs)
                        backoffMs = (backoffMs * 2).coerceAtMost(15_000L)
                        return@use
                    }
                    if (resp.code == 403 || resp.code == 404) {
                        throw UnsupportedStreamException("HTTP ${resp.code}")
                    }
                    if (!resp.isSuccessful && resp.code != 206) {
                        throw IllegalStateException("Server returned HTTP ${resp.code}")
                    }
                    rejectIfUnexpectedHtml(item, resp.header("Content-Type"))
                    val body = resp.body ?: throw IllegalStateException("Empty response body")
                    val append = resp.code == 206 && existing > 0L
                    val trackTotal = when {
                        append -> resp.header("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: knownTotal
                        else -> resp.header("Content-Length")?.toLongOrNull() ?: knownTotal
                    }
                    val reportTotal = if (externalTotalBytes > 0L) externalTotalBytes else trackTotal
                    var downloaded = if (append) existing else 0L
                    val lastSampleTime = externalLastSampleTime ?: AtomicLong(System.currentTimeMillis())
                    val lastSampleBytes = externalLastSampleBytes ?: AtomicLong(downloaded)
                    if (externalProgressBytes != null && !seededExternal && append) {
                        externalProgressBytes.addAndGet(existing)
                        seededExternal = true
                    }

                    FileOutputStream(tempFile, append).use { out ->
                        val buf = ByteArray(64 * 1024)
                        val stream = body.byteStream()
                        while (isActive) {
                            val read = stream.read(buf)
                            if (read == -1) break
                            out.write(buf, 0, read)
                            downloaded += read
                            val reportBytes = externalProgressBytes?.addAndGet(read.toLong()) ?: downloaded
                            applySpeedLimit(read, 1)
                            maybeReportProgress(id, reportBytes, reportTotal, lastSampleTime, lastSampleBytes)
                        }
                    }

                    if (!isActive) throw CancellationException("Paused")
                    if (tempFile.canonicalFile != targetFile.canonicalFile) {
                        targetFile.parentFile?.mkdirs()
                        if (targetFile.exists()) targetFile.delete()
                        if (!tempFile.renameTo(targetFile)) {
                            tempFile.copyTo(targetFile, overwrite = true)
                            tempFile.delete()
                        }
                    }
                    return@withContext
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (ue: UnsupportedStreamException) {
                throw ue
            } catch (e: Exception) {
                lastError = e
                attempt++
                if (attempt >= maxRetries) throw e
                delay(backoffMs)
                backoffMs = (backoffMs * 2).coerceAtMost(15_000L)
            }
        }
        if (isActive) {
            throw (lastError ?: IllegalStateException("Download failed after $maxRetries retries"))
        }
    }

    private suspend fun runHlsDownload(initial: DownloadItem) = withContext(Dispatchers.IO) {
        updateItem(initial.id) { it.copy(status = DownloadStatus.PROBING, errorMessage = "") }
        var probe = LinkExtractor.probeHlsPlaylist(httpClient, initial.url, initial.referer, initial.cookies, initial.userAgent)
            ?: throw IllegalStateException("Could not parse HLS playlist")

        // If user handed a master playlist, pick highest variant automatically
        if (probe.isMaster && probe.variants.isNotEmpty()) {
            val best = probe.variants.first()
            probe = LinkExtractor.probeHlsPlaylist(httpClient, best.url, initial.referer, initial.cookies, initial.userAgent)
                ?: throw IllegalStateException("Could not parse HLS variant playlist")
        }
        if (probe.hasUnsupportedEncryption) {
            throw UnsupportedStreamException("Encrypted/DRM HLS stream (${probe.unsupportedMethod}) is not supported")
        }
        val segments = probe.segmentUrls
        if (segments.isEmpty()) throw IllegalStateException("HLS playlist contains no media segments")

        val isSubtitlePlaylist = isSubtitleDownload(initial) ||
            segments.firstOrNull()?.substringBefore('?')?.substringBefore('#')?.let {
                it.endsWith(".vtt", true) || it.endsWith(".webvtt", true) || it.endsWith(".srt", true)
            } == true
        val isFmp4 = !isSubtitlePlaylist && probe.initMapUrl.isNotBlank()
        val outFileName = when {
            isSubtitlePlaylist -> {
                val base = initial.fileName.substringBeforeLast('.', initial.fileName)
                if (initial.fileName.endsWith(".vtt", true)) "$base.vtt" else "$base.srt"
            }
            isFmp4 -> {
                val base = initial.fileName.substringBeforeLast('.', initial.fileName)
                "$base.mp4"
            }
            else -> ensureTsOrMp4(initial.fileName)
        }
        val outMime = when {
            isSubtitlePlaylist -> if (outFileName.endsWith(".vtt", true)) "text/vtt" else "application/x-subrip"
            isFmp4 -> "video/mp4"
            else -> "video/mp2t"
        }

        val dirTmp = stagingDir(initial.id)
        val stagedFile = File(dirTmp, "hls_merged_" + FormatUtils.sanitizeFileName(outFileName, ""))
        val keyCache = ConcurrentHashMap<String, ByteArray>()

        // Download fMP4 initialization segment (#EXT-X-MAP) if present
        val initFile = if (isFmp4) File(dirTmp, "init.mp4") else null
        if (initFile != null && (!initFile.exists() || initFile.length() == 0L)) {
            val initReq = Request.Builder()
                .url(probe.initMapUrl)
                .applyHeaders(initial.referer, initial.cookies, initial.userAgent)
                .get()
                .build()
            httpClient.newCall(initReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("HLS init segment HTTP ${resp.code}")
                val body = resp.body ?: throw IllegalStateException("Empty HLS init segment")
                FileOutputStream(initFile).use { out -> body.byteStream().copyTo(out) }
            }
        }

        val effectiveTotal = if (probe.estimatedSizeBytes > 0L) probe.estimatedSizeBytes else initial.totalBytes
        val parallelism = effectiveThreadsFor(initial.url, initial.threads).coerceIn(1, 8)

        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.DOWNLOADING,
                fileName = outFileName,
                segmentCount = segments.size,
                totalBytes = effectiveTotal,
                threads = parallelism
            )
        }
        persistDownloads(force = true)

        val totalBytesWritten = AtomicLong(initFile?.length() ?: 0L)
        val completed = AtomicInteger(0)
        val lastSampleTime = AtomicLong(System.currentTimeMillis())
        val lastSampleBytes = AtomicLong(totalBytesWritten.get())
        val segExt = if (isFmp4) "m4s" else "ts"
        val maxRetries = _settings.value.maxRetries.coerceIn(1, 10)
        val baseDelayMs = (_settings.value.retryDelaySec.coerceIn(1, 30) * 1000L)
        val semaphore = Semaphore(parallelism)

        coroutineScope {
            segments.mapIndexed { index, segUrl ->
                async {
                    semaphore.withPermit {
                        if (!isActive) throw CancellationException("Paused")
                        val segFile = File(dirTmp, String.format(Locale.US, "seg_%05d.%s", index, segExt))
                        if (segFile.exists() && segFile.length() > 0L) {
                            val nowBytes = totalBytesWritten.addAndGet(segFile.length())
                            val done = completed.incrementAndGet()
                            maybeReportProgress(initial.id, nowBytes, effectiveTotal, lastSampleTime, lastSampleBytes, done, segments.size)
                            return@withPermit
                        }

                        val keyInfo = probe.segmentKeys.getOrNull(index)
                        val keyBytes = if (keyInfo != null && keyInfo.method == "AES-128") {
                            keyCache[keyInfo.uri] ?: run {
                                val keyReq = Request.Builder()
                                    .url(keyInfo.uri)
                                    .applyHeaders(initial.referer, initial.cookies, initial.userAgent)
                                    .get()
                                    .build()
                                val fetched = httpClient.newCall(keyReq).execute().use { resp ->
                                    if (!resp.isSuccessful) throw IllegalStateException("HLS key HTTP ${resp.code}")
                                    resp.body?.bytes() ?: throw IllegalStateException("Empty HLS key")
                                }
                                if (fetched.size != 16) {
                                    throw UnsupportedStreamException("Invalid AES-128 key length (${fetched.size} bytes)")
                                }
                                keyCache.putIfAbsent(keyInfo.uri, fetched) ?: fetched
                            }
                        } else null

                        val req = Request.Builder()
                            .url(segUrl)
                            .applyHeaders(initial.referer, initial.cookies, initial.userAgent)
                            .get()
                            .build()
                        val partFile = File(dirTmp, String.format(Locale.US, "seg_%05d.%s.part", index, segExt))
                        var segOk = false
                        var tries = 0
                        var lastSegError: Exception? = null
                        while (!segOk && tries < maxRetries && isActive) {
                            var segBytes = 0L
                            try {
                                httpClient.newCall(req).execute().use { resp ->
                                    if (resp.code == 429 || resp.code == 503) {
                                        tries++
                                        lastSegError = IllegalStateException("Segment HTTP ${resp.code}")
                                        if (tries < maxRetries) {
                                            delay((baseDelayMs * tries).coerceAtMost(12_000L))
                                        }
                                        return@use
                                    }
                                    if (!resp.isSuccessful) throw IllegalStateException("Segment HTTP ${resp.code}")
                                    val body = resp.body ?: throw IllegalStateException("Empty segment")
                                    if (keyBytes != null && keyInfo != null) {
                                        val rawBytes = body.bytes()
                                        val iv = buildHlsIv(keyInfo.ivHex, probe.mediaSequence + index)
                                        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                                        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(iv))
                                        val decrypted = cipher.doFinal(rawBytes)
                                        FileOutputStream(partFile).use { it.write(decrypted) }
                                        segBytes = decrypted.size.toLong()
                                        val nowBytes = totalBytesWritten.addAndGet(segBytes)
                                        applySpeedLimit(decrypted.size, parallelism)
                                        maybeReportProgress(initial.id, nowBytes, effectiveTotal, lastSampleTime, lastSampleBytes, completed.get(), segments.size)
                                    } else {
                                        FileOutputStream(partFile).use { out ->
                                            val buf = ByteArray(64 * 1024)
                                            val input = body.byteStream()
                                            while (isActive) {
                                                val read = input.read(buf)
                                                if (read == -1) break
                                                out.write(buf, 0, read)
                                                segBytes += read
                                                val nowBytes = totalBytesWritten.addAndGet(read.toLong())
                                                applySpeedLimit(read, parallelism)
                                                maybeReportProgress(initial.id, nowBytes, effectiveTotal, lastSampleTime, lastSampleBytes, completed.get(), segments.size)
                                            }
                                        }
                                        if (!isActive) {
                                            throw CancellationException("Paused")
                                        }
                                    }
                                    if (!partFile.renameTo(segFile)) {
                                        partFile.copyTo(segFile, overwrite = true)
                                        partFile.delete()
                                    }
                                    segOk = true
                                }
                            } catch (ce: CancellationException) {
                                if (segBytes > 0L) totalBytesWritten.addAndGet(-segBytes)
                                partFile.delete()
                                throw ce
                            } catch (ue: UnsupportedStreamException) {
                                if (segBytes > 0L) totalBytesWritten.addAndGet(-segBytes)
                                partFile.delete()
                                throw ue
                            } catch (e: Exception) {
                                if (segBytes > 0L) totalBytesWritten.addAndGet(-segBytes)
                                partFile.delete()
                                lastSegError = e
                                tries++
                                if (tries >= maxRetries) throw e
                                delay((baseDelayMs * tries).coerceAtMost(10_000L))
                            }
                        }
                        if (!segOk && isActive) {
                            throw (lastSegError ?: IllegalStateException("Failed downloading segment ${index + 1}/${segments.size}"))
                        }
                        val done = completed.incrementAndGet()
                        maybeReportProgress(initial.id, totalBytesWritten.get(), effectiveTotal, lastSampleTime, lastSampleBytes, done, segments.size)
                    }
                }
            }.awaitAll()
        }

        updateItem(initial.id) { it.copy(status = DownloadStatus.MERGING, speedBytesPerSec = 0L) }
        if (isSubtitlePlaylist) {
            val segExt = if (isFmp4) "m4s" else "ts"
            val combined = StringBuilder()
            for (index in segments.indices) {
                val segFile = File(dirTmp, String.format(Locale.US, "seg_%05d.%s", index, segExt))
                if (segFile.exists()) {
                    combined.append(segFile.readText(Charsets.UTF_8)).append("\n\n")
                }
            }
            val finalText = if (outFileName.endsWith(".srt", true)) {
                LinkExtractor.vttToSrt(combined.toString())
            } else {
                combined.toString()
            }
            stagedFile.writeText(finalText, Charsets.UTF_8)
        } else {
            BufferedOutputStream(FileOutputStream(stagedFile), 64 * 1024).use { out ->
                val buf = ByteArray(64 * 1024)
                if (initFile != null && initFile.exists()) {
                    FileInputStream(initFile).use { input ->
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            out.write(buf, 0, read)
                        }
                    }
                }
                val segExt = if (isFmp4) "m4s" else "ts"
                for (index in segments.indices) {
                    val segFile = File(dirTmp, String.format(Locale.US, "seg_%05d.%s", index, segExt))
                    if (segFile.exists()) {
                        FileInputStream(segFile).use { input ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                out.write(buf, 0, read)
                            }
                        }
                    }
                }
            }
        }
        val (publishedPath, finalSize) = publishToPublicDownloads(
            stagedFile,
            outFileName,
            initial.subfolder,
            outMime,
            initial.customSubdir
        )
        if (!isSubtitlePlaylist && initial.subtitleUrl.isNotBlank()) {
            downloadCompanionSubtitle(initial, outFileName)
        }
        deleteTempFor(initial.id)
        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.COMPLETED,
                savedPath = publishedPath,
                mimeType = outMime,
                downloadedBytes = finalSize,
                totalBytes = finalSize,
                completedSegments = segments.size,
                speedBytesPerSec = 0L,
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        DownloadService.notifyCompleted(context, outFileName, finalSize, initial.id)
    }

    private fun buildHlsIv(ivHex: String, sequenceNumber: Long): ByteArray {
        val iv = ByteArray(16)
        if (ivHex.isNotBlank()) {
            val padded = ivHex.padStart(32, '0').takeLast(32)
            for (i in 0 until 16) {
                iv[i] = padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } else {
            var seq = sequenceNumber
            for (i in 15 downTo 8) {
                iv[i] = (seq and 0xFFL).toByte()
                seq = seq ushr 8
            }
        }
        return iv
    }

    private suspend fun runMuxedDownload(initial: DownloadItem, allowRefresh: Boolean = true): Unit = withContext(Dispatchers.IO) {
        val dirTmp = stagingDir(initial.id)
        val videoPart = File(dirTmp, "video_track.part")
        val videoTemp = File(dirTmp, "video_track.mp4")
        val audioPart = File(dirTmp, "audio_track.part")
        val audioTemp = File(dirTmp, "audio_track.m4a")
        val stagedFile = File(dirTmp, "muxed_" + FormatUtils.sanitizeFileName(initial.fileName, "mp4"))

        val effectiveUa = effectiveUserAgent(initial.url, initial.userAgent)
        val itemWithUa = initial.copy(userAgent = effectiveUa)

        updateItem(initial.id) { it.copy(status = DownloadStatus.PROBING, errorMessage = "") }
        val videoMeta = probeMediaMeta(initial.url, initial.referer, initial.cookies, effectiveUa)
        val audioMeta = if (initial.audioTrackUrl.isNotBlank()) {
            probeMediaMeta(initial.audioTrackUrl, initial.referer, initial.cookies, effectiveUserAgent(initial.audioTrackUrl, effectiveUa))
        } else null

        val vTotal = videoMeta?.contentLength?.takeIf { it > 0L } ?: -1L
        val aTotal = audioMeta?.contentLength?.takeIf { it > 0L } ?: -1L
        val combinedTotal = when {
            vTotal > 0L && aTotal > 0L -> vTotal + aTotal
            vTotal > 0L -> vTotal
            initial.totalBytes > 0L -> initial.totalBytes
            else -> -1L
        }
        ensureSufficientStorage(combinedTotal)

        val isGoogleVideo = initial.url.contains("googlevideo.com", ignoreCase = true)
        val desiredThreads = effectiveThreadsFor(initial.url, initial.threads).coerceIn(1, 16)
        val vThreads = if (isGoogleVideo) minOf(desiredThreads, 3).coerceAtLeast(1) else if (audioMeta != null) (desiredThreads - 2).coerceAtLeast(2) else desiredThreads
        val aThreads = if (isGoogleVideo) 2 else if (audioMeta != null) (desiredThreads - vThreads).coerceAtLeast(1) else 1

        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.DOWNLOADING,
                totalBytes = if (combinedTotal > 0L) combinedTotal else it.totalBytes,
                threads = vThreads + if (audioMeta != null) aThreads else 0
            )
        }
        persistDownloads(force = true)

        val sharedProgress = AtomicLong(0L)
        val sharedLastTime = AtomicLong(System.currentTimeMillis())
        val sharedLastBytes = AtomicLong(0L)

        try {
            coroutineScope {
                val videoJob = async(Dispatchers.IO) {
                    val vUrl = videoMeta?.finalUrl ?: initial.url
                    val canSegmentVideo = (videoMeta?.supportsRanges == true || vUrl.contains("googlevideo.com", true)) &&
                        vTotal >= 512 * 1024L && vThreads > 1 && !initial.usedSingleStreamFallback
                    if (canSegmentVideo) {
                        val outcome = trySegmentedDownload(
                            id = initial.id,
                            url = vUrl,
                            dirTmp = dirTmp,
                            targetFile = videoTemp,
                            totalBytes = vTotal,
                            threadCount = vThreads,
                            item = itemWithUa,
                            partPrefix = "vpart",
                            externalProgressBytes = sharedProgress,
                            externalTotalBytes = combinedTotal,
                            externalLastSampleTime = sharedLastTime,
                            externalLastSampleBytes = sharedLastBytes
                        )
                        if (outcome == SegmentOutcome.FALLBACK_SINGLE) {
                            delay(1200)
                            runSingleStreamDownload(
                                initial.id, vUrl, videoPart, videoTemp, vTotal, itemWithUa,
                                externalProgressBytes = sharedProgress,
                                externalTotalBytes = combinedTotal,
                                externalLastSampleTime = sharedLastTime,
                                externalLastSampleBytes = sharedLastBytes
                            )
                        }
                    } else {
                        runSingleStreamDownload(
                            initial.id, vUrl, videoPart, videoTemp, vTotal, itemWithUa,
                            externalProgressBytes = sharedProgress,
                            externalTotalBytes = combinedTotal,
                            externalLastSampleTime = sharedLastTime,
                            externalLastSampleBytes = sharedLastBytes
                        )
                    }
                }

                val audioJob = if (initial.audioTrackUrl.isNotBlank()) {
                    async(Dispatchers.IO) {
                        val aUrl = audioMeta?.finalUrl ?: initial.audioTrackUrl
                        val aItem = itemWithUa.copy(userAgent = effectiveUserAgent(aUrl, effectiveUa))
                        val canSegmentAudio = (audioMeta?.supportsRanges == true || aUrl.contains("googlevideo.com", true)) &&
                            aTotal >= 256 * 1024L && aThreads >= 1 && !initial.usedSingleStreamFallback
                        if (canSegmentAudio) {
                            val outcome = trySegmentedDownload(
                                id = initial.id,
                                url = aUrl,
                                dirTmp = dirTmp,
                                targetFile = audioTemp,
                                totalBytes = aTotal,
                                threadCount = aThreads,
                                item = aItem,
                                partPrefix = "apart",
                                externalProgressBytes = sharedProgress,
                                externalTotalBytes = combinedTotal,
                                externalLastSampleTime = sharedLastTime,
                                externalLastSampleBytes = sharedLastBytes
                            )
                            if (outcome == SegmentOutcome.FALLBACK_SINGLE) {
                                delay(1200)
                                runSingleStreamDownload(
                                    initial.id, aUrl, audioPart, audioTemp, aTotal, aItem,
                                    externalProgressBytes = sharedProgress,
                                    externalTotalBytes = combinedTotal,
                                    externalLastSampleTime = sharedLastTime,
                                    externalLastSampleBytes = sharedLastBytes
                                )
                            }
                        } else {
                            runSingleStreamDownload(
                                initial.id, aUrl, audioPart, audioTemp, aTotal, aItem,
                                externalProgressBytes = sharedProgress,
                                externalTotalBytes = combinedTotal,
                                externalLastSampleTime = sharedLastTime,
                                externalLastSampleBytes = sharedLastBytes
                            )
                        }
                    }
                } else null

                videoJob.await()
                audioJob?.await()
            }
        } catch (e: Exception) {
            if (allowRefresh && e.message?.contains("HTTP 403", true) == true && isGoogleVideo) {
                val refreshed = tryRefreshYouTubeItem(itemWithUa)
                if (refreshed != null) {
                    if (refreshed.url != initial.url) {
                        deleteTempFor(initial.id)
                        updateItem(initial.id) { it.copy(downloadedBytes = 0L, speedBytesPerSec = 0L) }
                    }
                    runMuxedDownload(refreshed, allowRefresh = false)
                    return@withContext
                }
            }
            throw e
        }

        if (videoTemp.length() < 1024L) {
            throw IllegalStateException("Video track is empty or incomplete (${videoTemp.length()} B)")
        }

        if (initial.audioTrackUrl.isNotBlank()) {
            if (audioTemp.length() < 1024L) {
                throw IllegalStateException("Audio track is empty or incomplete (${audioTemp.length()} B)")
            }
            updateItem(initial.id) { it.copy(status = DownloadStatus.MERGING, speedBytesPerSec = 0L) }
            val res = MediaMuxerHelper.muxVideoAndAudio(videoTemp, audioTemp, stagedFile)
            res.getOrThrow()
        } else {
            videoTemp.copyTo(stagedFile, overwrite = true)
        }

        if (stagedFile.length() < 1024L) {
            throw IllegalStateException("Muxed video is empty or corrupted (${stagedFile.length()} B)")
        }

        val (publishedPath, finalSize) = publishToPublicDownloads(
            stagedFile,
            initial.fileName,
            initial.subfolder,
            "video/mp4",
            initial.customSubdir
        )
        if (initial.subtitleUrl.isNotBlank()) {
            downloadCompanionSubtitle(initial, initial.fileName)
        }
        deleteTempFor(initial.id)
        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.COMPLETED,
                savedPath = publishedPath,
                downloadedBytes = finalSize,
                totalBytes = finalSize,
                speedBytesPerSec = 0L,
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        DownloadService.notifyCompleted(context, initial.fileName, finalSize, initial.id)
    }

    private fun isSubtitleDownload(item: DownloadItem): Boolean {
        val ext = item.fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = item.mimeType.lowercase(Locale.US)
        return ext in setOf("srt", "vtt", "webvtt", "ass", "ssa") ||
            mime.contains("subrip") || mime.contains("text/vtt")
    }

    /**
     * Fetches the user-selected companion subtitle (direct .vtt/.srt or HLS subtitle .m3u8),
     * converts WebVTT to clean SRT for universal player compatibility, and saves
     * `<video_base>.<lang>.srt` right beside the video file. Failures never break the video download.
     */
    private suspend fun downloadCompanionSubtitle(item: DownloadItem, videoFileName: String) = withContext(Dispatchers.IO) {
        runCatching {
            val subUrl = item.subtitleUrl.trim()
            if (subUrl.isBlank()) return@runCatching
            val rawText = if (subUrl.contains(".m3u8", ignoreCase = true)) {
                val subProbe = LinkExtractor.probeHlsPlaylist(httpClient, subUrl, item.referer, item.cookies, item.userAgent)
                    ?: return@runCatching
                val builder = StringBuilder()
                for (segUrl in subProbe.segmentUrls) {
                    val segReq = Request.Builder()
                        .url(segUrl)
                        .applyHeaders(item.referer, item.cookies, item.userAgent)
                        .get()
                        .build()
                    runCatching {
                        httpClient.newCall(segReq).execute().use { resp ->
                            if (resp.isSuccessful) {
                                resp.body?.string()?.let { builder.append(it).append("\n\n") }
                            }
                        }
                    }
                }
                builder.toString()
            } else {
                val req = Request.Builder()
                    .url(subUrl)
                    .applyHeaders(item.referer, item.cookies, item.userAgent)
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching
                    resp.body?.string().orEmpty()
                }
            }
            if (rawText.isBlank()) return@runCatching
            val srtText = if (subUrl.endsWith(".srt", ignoreCase = true) && !rawText.trimStart().startsWith("WEBVTT", true)) {
                rawText
            } else {
                LinkExtractor.vttToSrt(rawText)
            }
            val baseName = videoFileName.substringBeforeLast('.', videoFileName)
            val langSlug = item.subtitleLang.ifBlank { item.subtitleName }
                .lowercase(Locale.US)
                .replace(Regex("[^a-z0-9-]+"), "")
                .take(12)
                .ifBlank { "sub" }
            val subFileName = "$baseName.$langSlug.srt"
            val stagedSub = File(stagingDir(item.id), subFileName)
            stagedSub.writeText(srtText, Charsets.UTF_8)
            publishToPublicDownloads(
                stagedSub,
                subFileName,
                item.subfolder,
                "application/x-subrip",
                item.customSubdir
            )
        }
    }

    private suspend fun runYtDlpDownload(initial: DownloadItem) = withContext(Dispatchers.IO) {
        val isAudio = initial.mimeType.startsWith("audio/", ignoreCase = true) ||
            initial.qualityLabel.equals("Audio", ignoreCase = true)

        // Primary fast path: resolve YouTube playlist/video items via NewPipeEngine FIRST
        // and download using Wolfy's own multi-threaded DownloadEngine + MediaMuxer.
        val lowerUrl = initial.url.lowercase(Locale.US)
        if (lowerUrl.contains("youtube.com/") || lowerUrl.contains("youtu.be/")) {
            updateItem(initial.id) {
                it.copy(status = DownloadStatus.PROBING, errorMessage = "")
            }
            val streams = runCatching {
                NewPipeEngine.extractStreams(httpClient, initial.url)
            }.getOrDefault(emptyList())
            if (streams.isNotEmpty()) {
                val desiredHeight = initial.qualityLabel.removeSuffix("p").toIntOrNull() ?: 720
                val chosen = if (isAudio) {
                    streams.firstOrNull { it.isAudio } ?: streams.first()
                } else {
                    val videos = streams.filterNot { it.isAudio }
                    videos.filter { it.heightPx in 1..desiredHeight }.maxByOrNull { it.heightPx }
                        ?: videos.minByOrNull { kotlin.math.abs(it.heightPx - desiredHeight) }
                        ?: streams.first()
                }
                val resolvedItem = initial.copy(
                    url = chosen.url,
                    pageUrl = initial.url,
                    audioTrackUrl = chosen.audioTrackUrl,
                    totalBytes = if (chosen.sizeBytes > 0L) chosen.sizeBytes else initial.totalBytes,
                    mimeType = chosen.mimeType.ifBlank { initial.mimeType },
                    referer = chosen.referer.ifBlank { "https://www.youtube.com/" },
                    userAgent = NewPipeEngine.USER_AGENT,
                    type = if (chosen.audioTrackUrl.isNotBlank()) DownloadType.MUXED else DownloadType.HTTP
                )
                updateItem(initial.id) {
                    it.copy(
                        pageUrl = initial.url,
                        totalBytes = resolvedItem.totalBytes,
                        mimeType = resolvedItem.mimeType,
                        audioTrackUrl = resolvedItem.audioTrackUrl
                    )
                }
                val newPipeOk = runCatching {
                    if (resolvedItem.type == DownloadType.MUXED) {
                        runMuxedDownload(resolvedItem)
                    } else {
                        runHttpDownload(resolvedItem)
                    }
                }.onFailure { e ->
                    if (e is CancellationException) throw e
                    android.util.Log.w("WolfyDownload", "NewPipe path failed (${e.message}), falling back to yt-dlp")
                    // If NewPipe still failed (e.g., HTTP 403 or throttled stall), clean partial chunks and fall through to yt-dlp
                    deleteTempFor(initial.id)
                    updateItem(initial.id) { it.copy(downloadedBytes = 0L, speedBytesPerSec = 0L) }
                }.isSuccess
                if (newPipeOk) return@withContext
            }
        }

        // Fallback: yt-dlp (for non-YouTube sites or if NewPipe fails)
        val dirTmp = File(tempRoot(), initial.id).apply { mkdirs() }
        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.DOWNLOADING,
                errorMessage = "Preparing yt-dlp…"
            )
        }
        persistDownloads(force = true)

        val result = YtDlpEngine.download(
            context = context,
            processId = initial.id,
            url = initial.url,
            formatId = initial.ytDlpFormatId,
            outputDir = dirTmp,
            desiredFileName = initial.fileName,
            isAudio = isAudio
        ) { percent, _, line ->
            val total = initial.totalBytes
            val estDownloaded = if (total > 0L) ((percent / 100f) * total).toLong() else 0L
            updateItem(initial.id) { cur ->
                cur.copy(
                    status = DownloadStatus.DOWNLOADING,
                    downloadedBytes = estDownloaded.coerceAtLeast(cur.downloadedBytes),
                    errorMessage = if (line.contains("Merging", true)) "Merging video & audio…" else "",
                    updatedAt = System.currentTimeMillis()
                )
            }
            persistDownloads(force = false)
        }

        val produced = result.getOrThrow()
        val finalMime = FormatUtils.guessMimeType(produced.name)
        val (publishedPath, publishedSize) = publishToPublicDownloads(
            stagedFile = produced,
            fileName = produced.name,
            subfolder = initial.subfolder,
            mimeType = finalMime,
            customSubdir = initial.customSubdir
        )
        deleteTempFor(initial.id)
        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.COMPLETED,
                fileName = produced.name,
                mimeType = finalMime,
                savedPath = publishedPath,
                downloadedBytes = publishedSize,
                totalBytes = publishedSize,
                speedBytesPerSec = 0L,
                errorMessage = "",
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        DownloadService.notifyCompleted(context, produced.name, publishedSize, initial.id)
    }

    private suspend fun runTorrentDownload(initial: DownloadItem) = withContext(Dispatchers.IO) {
        val magnet = initial.torrentMetadata?.magnetUri?.takeIf { it.isNotBlank() }
            ?: initial.url.takeIf { it.startsWith("magnet:", true) }
            ?: throw UnsupportedStreamException("Missing magnet URI for torrent download")
        val infoHash = initial.torrentMetadata?.infoHash.orEmpty()
        val targetDir = subfolderDir(initial.subfolder, initial.customSubdir)
        targetDir.mkdirs()

        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.PROBING,
                errorMessage = "Connecting to DHT/peers…"
            )
        }
        persistDownloads(force = true)

        val result = LibTorrentEngine.download(
            itemId = initial.id,
            magnetUri = magnet,
            expectedHashHex = infoHash,
            saveDir = targetDir
        ) { snap ->
            updateItem(initial.id) { cur ->
                val resolvedName = if (snap.name.isNotBlank()) snap.name else cur.fileName
                cur.copy(
                    status = if (snap.hasMetadata) DownloadStatus.DOWNLOADING else DownloadStatus.PROBING,
                    fileName = resolvedName,
                    downloadedBytes = snap.downloadedBytes,
                    totalBytes = if (snap.totalBytes > 0L) snap.totalBytes else cur.totalBytes,
                    speedBytesPerSec = snap.downloadRateBytesPerSec,
                    errorMessage = if (!snap.hasMetadata) "Finding metadata (${snap.numPeers} peers)…" else "",
                    updatedAt = System.currentTimeMillis()
                )
            }
            persistDownloads(force = false)
        }

        val savedFile = result.getOrThrow()
        val finalSize = if (savedFile.isFile) savedFile.length() else initial.totalBytes
        if (savedFile.isFile) indexMediaFile(savedFile)
        updateItem(initial.id) {
            it.copy(
                status = DownloadStatus.COMPLETED,
                savedPath = savedFile.absolutePath,
                downloadedBytes = finalSize,
                totalBytes = finalSize,
                speedBytesPerSec = 0L,
                errorMessage = "",
                updatedAt = System.currentTimeMillis()
            )
        }
        persistDownloads(force = true)
        DownloadService.notifyCompleted(context, initial.fileName, finalSize, initial.id)
    }

    private fun ensureTsOrMp4(name: String): String {
        val base = name.substringBeforeLast('.', name)
        return if (name.endsWith(".ts", true) || name.endsWith(".mp4", true)) name else "$base.ts"
    }

    private suspend fun applySpeedLimit(bytesRead: Int, activeThreads: Int) {
        val limitKbps = _settings.value.speedLimitKbps
        if (limitKbps <= 0 || bytesRead <= 0) return
        val bytesPerSecPerThread = (limitKbps * 1024L / activeThreads.coerceAtLeast(1)).coerceAtLeast(1024L)
        val sleepMs = (bytesRead * 1000L) / bytesPerSecPerThread
        if (sleepMs in 1L..500L) delay(sleepMs)
    }

    private fun maybeReportProgress(
        id: String,
        downloadedBytes: Long,
        totalBytes: Long,
        lastSampleTime: AtomicLong,
        lastSampleBytes: AtomicLong,
        completedSegments: Int? = null,
        segmentCount: Int? = null
    ) {
        val now = System.currentTimeMillis()
        val prevTime = lastSampleTime.get()
        val elapsed = now - prevTime
        if (elapsed >= 450L) {
            val prevBytes = lastSampleBytes.getAndSet(downloadedBytes)
            lastSampleTime.set(now)
            val delta = (downloadedBytes - prevBytes).coerceAtLeast(0L)
            val speed = (delta * 1000L) / elapsed.coerceAtLeast(1L)
            updateItem(id) { item ->
                val monotonicDownloaded = maxOf(item.downloadedBytes, downloadedBytes)
                item.copy(
                    status = DownloadStatus.DOWNLOADING,
                    downloadedBytes = monotonicDownloaded,
                    totalBytes = if (totalBytes > 0L) totalBytes else item.totalBytes,
                    speedBytesPerSec = speed,
                    completedSegments = completedSegments ?: item.completedSegments,
                    segmentCount = segmentCount ?: item.segmentCount,
                    updatedAt = now
                )
            }
            persistDownloads(force = false)
        }
    }

    private fun uniqueDestinationFile(subfolder: DownloadSubfolder, fileName: String): File {
        val dir = subfolderDir(subfolder)
        val safe = FormatUtils.sanitizeFileName(fileName, "")
        var candidate = File(dir, safe)
        if (!candidate.exists()) return candidate
        val base = safe.substringBeforeLast('.', safe)
        val ext = safe.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotBlank()) "$base ($idx).$ext" else "$base ($idx)"
            candidate = File(dir, nextName)
            idx++
        }
        return candidate
    }

    private fun deleteTempFor(id: String) {
        runCatching { File(tempRoot(), id).deleteRecursively() }
    }

    /**
     * Reclaims leftover temp files from interrupted or deleted downloads without touching completed files.
     */
    suspend fun cleanupOrphanTempFiles(): CleanupResult = withContext(Dispatchers.IO) {
        val root = tempRoot()
        if (!root.exists()) return@withContext CleanupResult(0, 0L)
        val validIds = _downloads.value
            .filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.MERGING || it.status == DownloadStatus.PROBING }
            .map { it.id }
            .toSet()

        var removedCount = 0
        var reclaimedBytes = 0L
        root.listFiles()?.forEach { child ->
            if (child.name !in validIds) {
                val size = folderSize(child)
                if (child.deleteRecursively()) {
                    removedCount++
                    reclaimedBytes += size
                }
            }
        }
        CleanupResult(removedCount, reclaimedBytes)
    }

    private fun folderSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }

    private fun indexMediaFile(file: File) {
        // Trigger MediaScannerConnection so videos/audio appear in Gallery on Android < Q (and safe on newer too)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || file.exists()) {
            runCatching {
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    arrayOf(FormatUtils.guessMimeType(file.name)),
                    null
                )
            }
        }
    }

    private fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun updateItem(id: String, transform: (DownloadItem) -> DownloadItem) {
        _downloads.update { list ->
            list.map { if (it.id == id) transform(it) else it }
        }
    }

    private fun persistDownloads(force: Boolean) {
        val now = System.currentTimeMillis()
        if (force || now - lastPersistMs.get() > 1500L) {
            lastPersistMs.set(now)
            browserStore.saveDownloads(_downloads.value)
        }
    }

    fun activeDownloadCount(): Int = _downloads.value.count { it.isActive }
}
