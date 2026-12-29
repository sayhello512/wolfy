package com.example.engine

import com.example.browser.SnifferJs
import com.example.data.CapturedStream
import com.example.data.FormatUtils
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Best-effort pure-Kotlin extractors for public video pages on Dailymotion, Vimeo,
 * Facebook, and TikTok. Uses only public HTTP/JSON endpoints and page metadata with
 * strict timeouts — no dynamic code loading, no DRM/login/captcha bypass.
 */
object PlatformExtractors {

    private const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private fun timedClient(base: OkHttpClient): OkHttpClient =
        base.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build()

    data class GoogleDriveDownload(
        val downloadUrl: String,
        val fileName: String,
        val contentLength: Long = -1L,
        val mimeType: String = "",
        val requiresLogin: Boolean = false
    )

    private val DRIVE_ID_REGEXES = listOf(
        Regex("""/file/d/([a-zA-Z0-9_-]{10,})"""),
        Regex("""[?&]id=([a-zA-Z0-9_-]{10,})""")
    )

    fun isGoogleDriveUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        return lower.contains("drive.google.com/") || lower.contains("drive.usercontent.google.com/")
    }

    fun extractGoogleDriveFileId(url: String): String? {
        for (regex in DRIVE_ID_REGEXES) {
            val match = regex.find(url)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    fun resolveGoogleDriveDownload(baseClient: OkHttpClient, rawUrl: String): GoogleDriveDownload? {
        val fileId = extractGoogleDriveFileId(rawUrl.trim()) ?: return null
        val client = timedClient(baseClient)
        val directUrl = "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=t"

        return runCatching {
            val req = Request.Builder()
                .url(directUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Range", "bytes=0-0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                val mime = resp.header("Content-Type")?.substringBefore(';').orEmpty().trim()
                val disp = resp.header("Content-Disposition").orEmpty()
                val contentRange = resp.header("Content-Range")
                val totalLen = contentRange?.substringAfter('/')?.toLongOrNull()
                    ?: resp.header("Content-Length")?.toLongOrNull() ?: -1L

                if (finalUrl.contains("accounts.google.com", true)) {
                    return@use GoogleDriveDownload(
                        downloadUrl = rawUrl,
                        fileName = "drive_file",
                        requiresLogin = true
                    )
                }

                if (!mime.contains("text/html", true) && (resp.isSuccessful || resp.code == 206)) {
                    val fileName = FormatUtils.deriveFileName(finalUrl, disp.ifBlank { null }, mime)
                        .ifBlank { "GoogleDrive_$fileId" }
                    return@use GoogleDriveDownload(
                        downloadUrl = directUrl,
                        fileName = fileName,
                        contentLength = totalLen,
                        mimeType = mime
                    )
                }

                // Fallback: parse virus-scan confirmation form hidden inputs if HTML is returned
                val html = resp.body?.string().orEmpty()
                if (html.contains("accounts.google.com/ServiceLogin", true) ||
                    html.contains("Sign in to continue to Google Drive", true)
                ) {
                    return@use GoogleDriveDownload(
                        downloadUrl = rawUrl,
                        fileName = "drive_file",
                        requiresLogin = true
                    )
                }
                val confirm = Regex("""name="confirm"\s+value="([^"]+)"""").find(html)?.groupValues?.getOrNull(1) ?: "t"
                val uuid = Regex("""name="uuid"\s+value="([^"]+)"""").find(html)?.groupValues?.getOrNull(1)
                val resolved = if (uuid != null) {
                    "https://drive.usercontent.google.com/download?id=$fileId&export=download&confirm=$confirm&uuid=$uuid"
                } else {
                    directUrl
                }
                val title = Regex("""<meta\s+property="og:title"\s+content="([^"]+)"""").find(html)?.groupValues?.getOrNull(1)
                    ?: "GoogleDrive_$fileId"
                GoogleDriveDownload(
                    downloadUrl = resolved,
                    fileName = FormatUtils.sanitizeFileName(title, "GoogleDrive_$fileId"),
                    contentLength = -1L,
                    mimeType = ""
                )
            }
        }.getOrElse {
            GoogleDriveDownload(
                downloadUrl = directUrl,
                fileName = "GoogleDrive_$fileId",
                contentLength = -1L,
                mimeType = ""
            )
        }
    }

    fun isYouTubeUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        return lower.contains("youtube.com/") ||
            lower.contains("youtu.be/") ||
            lower.contains("music.youtube.com/") ||
            lower.contains("youtube-nocookie.com/")
    }

    fun isSocialVideoPlatform(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        return isYouTubeUrl(lower) ||
            lower.contains("facebook.com/") ||
            lower.contains("fb.watch/") ||
            lower.contains("tiktok.com/") ||
            lower.contains("dailymotion.com/") ||
            lower.contains("dai.ly/") ||
            lower.contains("vimeo.com/") ||
            lower.contains("instagram.com/") ||
            lower.contains("twitter.com/") ||
            lower.contains("x.com/") ||
            lower.contains("twitch.tv/") ||
            lower.contains("streamable.com/")
    }

    fun tryExtract(baseClient: OkHttpClient, rawUrl: String, userAgent: String = ""): List<CapturedStream> {
        val url = rawUrl.trim()
        val lower = url.lowercase(Locale.US)
        val client = timedClient(baseClient)
        val ua = userAgent.ifBlank { DESKTOP_UA }

        return runCatching {
            when {
                isYouTubeUrl(lower) -> emptyList() // No local YouTube cipher/bot-wall bypass
                lower.contains("dailymotion.com/") || lower.contains("dai.ly/") ->
                    extractDailymotion(client, url, ua)
                lower.contains("vimeo.com/") ->
                    extractVimeo(client, url, ua)
                lower.contains("facebook.com/") || lower.contains("fb.watch/") ->
                    extractFacebook(client, url, ua)
                lower.contains("tiktok.com/") ->
                    extractTikTok(client, url, ua)
                else -> emptyList()
            }
        }.getOrDefault(emptyList())
    }

    private val GENERIC_TITLES = setOf(
        "", "video", "stream", "media", "index", "home", "watch", "player", "embed",
        "dailymotion", "youtube", "facebook", "instagram", "tiktok", "vimeo", "twitter", "x"
    )

    fun isGenericTitle(title: String?): Boolean {
        val clean = title?.trim()?.lowercase(Locale.US).orEmpty()
        if (clean.isBlank() || clean.length <= 2) return true
        if (clean in GENERIC_TITLES) return true
        if (clean.startsWith("http://") || clean.startsWith("https://")) return true
        if (Regex("""^[a-z0-9]{1,2}\.[a-z]+$""").matches(clean)) return true
        return false
    }

    /**
     * Fetches a real human-readable video title from Dailymotion's public metadata API
     * or page OpenGraph/HTML <title> when the browser sniffer only sees a generic site name.
     */
    fun fetchPageVideoTitle(baseClient: OkHttpClient, pageUrl: String, userAgent: String = ""): String? {
        if (pageUrl.isBlank() || !pageUrl.startsWith("http", true)) return null
        val client = timedClient(baseClient)
        val ua = userAgent.ifBlank { DESKTOP_UA }
        return runCatching {
            val lower = pageUrl.lowercase(Locale.US)
            if (lower.contains("dailymotion.com/") || lower.contains("dai.ly/")) {
                val id = extractDailymotionId(pageUrl)
                if (id != null) {
                    val req = Request.Builder()
                        .url("https://www.dailymotion.com/player/metadata/video/$id")
                        .header("User-Agent", ua)
                        .header("Referer", "https://www.dailymotion.com/")
                        .header("Accept", "application/json")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val title = JSONObject(resp.body?.string().orEmpty()).optString("title").trim()
                            if (title.isNotBlank() && !isGenericTitle(title)) return@runCatching title
                        }
                    }
                }
            }
            val req = Request.Builder()
                .url(pageUrl)
                .header("User-Agent", ua)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val html = resp.body?.string().orEmpty().take(120_000)
                val ogTitle = Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                    ?: Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:title["']""", RegexOption.IGNORE_CASE)
                        .find(html)?.groupValues?.getOrNull(1)
                val pageTitle = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)
                val candidate = (ogTitle ?: pageTitle)?.trim()
                    ?.replace("&amp;", "&")
                    ?.replace("&quot;", "\"")
                    ?.replace("&#39;", "'")
                    ?.substringBefore(" - Dailymotion")
                    ?.substringBefore(" | Dailymotion")
                    ?.substringBefore(" - YouTube")
                    ?.substringBefore(" | Facebook")
                    ?.trim()
                if (!candidate.isNullOrBlank() && !isGenericTitle(candidate)) candidate else null
            }
        }.getOrNull()
    }

    private fun extractDailymotionId(url: String): String? {
        Regex("""dailymotion\.com/(?:embed/)?video/([a-zA-Z0-9]+)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1)?.let { return it }
        Regex("""dai\.ly/([a-zA-Z0-9]+)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    private fun extractDailymotion(client: OkHttpClient, pageUrl: String, ua: String): List<CapturedStream> {
        val id = extractDailymotionId(pageUrl) ?: return emptyList()
        val metaUrl = "https://www.dailymotion.com/player/metadata/video/$id"
        val req = Request.Builder()
            .url(metaUrl)
            .header("User-Agent", ua)
            .header("Referer", "https://www.dailymotion.com/")
            .header("Accept", "application/json")
            .get()
            .build()
        val jsonText = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            resp.body?.string().orEmpty()
        }
        if (jsonText.isBlank()) return emptyList()

        val root = JSONObject(jsonText)
        if (root.has("error")) return emptyList()
        val title = root.optString("title").ifBlank { "Dailymotion_$id" }
        val duration = root.optDouble("duration", 0.0)
        val qualities = root.optJSONObject("qualities") ?: return emptyList()

        val streams = mutableListOf<CapturedStream>()
        val keys = qualities.keys()
        while (keys.hasNext()) {
            val qKey = keys.next()
            val arr = qualities.optJSONArray(qKey) ?: continue
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val streamUrl = entry.optString("url")
                if (!streamUrl.startsWith("http")) continue
                val type = entry.optString("type").lowercase(Locale.US)
                val isHls = type.contains("mpegurl") || streamUrl.contains(".m3u8", true)
                val height = qKey.toIntOrNull() ?: SnifferJs.inferHeightFromUrl(streamUrl)
                val qualityLabel = when {
                    height > 0 -> "${height}p"
                    qKey.equals("auto", true) -> "Auto"
                    else -> qKey.uppercase(Locale.US)
                }
                streams.add(
                    CapturedStream(
                        url = streamUrl,
                        title = title,
                        pageUrl = pageUrl,
                        mimeType = if (isHls) "application/vnd.apple.mpegurl" else "video/mp4",
                        formatLabel = if (isHls) "HLS" else "MP4",
                        qualityLabel = qualityLabel,
                        heightPx = height,
                        durationSec = duration,
                        isHls = isHls,
                        referer = "https://www.dailymotion.com/",
                        userAgent = ua,
                        isProbing = true
                    )
                )
            }
        }
        return streams
            .distinctBy { it.url }
            .sortedByDescending { if (it.heightPx > 0) it.heightPx else -1 }
    }

    private fun extractVimeoId(url: String): String? {
        Regex("""vimeo\.com/(?:video/)?(\d+)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    private fun extractVimeo(client: OkHttpClient, pageUrl: String, ua: String): List<CapturedStream> {
        val id = extractVimeoId(pageUrl) ?: return emptyList()
        val configUrl = "https://player.vimeo.com/video/$id/config"
        val req = Request.Builder()
            .url(configUrl)
            .header("User-Agent", ua)
            .header("Referer", "https://vimeo.com/")
            .header("Accept", "application/json")
            .get()
            .build()
        val jsonText = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            resp.body?.string().orEmpty()
        }
        if (jsonText.isBlank()) return emptyList()

        val root = JSONObject(jsonText)
        val video = root.optJSONObject("video")
        val title = video?.optString("title").orEmpty().ifBlank { "Vimeo_$id" }
        val duration = video?.optDouble("duration", 0.0) ?: 0.0
        val files = root.optJSONObject("request")?.optJSONObject("files") ?: return emptyList()

        val streams = mutableListOf<CapturedStream>()
        val progressive = files.optJSONArray("progressive")
        if (progressive != null) {
            for (i in 0 until progressive.length()) {
                val item = progressive.optJSONObject(i) ?: continue
                val mp4Url = item.optString("url")
                if (!mp4Url.startsWith("http")) continue
                val height = item.optInt("height", 0)
                val qLabel = item.optString("quality").ifBlank { if (height > 0) "${height}p" else "MP4" }
                streams.add(
                    CapturedStream(
                        url = mp4Url,
                        title = title,
                        pageUrl = pageUrl,
                        mimeType = item.optString("mime").ifBlank { "video/mp4" },
                        formatLabel = "MP4",
                        qualityLabel = qLabel,
                        heightPx = height,
                        durationSec = duration,
                        isHls = false,
                        referer = "https://vimeo.com/",
                        userAgent = ua,
                        isProbing = true
                    )
                )
            }
        }

        val hlsCdns = files.optJSONObject("hls")?.optJSONObject("cdns")
        if (hlsCdns != null) {
            val defaultCdn = files.optJSONObject("hls")?.optString("default_cdn").orEmpty()
            val cdnObj = (if (defaultCdn.isNotBlank()) hlsCdns.optJSONObject(defaultCdn) else null)
                ?: hlsCdns.keys().takeIf { it.hasNext() }?.next()?.let { hlsCdns.optJSONObject(it) }
            val hlsUrl = cdnObj?.optString("url").orEmpty()
            if (hlsUrl.startsWith("http")) {
                streams.add(
                    CapturedStream(
                        url = hlsUrl,
                        title = title,
                        pageUrl = pageUrl,
                        mimeType = "application/vnd.apple.mpegurl",
                        formatLabel = "HLS",
                        qualityLabel = "Auto",
                        durationSec = duration,
                        isHls = true,
                        referer = "https://vimeo.com/",
                        userAgent = ua,
                        isProbing = true
                    )
                )
            }
        }

        return streams
            .distinctBy { it.url }
            .sortedByDescending { if (it.heightPx > 0) it.heightPx else -1 }
    }

    private fun extractFacebookTitle(html: String, pageUrl: String): String {
        fun cleanCandidate(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val decoded = raw
                .replace("\\u0026", "&")
                .replace("\\u003C", "<")
                .replace("\\u003E", ">")
                .replace("\\/", "/")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#039;", "'")
                .replace("&#39;", "'")
                .replace(Regex("&#x([0-9a-fA-F]+);")) {
                    it.groupValues[1].toIntOrNull(16)?.toChar()?.toString().orEmpty()
                }
                .replace(Regex("&#(\\d+);")) {
                    it.groupValues[1].toIntOrNull()?.toChar()?.toString().orEmpty()
                }
                .replace(Regex("\\s+"), " ")
                .replace(Regex("\\s*[|•-]\\s*Facebook\\s*$", RegexOption.IGNORE_CASE), "")
                .trim()
            val lower = decoded.lowercase(Locale.US)
            if (decoded.length < 3 ||
                lower == "facebook" ||
                lower == "watch" ||
                lower == "reels" ||
                lower.startsWith("log in") ||
                lower.startsWith("login") ||
                lower.startsWith("see posts, photos")
            ) return null
            return decoded.take(70).trim()
        }

        val candidates = listOf(
            Regex("""<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:title["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+property=["']og:description["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex(""""title"\s*:\s*\{\s*"text"\s*:\s*"([^"]{3,180})""""),
            Regex(""""message"\s*:\s*\{\s*"text"\s*:\s*"([^"]{3,180})""""),
            Regex("<title[^>]*>([^<]+)</title>", RegexOption.IGNORE_CASE)
        )
        for (regex in candidates) {
            val found = regex.find(html)?.groupValues?.getOrNull(1)
            val cleaned = cleanCandidate(found)
            if (cleaned != null) return cleaned
        }
        val id = Regex("""(?:/reel/|/videos/|v=)(\d+)""").find(pageUrl)?.groupValues?.getOrNull(1)
        return if (!id.isNullOrBlank()) "Facebook_Reel_${id.takeLast(8)}" else "Facebook_Video_${System.currentTimeMillis() % 100000}"
    }

    private fun extractFacebook(client: OkHttpClient, pageUrl: String, ua: String): List<CapturedStream> {
        val req = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", ua)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Sec-Fetch-Mode", "navigate")
            .get()
            .build()
        val html = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val mime = resp.header("Content-Type").orEmpty()
            if (!LinkExtractor.isHtmlMimeType(mime)) return emptyList()
            resp.body?.string().orEmpty().take(900_000)
        }
        if (html.isBlank()) return emptyList()

        val title = extractFacebookTitle(html, pageUrl)

        val fields = listOf(
            "browser_native_hd_url" to "HD",
            "playable_url_quality_hd" to "HD",
            "browser_native_sd_url" to "SD",
            "playable_url" to "SD"
        )
        val streams = mutableListOf<CapturedStream>()
        for ((key, quality) in fields) {
            val regex = Regex(""""$key"\s*:\s*"(https?:[^"]+)"""")
            regex.find(html)?.groupValues?.getOrNull(1)?.let { raw ->
                val clean = raw
                    .replace("\\/", "/")
                    .replace("\\u0025", "%")
                    .replace("\\u0026", "&")
                    .replace("\\u003C", "<")
                    .replace("\\u003E", ">")
                    .replace("&amp;", "&")
                if (clean.startsWith("http") && !LinkExtractor.isHtmlEmbedOrPlayerUrl(clean)) {
                    val h = if (quality == "HD") 720 else 480
                    streams.add(
                        CapturedStream(
                            url = clean,
                            title = title,
                            pageUrl = pageUrl,
                            mimeType = "video/mp4",
                            formatLabel = "MP4",
                            qualityLabel = quality,
                            heightPx = h,
                            referer = "https://www.facebook.com/",
                            userAgent = ua,
                            isProbing = true
                        )
                    )
                }
            }
        }
        return streams.distinctBy { it.url }
    }

    private fun extractTikTok(client: OkHttpClient, pageUrl: String, ua: String): List<CapturedStream> {
        val req = Request.Builder()
            .url(pageUrl)
            .header("User-Agent", ua)
            .header("Accept", "text/html,application/xhtml+xml")
            .header("Accept-Language", "en-US,en;q=0.9")
            .get()
            .build()
        val (html, cookies) = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val mime = resp.header("Content-Type").orEmpty()
            if (!LinkExtractor.isHtmlMimeType(mime)) return emptyList()
            val setCookies = resp.headers("Set-Cookie").joinToString("; ") { it.substringBefore(';') }
            resp.body?.string().orEmpty().take(900_000) to setCookies
        }
        if (html.isBlank()) return emptyList()

        val title = Regex("<title[^>]*>([^<]+)</title>", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: FormatUtils.deriveFileName(pageUrl)

        val candidates = linkedSetOf<String>()
        listOf("downloadAddr", "playAddr").forEach { field ->
            Regex(""""$field"\s*:\s*"(https?:[^"]+)"""")
                .findAll(html)
                .forEach { m ->
                    val raw = m.groupValues.getOrNull(1).orEmpty()
                        .replace("\\u002F", "/")
                        .replace("\\/", "/")
                        .replace("\\u0026", "&")
                        .replace("&amp;", "&")
                    if (raw.startsWith("http") && !raw.contains(".webp", true) && !LinkExtractor.isHtmlEmbedOrPlayerUrl(raw)) {
                        candidates.add(raw)
                    }
                }
        }

        return candidates.take(4).mapIndexed { idx, videoUrl ->
            CapturedStream(
                url = videoUrl,
                title = title,
                pageUrl = pageUrl,
                mimeType = "video/mp4",
                formatLabel = "MP4",
                qualityLabel = if (idx == 0) "HD" else "Alt $idx",
                heightPx = if (idx == 0) 720 else 480,
                referer = "https://www.tiktok.com/",
                cookies = cookies,
                userAgent = ua,
                isProbing = true
            )
        }
    }
}
