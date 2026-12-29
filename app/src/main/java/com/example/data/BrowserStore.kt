package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class BrowserStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "wolfy_browser_store_v1"
        private const val KEY_BOOKMARKS = "bookmarks"
        private const val KEY_HISTORY = "history"
        private const val KEY_WHITELIST = "adblock_whitelist"
        private const val KEY_BLOCKED_COUNT = "adblock_total_blocked"
        private const val KEY_DOWNLOADS = "downloads"
        private const val KEY_SETTINGS = "settings"
        private const val KEY_EXTENSIONS = "browser_extensions"
        private const val KEY_TABS = "open_browser_tabs"
        private const val KEY_ACTIVE_TAB_ID = "active_browser_tab_id"
        private const val MAX_HISTORY = 100
    }

    // --- Bookmarks ---
    fun loadBookmarks(): List<BrowserBookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return defaultBookmarks()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        BrowserBookmark(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            url = obj.optString("url"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrElse { defaultBookmarks() }
    }

    fun saveBookmarks(items: List<BrowserBookmark>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("url", it.url)
                    .put("createdAt", it.createdAt)
            )
        }
        prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
    }

    private fun defaultBookmarks(): List<BrowserBookmark> = listOf(
        BrowserBookmark(title = "Internet Archive Videos", url = "https://archive.org/details/movies"),
        BrowserBookmark(title = "Wikimedia Featured Videos", url = "https://commons.wikimedia.org/wiki/Category:Featured_videos"),
        BrowserBookmark(title = "Sample MP4 Library", url = "https://samplelib.com/sample-mp4.html")
    )

    // --- History (capped at 100) ---
    fun loadHistory(): List<BrowserHistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        BrowserHistoryEntry(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            url = obj.optString("url"),
                            visitedAt = obj.optLong("visitedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addHistory(title: String, url: String): List<BrowserHistoryEntry> {
        if (url.isBlank() || url.startsWith("about:")) return loadHistory()
        val current = loadHistory().toMutableList()
        current.removeAll { it.url.equals(url, ignoreCase = true) }
        current.add(
            0,
            BrowserHistoryEntry(
                title = title.ifBlank { FormatUtils.extractHost(url).ifBlank { url } },
                url = url,
                visitedAt = System.currentTimeMillis()
            )
        )
        val capped = current.take(MAX_HISTORY)
        saveHistory(capped)
        return capped
    }

    fun saveHistory(items: List<BrowserHistoryEntry>) {
        val arr = JSONArray()
        items.take(MAX_HISTORY).forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("title", it.title)
                    .put("url", it.url)
                    .put("visitedAt", it.visitedAt)
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    // --- Ad-block per-domain whitelist ---
    fun loadWhitelist(): Set<String> {
        return prefs.getStringSet(KEY_WHITELIST, emptySet())
            ?.map { it.lowercase(Locale.US) }
            ?.toSet()
            ?: emptySet()
    }

    fun saveWhitelist(domains: Set<String>) {
        prefs.edit().putStringSet(KEY_WHITELIST, domains.map { it.lowercase(Locale.US) }.toSet()).apply()
    }

    fun isWhitelisted(urlOrDomain: String): Boolean {
        val host = if (urlOrDomain.contains("://")) FormatUtils.extractHost(urlOrDomain) else urlOrDomain.lowercase(Locale.US)
        if (host.isBlank()) return false
        val set = loadWhitelist()
        return set.any { host == it || host.endsWith(".$it") }
    }

    fun loadTotalBlocked(): Long = prefs.getLong(KEY_BLOCKED_COUNT, 0L)

    fun saveTotalBlocked(count: Long) {
        prefs.edit().putLong(KEY_BLOCKED_COUNT, count).apply()
    }

    // --- App Settings ---
    fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching {
            val obj = JSONObject(raw)
            val limitsObj = obj.optJSONObject("domainPartLimits")
            val limits = buildMap<String, Int> {
                if (limitsObj != null) {
                    val keys = limitsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = limitsObj.optInt(k, 4).coerceIn(1, 16)
                        if (k.isNotBlank()) put(k.lowercase(Locale.US), v)
                    }
                }
            }
            AppSettings(
                defaultThreads = obj.optInt("defaultThreads", 8).coerceIn(1, 16),
                defaultSubfolder = runCatching {
                    DownloadSubfolder.valueOf(obj.optString("defaultSubfolder", "WOLFY"))
                }.getOrDefault(DownloadSubfolder.WOLFY),
                adBlockEnabled = obj.optBoolean("adBlockEnabled", true),
                blockPopups = obj.optBoolean("blockPopups", true),
                blockThirdPartyCookies = obj.optBoolean("blockThirdPartyCookies", true),
                httpsUpgrade = obj.optBoolean("httpsUpgrade", false),
                searchEngine = runCatching {
                    SearchEngine.valueOf(obj.optString("searchEngine", SearchEngine.BRAVE.name))
                }.getOrDefault(SearchEngine.BRAVE),
                appTheme = runCatching {
                    AppTheme.valueOf(obj.optString("appTheme", AppTheme.EMERALD_OLED.name))
                }.getOrDefault(AppTheme.EMERALD_OLED),
                showDownloadPopups = obj.optBoolean("showDownloadPopups", true),
                wifiOnly = obj.optBoolean("wifiOnly", false),
                maxConcurrentDownloads = obj.optInt("maxConcurrentDownloads", 3).coerceIn(1, 5),
                speedLimitKbps = obj.optInt("speedLimitKbps", 0).coerceAtLeast(0),
                maxRetries = obj.optInt("maxRetries", 4).coerceIn(1, 10),
                retryDelaySec = obj.optInt("retryDelaySec", 2).coerceIn(1, 30),
                domainPartLimits = limits
            )
        }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        val limitsObj = JSONObject()
        settings.domainPartLimits.forEach { (domain, count) ->
            if (domain.isNotBlank()) {
                limitsObj.put(domain.lowercase(Locale.US), count.coerceIn(1, 16))
            }
        }
        val obj = JSONObject()
            .put("defaultThreads", settings.defaultThreads)
            .put("defaultSubfolder", settings.defaultSubfolder.name)
            .put("adBlockEnabled", settings.adBlockEnabled)
            .put("blockPopups", settings.blockPopups)
            .put("blockThirdPartyCookies", settings.blockThirdPartyCookies)
            .put("httpsUpgrade", settings.httpsUpgrade)
            .put("searchEngine", settings.searchEngine.name)
            .put("appTheme", settings.appTheme.name)
            .put("showDownloadPopups", settings.showDownloadPopups)
            .put("wifiOnly", settings.wifiOnly)
            .put("maxConcurrentDownloads", settings.maxConcurrentDownloads)
            .put("speedLimitKbps", settings.speedLimitKbps)
            .put("maxRetries", settings.maxRetries.coerceIn(1, 10))
            .put("retryDelaySec", settings.retryDelaySec.coerceIn(1, 30))
            .put("domainPartLimits", limitsObj)
        prefs.edit().putString(KEY_SETTINGS, obj.toString()).apply()
    }

    // --- Persisted Downloads ---
    fun loadDownloads(): List<DownloadItem> {
        val raw = prefs.getString(KEY_DOWNLOADS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val rawStatus = runCatching {
                        DownloadStatus.valueOf(obj.optString("status", "PAUSED"))
                    }.getOrDefault(DownloadStatus.PAUSED)
                    // Resume interrupted active downloads in PAUSED state so user can explicitly continue
                    val safeStatus = when (rawStatus) {
                        DownloadStatus.DOWNLOADING, DownloadStatus.PROBING, DownloadStatus.MERGING, DownloadStatus.QUEUED ->
                            DownloadStatus.PAUSED
                        else -> rawStatus
                    }
                    val torrentObj = obj.optJSONObject("torrentMetadata")
                    val torrentMeta = torrentObj?.let { t ->
                        val trackersArr = t.optJSONArray("trackers")
                        val trackers = buildList {
                            if (trackersArr != null) {
                                for (k in 0 until trackersArr.length()) add(trackersArr.optString(k))
                            }
                        }
                        val filesArr = t.optJSONArray("files")
                        val files = buildList {
                            if (filesArr != null) {
                                for (k in 0 until filesArr.length()) {
                                    val f = filesArr.getJSONObject(k)
                                    add(TorrentFileEntry(f.optString("path"), f.optLong("lengthBytes", 0L)))
                                }
                            }
                        }
                        TorrentMetadata(
                            infoHash = t.optString("infoHash"),
                            name = t.optString("name"),
                            totalBytes = t.optLong("totalBytes", 0L),
                            pieceLength = t.optLong("pieceLength", 0L),
                            comment = t.optString("comment"),
                            createdBy = t.optString("createdBy"),
                            trackers = trackers,
                            files = files,
                            magnetUri = t.optString("magnetUri")
                        )
                    }
                    add(
                        DownloadItem(
                            id = obj.optString("id"),
                            url = obj.optString("url"),
                            fileName = obj.optString("fileName"),
                            subfolder = runCatching {
                                DownloadSubfolder.valueOf(obj.optString("subfolder", "WOLFY"))
                            }.getOrDefault(DownloadSubfolder.WOLFY),
                            savedPath = obj.optString("savedPath"),
                            type = runCatching {
                                DownloadType.valueOf(obj.optString("type", "HTTP"))
                            }.getOrDefault(DownloadType.HTTP),
                            status = safeStatus,
                            totalBytes = obj.optLong("totalBytes", -1L),
                            downloadedBytes = obj.optLong("downloadedBytes", 0L),
                            speedBytesPerSec = 0L,
                            threads = obj.optInt("threads", 4),
                            mimeType = obj.optString("mimeType", "application/octet-stream"),
                            qualityLabel = obj.optString("qualityLabel"),
                            pageUrl = obj.optString("pageUrl"),
                            referer = obj.optString("referer"),
                            cookies = obj.optString("cookies"),
                            userAgent = obj.optString("userAgent"),
                            errorMessage = obj.optString("errorMessage"),
                            failureReason = runCatching {
                                DownloadFailureReason.valueOf(obj.optString("failureReason", "NONE"))
                            }.getOrDefault(DownloadFailureReason.NONE),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                            supportsRanges = obj.optBoolean("supportsRanges", false),
                            usedSingleStreamFallback = obj.optBoolean("usedSingleStreamFallback", false),
                            pausedByNetwork = obj.optBoolean("pausedByNetwork", false),
                            segmentCount = obj.optInt("segmentCount", 0),
                            completedSegments = obj.optInt("completedSegments", 0),
                            audioTrackUrl = obj.optString("audioTrackUrl"),
                            subtitleUrl = obj.optString("subtitleUrl"),
                            subtitleLang = obj.optString("subtitleLang"),
                            subtitleName = obj.optString("subtitleName"),
                            ytDlpFormatId = obj.optString("ytDlpFormatId"),
                            customSubdir = obj.optString("customSubdir"),
                            torrentMetadata = torrentMeta
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveDownloads(items: List<DownloadItem>) {
        val arr = JSONArray()
        items.forEach { d ->
            val obj = JSONObject()
                .put("id", d.id)
                .put("url", d.url)
                .put("fileName", d.fileName)
                .put("subfolder", d.subfolder.name)
                .put("savedPath", d.savedPath)
                .put("type", d.type.name)
                .put("status", d.status.name)
                .put("totalBytes", d.totalBytes)
                .put("downloadedBytes", d.downloadedBytes)
                .put("threads", d.threads)
                .put("mimeType", d.mimeType)
                .put("qualityLabel", d.qualityLabel)
                .put("pageUrl", d.pageUrl)
                .put("referer", d.referer)
                .put("cookies", d.cookies)
                .put("userAgent", d.userAgent)
                .put("errorMessage", d.errorMessage)
                .put("failureReason", d.failureReason.name)
                .put("createdAt", d.createdAt)
                .put("updatedAt", d.updatedAt)
                .put("supportsRanges", d.supportsRanges)
                .put("usedSingleStreamFallback", d.usedSingleStreamFallback)
                .put("pausedByNetwork", d.pausedByNetwork)
                .put("segmentCount", d.segmentCount)
                .put("completedSegments", d.completedSegments)
                .put("audioTrackUrl", d.audioTrackUrl)
                .put("subtitleUrl", d.subtitleUrl)
                .put("subtitleLang", d.subtitleLang)
                .put("subtitleName", d.subtitleName)
                .put("ytDlpFormatId", d.ytDlpFormatId)
                .put("customSubdir", d.customSubdir)
            d.torrentMetadata?.let { t ->
                val trackersArr = JSONArray().apply { t.trackers.forEach { put(it) } }
                val filesArr = JSONArray().apply {
                    t.files.forEach { f ->
                        put(JSONObject().put("path", f.path).put("lengthBytes", f.lengthBytes))
                    }
                }
                obj.put(
                    "torrentMetadata",
                    JSONObject()
                        .put("infoHash", t.infoHash)
                        .put("name", t.name)
                        .put("totalBytes", t.totalBytes)
                        .put("pieceLength", t.pieceLength)
                        .put("comment", t.comment)
                        .put("createdBy", t.createdBy)
                        .put("trackers", trackersArr)
                        .put("files", filesArr)
                        .put("magnetUri", t.magnetUri)
                )
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_DOWNLOADS, arr.toString()).apply()
    }

    // --- Browser JS Userscript Extensions ---
    fun loadExtensions(): List<BrowserExtension> {
        val raw = prefs.getString(KEY_EXTENSIONS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        BrowserExtension(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            scriptContent = obj.optString("scriptContent"),
                            matchPattern = obj.optString("matchPattern", "*"),
                            enabled = obj.optBoolean("enabled", true),
                            sourceLabel = obj.optString("sourceLabel", "Local .js"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveExtensions(items: List<BrowserExtension>) {
        val arr = JSONArray()
        items.forEach { ext ->
            arr.put(
                JSONObject()
                    .put("id", ext.id)
                    .put("name", ext.name)
                    .put("scriptContent", ext.scriptContent)
                    .put("matchPattern", ext.matchPattern)
                    .put("enabled", ext.enabled)
                    .put("sourceLabel", ext.sourceLabel)
                    .put("createdAt", ext.createdAt)
            )
        }
        prefs.edit().putString(KEY_EXTENSIONS, arr.toString()).apply()
    }

    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("app", "Wolfy")
        root.put("version", "0.5.0")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("whitelist", JSONArray(loadWhitelist().toList()))
        root.put("bookmarks", JSONArray(prefs.getString(KEY_BOOKMARKS, "[]")))
        root.put("extensions", JSONArray(prefs.getString(KEY_EXTENSIONS, "[]")))
        root.put("settings", JSONObject(prefs.getString(KEY_SETTINGS, "{}")))
        return root.toString(2)
    }

    // --- Open Browser Tabs Persistence ---
    fun saveTabs(tabs: List<BrowserTabState>, activeTabId: String) {
        val arr = JSONArray()
        tabs.filterNot { it.isIncognito }.take(25).forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("url", t.url)
                    put("title", t.title)
                    put("isDesktopMode", t.isDesktopMode)
                }
            )
        }
        prefs.edit()
            .putString(KEY_TABS, arr.toString())
            .putString(KEY_ACTIVE_TAB_ID, activeTabId)
            .apply()
    }

    fun loadTabs(): Pair<List<BrowserTabState>, String?> {
        val raw = prefs.getString(KEY_TABS, null) ?: return emptyList<BrowserTabState>() to null
        val activeId = prefs.getString(KEY_ACTIVE_TAB_ID, null)
        return runCatching {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val url = obj.optString("url")
                    val title = obj.optString("title").ifBlank { "Speed Dial" }
                    add(
                        BrowserTabState(
                            id = id,
                            url = url,
                            title = title,
                            isDesktopMode = obj.optBoolean("isDesktopMode", false),
                            isIncognito = false
                        )
                    )
                }
            }
            list to activeId
        }.getOrDefault(emptyList<BrowserTabState>() to null)
    }
}
