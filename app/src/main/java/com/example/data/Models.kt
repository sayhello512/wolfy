package com.example.data

import android.net.Uri
import android.webkit.MimeTypeMap
import java.net.URI
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToLong

enum class MainTab { HOME, BROWSER, DOWNLOADS, SETTINGS }

enum class DownloadStatus(val label: String) {
    QUEUED("Queued"),
    PROBING("Probing"),
    DOWNLOADING("Downloading"),
    MERGING("Merging"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    TORRENT_READY("Metadata Ready")
}

enum class DownloadType(val label: String) {
    HTTP("HTTP"),
    HLS("HLS"),
    DASH("DASH"),
    TORRENT("Torrent"),
    MUXED("Video+Audio"),
    YTDLP("yt-dlp")
}

enum class DownloadFailureReason(val label: String) {
    NONE(""),
    NETWORK_OFFLINE("Waiting for internet"),
    LINK_EXPIRED("Link expired (403) — refresh or update URL"),
    NOT_FOUND("File not found (404)"),
    RATE_LIMITED("Rate limited (429/503)"),
    STORAGE_ERROR("Storage write error"),
    SERVER_ERROR("Server error"),
    UNSUPPORTED_STREAM("Unsupported or encrypted stream"),
    UNKNOWN("Download failed")
}

enum class DownloadSubfolder(val folderName: String, val label: String) {
    WOLFY("Wolfy", "Wolfy"),
    VIDEOS("Videos", "Videos"),
    MUSIC("Music", "Music"),
    DOCS("Docs", "Docs"),
    IMAGES("Images", "Images"),
    ARCHIVES("Archives", "Archives"),
    APKS("APKs", "APKs"),
    OTHERS("Others", "Others")
}

enum class DownloadSortBy(val label: String) {
    DATE("Date"),
    NAME("Name"),
    SIZE("Size")
}

enum class SortDirection(val label: String) {
    DESC("Descending"),
    ASC("Ascending")
}

enum class DownloadStatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed")
}

enum class DownloadTypeFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    DOCS("Docs"),
    APKS("APKs"),
    TORRENTS("Torrents"),
    IMAGES("Images"),
    ARCHIVES("Archives"),
    OTHERS("Others")
}

enum class DownloadFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    DOCS("Docs"),
    APKS("APKs"),
    TORRENTS("Torrents"),
    IMAGES("Images"),
    ARCHIVES("Archives"),
    OTHERS("Others")
}

data class BrowserExtension(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val scriptContent: String,
    val matchPattern: String = "*",
    val enabled: Boolean = true,
    val sourceLabel: String = "Local .js",
    val createdAt: Long = System.currentTimeMillis()
)

data class TorrentFileEntry(
    val path: String,
    val lengthBytes: Long
)

data class TorrentMetadata(
    val infoHash: String,
    val name: String,
    val totalBytes: Long,
    val pieceLength: Long = 0L,
    val comment: String = "",
    val createdBy: String = "",
    val trackers: List<String> = emptyList(),
    val files: List<TorrentFileEntry> = emptyList(),
    val magnetUri: String = ""
)

data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val fileName: String,
    val subfolder: DownloadSubfolder = DownloadSubfolder.WOLFY,
    val savedPath: String = "",
    val type: DownloadType = DownloadType.HTTP,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val threads: Int = 4,
    val mimeType: String = "application/octet-stream",
    val qualityLabel: String = "",
    val pageUrl: String = "",
    val referer: String = "",
    val cookies: String = "",
    val userAgent: String = "",
    val errorMessage: String = "",
    val failureReason: DownloadFailureReason = DownloadFailureReason.NONE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val supportsRanges: Boolean = false,
    val usedSingleStreamFallback: Boolean = false,
    val pausedByNetwork: Boolean = false,
    val segmentCount: Int = 0,
    val completedSegments: Int = 0,
    val audioTrackUrl: String = "",
    val subtitleUrl: String = "",
    val subtitleLang: String = "",
    val subtitleName: String = "",
    val ytDlpFormatId: String = "",
    val customSubdir: String = "",
    val torrentMetadata: TorrentMetadata? = null
) {
    val progress: Float
        get() = when {
            status == DownloadStatus.COMPLETED -> 1f
            type == DownloadType.HLS -> {
                val segProgress = if (segmentCount > 0) (completedSegments.toFloat() / segmentCount.toFloat()) else 0f
                val byteProgress = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()) else 0f
                maxOf(segProgress, byteProgress).coerceIn(0f, 1f)
            }
            totalBytes > 0L ->
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val isActive: Boolean
        get() = status == DownloadStatus.DOWNLOADING ||
            status == DownloadStatus.PROBING ||
            status == DownloadStatus.MERGING ||
            status == DownloadStatus.QUEUED

    val etaSeconds: Long
        get() {
            if (speedBytesPerSec <= 0L || totalBytes <= 0L) return -1L
            val remaining = (totalBytes - downloadedBytes).coerceAtLeast(0L)
            return remaining / speedBytesPerSec
        }
}

data class SubtitleTrack(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val name: String,
    val language: String = "",
    val mimeType: String = "text/vtt",
    val isHls: Boolean = false,
    val sizeBytes: Long = -1L,
    val segmentCount: Int = 0,
    val durationSec: Double = 0.0
)

data class HlsVariant(
    val url: String,
    val resolution: String = "",
    val heightPx: Int = 0,
    val bandwidthBps: Long = 0L,
    val estimatedSizeBytes: Long = -1L,
    val codecs: String = "",
    val segmentCount: Int = 0,
    val totalDurationSec: Double = 0.0
)

data class CapturedStream(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String,
    val pageUrl: String,
    val mimeType: String = "",
    val formatLabel: String = "MP4",
    val qualityLabel: String = "",
    val resolution: String = "",
    val heightPx: Int = 0,
    val sizeBytes: Long = -1L,
    val isEstimatedSize: Boolean = false,
    val isHls: Boolean = false,
    val isHlsMaster: Boolean = false,
    val isDash: Boolean = false,
    val isSubtitle: Boolean = false,
    val isAudio: Boolean = false,
    val isFiltered: Boolean = false,
    val language: String = "",
    val languageName: String = "",
    val referer: String = "",
    val cookies: String = "",
    val userAgent: String = "",
    val isProbing: Boolean = true,
    val durationSec: Double = 0.0,
    val segmentCount: Int = 0,
    val isYtDlp: Boolean = false,
    val ytDlpFormatId: String = "",
    val audioTrackUrl: String = "",
    val availableSubtitles: List<SubtitleTrack> = emptyList(),
    val detectedAt: Long = System.currentTimeMillis()
)

enum class GrabbedCategory(val label: String) {
    ALL("All"),
    MEDIA("Media"),
    DOCS("Docs"),
    ARCHIVES("Files"),
    IMAGES("Images")
}

data class GrabbedLinkItem(
    val url: String,
    val label: String,
    val formatLabel: String,
    val category: GrabbedCategory,
    val mimeType: String = "",
    val sizeBytes: Long = -1L,
    val selected: Boolean = false
)

data class BrowserBookmark(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class BrowserHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

data class BrowserTabState(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Speed Dial",
    val url: String = "",
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isLoading: Boolean = false,
    val loadProgress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val blockedOnPage: Int = 0,
    val popupsBlockedOnPage: Int = 0,
    val lastBlockedPopupUrl: String = "",
    val blockedPopupBannerVisible: Boolean = false,
    val parentTabId: String? = null,
    val capturedStreams: List<CapturedStream> = emptyList()
)

data class SpeedDialShortcut(
    val title: String,
    val url: String,
    val shortCode: String,
    val colorHex: Long
)

data class PendingDownloadRequest(
    val url: String,
    val suggestedFileName: String,
    val suggestedSubfolder: DownloadSubfolder,
    val type: DownloadType,
    val mimeType: String = "",
    val qualityLabel: String = "",
    val sizeBytes: Long = -1L,
    val isEstimatedSize: Boolean = false,
    val pageUrl: String = "",
    val referer: String = "",
    val cookies: String = "",
    val userAgent: String = "",
    val audioTrackUrl: String = "",
    val segmentCount: Int = 0,
    val supportsRanges: Boolean = false,
    val torrentMetadata: TorrentMetadata? = null,
    val availableSubtitles: List<SubtitleTrack> = emptyList(),
    val selectedSubtitle: SubtitleTrack? = null,
    val isProbing: Boolean = false
)

enum class SearchEngine(
    val displayName: String,
    val shortName: String,
    val searchUrlPrefix: String,
    val homeUrl: String,
    val accentHex: Long
) {
    BRAVE("Brave Search", "Brave", "https://search.brave.com/search?q=", "https://search.brave.com", 0xFFFB542B),
    GOOGLE("Google", "Google", "https://www.google.com/search?q=", "https://www.google.com", 0xFF4285F4),
    DUCKDUCKGO("DuckDuckGo", "DDG", "https://duckduckgo.com/?q=", "https://duckduckgo.com", 0xFFDE5833),
    BING("Bing", "Bing", "https://www.bing.com/search?q=", "https://www.bing.com", 0xFF00A4EF),
    STARTPAGE("Startpage", "Startpage", "https://www.startpage.com/do/search?q=", "https://www.startpage.com", 0xFF6573FF),
    ECOSIA("Ecosia", "Ecosia", "https://www.ecosia.org/search?q=", "https://www.ecosia.org", 0xFF36A954),
    YAHOO("Yahoo", "Yahoo", "https://search.yahoo.com/search?p=", "https://search.yahoo.com", 0xFF7B0099)
}

enum class AppTheme(
    val displayName: String,
    val subtitle: String,
    val isLight: Boolean
) {
    EMERALD_OLED("Wolfy Emerald", "OLED • Emerald", false),
    MIDNIGHT_BLUE("Oceanic Blue", "Midnight • Sky", false),
    AMETHYST_DARK("Cyber Amethyst", "Obsidian • Violet", false),
    SUNSET_AMBER("Ember Noir", "Warm • Orange", false),
    ROSE_QUARTZ("Sakura Night", "Plum • Rose", false),
    CRIMSON_OLED("Crimson Red", "OLED • Ruby", false),
    CYBER_LIME("Cyber Matrix", "Black • Lime", false),
    ROYAL_GOLD("Royal Gold", "Obsidian • Gold", false),
    ARCTIC_SLATE("Arctic Slate", "Cool • Cyan", false),
    DAYLIGHT("Nordic Light", "Light • Teal", true),
    CLOUD_BLUE("Cloud Blue", "Light • Sky", true),
    PEACH_CREAM("Peach Cream", "Light • Coral", true),
    LAVENDER_MIST("Lavender Mist", "Light • Violet", true),
    ROSE_BLOSSOM("Rose Blossom", "Light • Rose", true)
}

data class AppSettings(
    val defaultThreads: Int = 8,
    val defaultSubfolder: DownloadSubfolder = DownloadSubfolder.WOLFY,
    val adBlockEnabled: Boolean = true,
    val blockPopups: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val httpsUpgrade: Boolean = false,
    val searchEngine: SearchEngine = SearchEngine.BRAVE,
    val appTheme: AppTheme = AppTheme.EMERALD_OLED,
    val showDownloadPopups: Boolean = true,
    val wifiOnly: Boolean = false,
    val maxConcurrentDownloads: Int = 3,
    val speedLimitKbps: Int = 0, // 0 = unlimited
    val maxRetries: Int = 4,
    val retryDelaySec: Int = 2,
    val domainPartLimits: Map<String, Int> = emptyMap()
)

object FormatUtils {
    val DEFAULT_SPEED_DIALS = listOf(
        SpeedDialShortcut("DuckDuckGo", "https://duckduckgo.com", "DD", 0xFFDE5833),
        SpeedDialShortcut("Archive.org", "https://archive.org/details/movies", "IA", 0xFF10B981),
        SpeedDialShortcut("Wikimedia", "https://commons.wikimedia.org/wiki/Category:Featured_videos", "WM", 0xFF38BDF8),
        SpeedDialShortcut("Pexels", "https://www.pexels.com/videos/", "PX", 0xFF05A081),
        SpeedDialShortcut("Blender", "https://studio.blender.org/films/", "BL", 0xFFF59E0B),
        SpeedDialShortcut("GitHub", "https://github.com", "GH", 0xFF64748B),
        SpeedDialShortcut("Wikipedia", "https://en.m.wikipedia.org", "WK", 0xFF94A3B8),
        SpeedDialShortcut("Sample Test", "https://samplelib.com/sample-mp4.html", "MP4", 0xFFA78BFA)
    )

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown size"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 B/s"
        return "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(seconds: Long): String {
        if (seconds < 0L) return "—"
        if (seconds < 60L) return "${seconds}s"
        val mins = seconds / 60L
        val remSecs = seconds % 60L
        if (mins < 60L) return "${mins}m ${remSecs}s"
        val hrs = mins / 60L
        val remMins = mins % 60L
        return "${hrs}h ${remMins}m"
    }

    fun formatDuration(seconds: Double): String {
        if (seconds <= 0.0) return ""
        val total = seconds.roundToLong()
        val mins = total / 60L
        val secs = total % 60L
        return if (mins >= 60L) {
            val hrs = mins / 60L
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins % 60L, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun formatDurationCompact(seconds: Double): String {
        if (seconds <= 0.0) return ""
        val total = seconds.roundToLong()
        val hrs = total / 3600L
        val mins = (total % 3600L) / 60L
        val secs = total % 60L
        return when {
            hrs > 0L -> String.format(Locale.US, "%dh%02dm%02ds", hrs, mins, secs)
            mins > 0L -> String.format(Locale.US, "%dm%02ds", mins, secs)
            else -> "${secs}s"
        }
    }

    private val KNOWN_REAL_EXTENSIONS = setOf(
        "mp4", "m4v", "webm", "mkv", "mov", "avi", "flv", "3gp", "ts", "m3u8", "mpd",
        "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav",
        "vtt", "srt", "ass", "ssa",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "epub", "rtf",
        "zip", "rar", "7z", "tar", "gz", "apk", "iso", "dmg", "exe", "bin",
        "jpg", "jpeg", "png", "webp", "gif", "bmp", "json", "torrent"
    )

    fun extractHost(url: String): String {
        return try {
            val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
            URI(normalized).host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
        } catch (_: Exception) {
            try {
                Uri.parse(url).host?.lowercase(Locale.US)?.removePrefix("www.") ?: ""
            } catch (_: Exception) {
                ""
            }
        }
    }

    fun sanitizeFileName(raw: String, fallbackExt: String = "bin"): String {
        var cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]+"), "_")
            .trim()
            .trim('.')
        // Close dangling opening parenthesis if a social title was truncated
        if (cleaned.count { it == '(' } > cleaned.count { it == ')' }) {
            cleaned = "$cleaned)"
        }
        val nonEmpty = if (cleaned.isBlank()) "wolfy_download_${System.currentTimeMillis()}" else cleaned
        val existingExt = nonEmpty.substringAfterLast('.', "").lowercase(Locale.US)
        val hasKnownExt = nonEmpty.contains('.') && existingExt in KNOWN_REAL_EXTENSIONS
        val limited = if (nonEmpty.length > 140) {
            if (hasKnownExt && existingExt.length <= 6) {
                val dot = nonEmpty.lastIndexOf('.')
                nonEmpty.substring(0, 128).trimEnd(' ', '.', '_') + nonEmpty.substring(dot)
            } else {
                nonEmpty.substring(0, 134).trimEnd(' ', '.', '_')
            }
        } else nonEmpty
        val finalExt = limited.substringAfterLast('.', "").lowercase(Locale.US)
        val finalHasKnownExt = limited.contains('.') && finalExt in KNOWN_REAL_EXTENSIONS
        return if (finalHasKnownExt || fallbackExt.isBlank()) limited else "$limited.${fallbackExt.trimStart('.')}"
    }

    fun ensureExtension(raw: String, requiredExt: String): String {
        val ext = requiredExt.trimStart('.').lowercase(Locale.US)
        if (ext.isBlank()) return sanitizeFileName(raw, "")
        return sanitizeFileName(raw, ext)
    }

    fun deriveFileName(url: String, contentDisposition: String? = null, mimeType: String? = null): String {
        if (!contentDisposition.isNullOrBlank()) {
            val utf8Match = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE).find(contentDisposition)
            if (utf8Match != null) {
                val decoded = Uri.decode(utf8Match.groupValues[1].trim('"', ' '))
                if (decoded.isNotBlank()) return sanitizeFileName(decoded, "")
            }
            val plainMatch = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(contentDisposition)
            if (plainMatch != null) {
                val candidate = plainMatch.groupValues[1].trim('"', ' ')
                if (candidate.isNotBlank()) return sanitizeFileName(candidate, "")
            }
        }

        val lastSegment = try {
            val path = Uri.parse(url).lastPathSegment.orEmpty()
            Uri.decode(path).substringAfterLast('/')
        } catch (_: Exception) {
            url.substringBefore('?').substringBefore('#').substringAfterLast('/')
        }

        val extFromMime = mimeType
            ?.substringBefore(';')
            ?.trim()
            ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
            .orEmpty()

        val lower = url.lowercase(Locale.US)
        val fallbackExt = when {
            lower.contains(".m3u8") -> "mp4"
            extFromMime.isNotBlank() -> extFromMime
            lower.contains(".mp4") -> "mp4"
            lower.contains(".webm") -> "webm"
            lower.contains(".mkv") -> "mkv"
            lower.contains(".mp3") -> "mp3"
            lower.contains(".m4a") -> "m4a"
            lower.contains(".pdf") -> "pdf"
            lower.contains(".zip") -> "zip"
            lower.contains(".apk") -> "apk"
            else -> "bin"
        }

        if (lastSegment.isNotBlank() && lastSegment != "/") {
            val fixed = if (lastSegment.endsWith(".m3u8", ignoreCase = true)) {
                lastSegment.substringBeforeLast('.') + ".mp4"
            } else {
                lastSegment
            }
            return sanitizeFileName(fixed, fallbackExt)
        }
        return sanitizeFileName("wolfy_${System.currentTimeMillis() / 1000}", fallbackExt)
    }

    fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "ts" -> "video/mp2t"
            "m3u8" -> "application/vnd.apple.mpegurl"
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "txt" -> "text/plain"
            "json" -> "application/json"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "apk" -> "application/vnd.android.package-archive"
            "torrent" -> "application/x-bittorrent"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        }
    }

    fun guessSubfolder(fileName: String, mimeType: String = "", defaultSubfolder: DownloadSubfolder = DownloadSubfolder.WOLFY): DownloadSubfolder {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = mimeType.lowercase(Locale.US)
        return when {
            mime.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "mov", "avi", "flv", "ts", "m3u8") ->
                DownloadSubfolder.VIDEOS
            mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav") ->
                DownloadSubfolder.MUSIC
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic") ->
                DownloadSubfolder.IMAGES
            mime.contains("android.package-archive") || ext in setOf("apk", "xapk", "apks") ->
                DownloadSubfolder.APKS
            mime.contains("zip") || mime.contains("compressed") || ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2") ->
                DownloadSubfolder.ARCHIVES
            mime.startsWith("application/pdf") || ext in setOf("pdf", "doc", "docx", "txt", "epub", "csv", "xls", "xlsx", "ppt", "pptx") ->
                DownloadSubfolder.DOCS
            else -> defaultSubfolder
        }
    }

    fun isValidDownloadOrWebUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return false
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("magnet:?", ignoreCase = true)
    }

    private val TWO_PART_TLDS = setOf(
        "co.uk", "org.uk", "gov.uk", "ac.uk", "net.uk",
        "com.au", "net.au", "org.au", "co.nz", "co.jp",
        "ne.jp", "or.jp", "com.br", "com.mx", "co.in",
        "net.in", "org.in", "co.za", "com.sg", "com.hk",
        "com.tr", "com.ar", "co.kr", "com.tw", "com.bd"
    )

    fun extractBaseDomain(urlOrHost: String): String {
        val host = if (urlOrHost.contains("://")) extractHost(urlOrHost) else urlOrHost.lowercase(Locale.US).removePrefix("www.")
        if (host.isBlank() || host.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$"))) return host
        val parts = host.split('.').filter { it.isNotBlank() }
        if (parts.size <= 2) return host
        val lastTwo = "${parts[parts.size - 2]}.${parts.last()}"
        return if (lastTwo in TWO_PART_TLDS && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    fun isSameSite(urlA: String, urlB: String): Boolean {
        val a = extractBaseDomain(urlA)
        val b = extractBaseDomain(urlB)
        return a.isNotBlank() && b.isNotBlank() && a == b
    }

    fun isIpOrLocalhost(host: String): Boolean {
        val h = host.lowercase(Locale.US)
        return h == "localhost" || h.endsWith(".local") ||
            h.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$")) ||
            h.startsWith("[")
    }

    fun normalizeBrowserInput(raw: String, searchEngine: SearchEngine = SearchEngine.BRAVE): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("http://", true) ||
            trimmed.startsWith("https://", true) ||
            trimmed.startsWith("about:", true)
        ) return trimmed
        val looksLikeDomain = !trimmed.contains(' ') &&
            trimmed.contains('.') &&
            Regex("^[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(/.*)?$").matches(trimmed)
        return if (looksLikeDomain) {
            "https://$trimmed"
        } else {
            "${searchEngine.searchUrlPrefix}${Uri.encode(trimmed)}"
        }
    }
}
