package com.example.engine

import com.example.browser.SnifferJs
import com.example.data.CapturedStream
import com.example.data.FormatUtils
import com.example.data.GrabbedCategory
import com.example.data.GrabbedLinkItem
import com.example.data.HlsVariant
import com.example.data.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

data class HlsKeyInfo(
    val method: String,
    val uri: String = "",
    val ivHex: String = ""
)

data class HlsPlaylistProbe(
    val isMaster: Boolean,
    val variants: List<HlsVariant> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val segmentUrls: List<String> = emptyList(),
    val segmentKeys: List<HlsKeyInfo?> = emptyList(),
    val initMapUrl: String = "",
    val mediaSequence: Long = 0L,
    val hasUnsupportedEncryption: Boolean = false,
    val unsupportedMethod: String = "",
    val totalDurationSec: Double = 0.0,
    val estimatedSizeBytes: Long = -1L,
    val bandwidthBps: Long = 0L
)

data class DashRepresentation(
    val url: String,
    val width: Int,
    val height: Int,
    val bandwidthBps: Long,
    val mimeType: String,
    val isAudio: Boolean,
    val isDirectBaseUrl: Boolean,
    val estimatedSizeBytes: Long
)

data class DashManifestProbe(
    val totalDurationSec: Double,
    val isDrmProtected: Boolean,
    val representations: List<DashRepresentation>
)

data class MediaMetaProbe(
    val finalUrl: String,
    val contentLength: Long,
    val mimeType: String,
    val contentDisposition: String?,
    val supportsRanges: Boolean,
    val isHls: Boolean,
    val isDash: Boolean = false,
    val hlsProbe: HlsPlaylistProbe? = null,
    val dashProbe: DashManifestProbe? = null
)

object LinkExtractor {

    private val DOC_EXTENSIONS = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "epub", "rtf")
    private val ARCHIVE_EXTENSIONS = setOf("zip", "rar", "7z", "tar", "gz", "apk", "iso", "dmg", "exe", "bin")
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
    private val MEDIA_EXTENSIONS = setOf("mp4", "m4v", "webm", "mkv", "mov", "avi", "flv", "m3u8", "mpd", "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav")

    private val DIRECT_MEDIA_EXTENSIONS = setOf(
        "mp4", "m4v", "webm", "mkv", "mov", "avi", "flv", "3gp",
        "m3u8", "mpd", "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav"
    )

    private val EMBED_OR_PAGE_HOST_PATHS = listOf(
        "youtube.com/embed/",
        "youtube-nocookie.com/embed/",
        "youtube.com/shorts/",
        "youtube.com/watch",
        "youtube.com/playlist",
        "music.youtube.com/",
        "m.youtube.com/watch",
        "m.youtube.com/shorts/",
        "m.youtube.com/playlist",
        "youtu.be/",
        "facebook.com/watch",
        "m.facebook.com/watch",
        "facebook.com/reel/",
        "facebook.com/share/",
        "fb.watch/",
        "facebook.com/plugins/video",
        "tiktok.com/@",
        "vm.tiktok.com/",
        "vt.tiktok.com/",
        "tiktok.com/embed/",
        "dailymotion.com/video/",
        "dailymotion.com/embed/",
        "dai.ly/",
        "player.vimeo.com/video/",
        "instagram.com/p/",
        "instagram.com/reel/",
        "player.twitch.tv",
        "twitch.tv/embed",
        "streamable.com/e/",
        "twitter.com/i/videos/",
        "x.com/i/videos/"
    )

    fun isHtmlMimeType(mime: String?): Boolean {
        val clean = mime?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
        return clean == "text/html" || clean == "application/xhtml+xml" || clean == "application/xhtml"
    }

    fun isWebpageOrTextMime(mime: String?): Boolean {
        val clean = mime?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
        return isHtmlMimeType(clean) || clean == "text/plain"
    }

    private fun hasDirectMediaSignature(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        val path = lower.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('.', "")
        return ext in DIRECT_MEDIA_EXTENSIONS ||
            lower.contains("mime=video") ||
            lower.contains("mime=audio") ||
            lower.contains("videoplayback")
    }

    /**
     * Returns true when a URL points to an HTML video embed/player/watch page rather than
     * a direct media file or adaptive manifest.
     */
    fun isHtmlEmbedOrPlayerUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (hasDirectMediaSignature(lower)) return false
        if (EMBED_OR_PAGE_HOST_PATHS.any { lower.contains(it) }) return true
        if (Regex("""vimeo\.com/(?:video/)?\d+""", RegexOption.IGNORE_CASE).containsMatchIn(lower)) return true
        val path = lower.substringAfter("://", "").substringAfter('/', "").substringBefore('?').substringBefore('#')
        val paddedPath = "/$path/"
        if (paddedPath.contains("/embed/") || paddedPath.contains("/player/")) return true
        if (lower.contains("instagram.com/") && lower.contains("/embed")) return true
        return false
    }

    /**
     * Resolves a page URL by checking if it is a direct media/file link, an HLS/DASH manifest,
     * a supported public video platform, or an HTML page containing embedded video/audio URLs.
     */
    suspend fun inspectUrl(
        client: OkHttpClient,
        rawUrl: String,
        referer: String = "",
        cookies: String = "",
        userAgent: String = ""
    ): List<CapturedStream> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            return@withContext emptyList()
        }

        val timedClient = client.newBuilder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.SECONDS)
            .build()

        val lower = url.lowercase(Locale.US)
        if (lower.contains(".m3u8")) {
            val probe = probeHlsPlaylist(timedClient, url, referer, cookies, userAgent)
            return@withContext hlsProbeToStreams(url, FormatUtils.deriveFileName(url), referer, cookies, userAgent, probe)
        }
        if (SnifferJs.isDashUrl(url)) {
            val dash = probeDashManifest(timedClient, url, referer, cookies, userAgent)
            return@withContext dashProbeToStreams(url, FormatUtils.deriveFileName(url), referer, cookies, userAgent, dash)
        }

        // Try dedicated public-API/metadata platform extractors first (Dailymotion, Vimeo, Facebook, TikTok)
        // Return immediately on empty so social pages never stall on fallback HTML scraping.
        if (!hasDirectMediaSignature(url) && PlatformExtractors.isSocialVideoPlatform(url)) {
            if (PlatformExtractors.isYouTubeUrl(url)) {
                return@withContext emptyList()
            }
            return@withContext PlatformExtractors.tryExtract(timedClient, url, userAgent)
        }

        val headReq = Request.Builder().url(url).applyHeaders(referer, cookies, userAgent).head().build()
        val headResp = runCatching { timedClient.newCall(headReq).execute() }.getOrNull()
        val contentType = headResp?.header("Content-Type").orEmpty().lowercase(Locale.US)
        val contentLen = headResp?.header("Content-Length")?.toLongOrNull() ?: -1L
        val disp = headResp?.header("Content-Disposition")
        headResp?.close()

        val looksLikeHls = contentType.contains("mpegurl") || contentType.contains("x-mpegurl")
        if (looksLikeHls) {
            val probe = probeHlsPlaylist(timedClient, url, referer, cookies, userAgent)
            return@withContext hlsProbeToStreams(url, FormatUtils.deriveFileName(url, disp, contentType), referer, cookies, userAgent, probe)
        }
        val looksLikeDash = contentType.contains("dash+xml")
        if (looksLikeDash) {
            val dash = probeDashManifest(timedClient, url, referer, cookies, userAgent)
            return@withContext dashProbeToStreams(url, FormatUtils.deriveFileName(url, disp, contentType), referer, cookies, userAgent, dash)
        }

        val isHtml = isHtmlMimeType(contentType)
        if (!isHtml && contentType.isNotBlank()) {
            val name = FormatUtils.deriveFileName(url, disp, contentType)
            val ext = name.substringAfterLast('.', "FILE").uppercase(Locale.US)
            val height = SnifferJs.inferHeightFromUrl(url)
            val isAudio = contentType.startsWith("audio/") || SnifferJs.isAudioUrl(url)
            return@withContext listOf(
                CapturedStream(
                    url = url,
                    title = name,
                    pageUrl = referer.ifBlank { url },
                    mimeType = contentType.substringBefore(';').ifBlank { FormatUtils.guessMimeType(name) },
                    formatLabel = ext.take(5),
                    qualityLabel = if (height > 0) "${height}p" else "",
                    heightPx = height,
                    sizeBytes = contentLen,
                    isEstimatedSize = false,
                    isHls = false,
                    isAudio = isAudio,
                    referer = referer,
                    cookies = cookies,
                    userAgent = userAgent,
                    isProbing = false
                )
            )
        }

        // Parse HTML for embedded direct video/source/m3u8/mpd/JSON stream URLs (skip HTML embed/player pages!)
        val getReq = Request.Builder().url(url).applyHeaders(referer.ifBlank { url }, cookies, userAgent).get().build()
        val body = runCatching {
            timedClient.newCall(getReq).execute().use { resp ->
                if (!resp.isSuccessful) "" else resp.body?.string().orEmpty().take(768_000)
            }
        }.getOrDefault("")
        if (body.isBlank()) return@withContext emptyList()

        val title = Regex("<title[^>]*>([^<]+)</title>", RegexOption.IGNORE_CASE)
            .find(body)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: FormatUtils.extractHost(url)

        val candidates = linkedSetOf<String>()
        val strictDirectPatterns = listOf(
            Regex("""<meta[^>]+property=["']og:video(?::url|:secure_url)?["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        )
        val generalPatterns = listOf(
            Regex("""<(?:video|source|audio)[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""["'](?:file|hls|dash|contentUrl|video_url|stream_url)["']\s*:\s*["'](https?:[^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""https?://[^\s"'<>\\]+\.(?:m3u8|mpd|mp4|webm|mkv|mp3|m4a)(?:\?[^\s"'<>\\]*)?""", RegexOption.IGNORE_CASE)
        )

        fun normalizeCandidate(rawValue: String): String {
            val cleaned = rawValue
                .replace("\\/", "/")
                .replace("\\u0026", "&")
                .replace("&amp;", "&")
            return resolveUrl(url, cleaned)
        }

        // og:video:* frequently points to HTML iframe/embed pages (e.g., youtube.com/embed/...),
        // so only keep it when it has a direct media extension or stream signature.
        for (p in strictDirectPatterns) {
            p.findAll(body).forEach { match ->
                val raw = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: match.value
                val resolved = normalizeCandidate(raw)
                if (resolved.startsWith("http") &&
                    !SnifferJs.isNoiseUrl(resolved) &&
                    !isHtmlEmbedOrPlayerUrl(resolved) &&
                    hasDirectMediaSignature(resolved)
                ) {
                    candidates.add(resolved)
                }
            }
        }

        for (p in generalPatterns) {
            p.findAll(body).forEach { match ->
                val raw = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: match.value
                val resolved = normalizeCandidate(raw)
                if (resolved.startsWith("http") &&
                    !SnifferJs.isNoiseUrl(resolved) &&
                    !isHtmlEmbedOrPlayerUrl(resolved)
                ) {
                    candidates.add(resolved)
                }
            }
        }

        candidates.take(10).mapNotNull { mediaUrl ->
            val mediaLower = mediaUrl.lowercase(Locale.US)
            val isHls = mediaLower.contains(".m3u8")
            val isDash = SnifferJs.isDashUrl(mediaUrl)
            val isAudio = SnifferJs.isAudioUrl(mediaUrl)
            val height = SnifferJs.inferHeightFromUrl(mediaUrl)
            val rawExt = mediaUrl.substringBefore('?').substringBefore('#').substringAfterLast('.', "")
                .lowercase(Locale.US)
                .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
                .orEmpty()
            // Skip suspicious non-media URLs that lack an extension and direct media signature
            if (!isHls && !isDash && rawExt.isEmpty() && !hasDirectMediaSignature(mediaUrl)) {
                return@mapNotNull null
            }
            val guessedMime = when {
                isHls -> "application/vnd.apple.mpegurl"
                isDash -> "application/dash+xml"
                else -> FormatUtils.guessMimeType(mediaUrl)
            }
            if (isHtmlMimeType(guessedMime)) return@mapNotNull null

            val derivedName = FormatUtils.deriveFileName(mediaUrl)
            val streamTitle = if (derivedName.contains('.') && derivedName.length > 4) {
                derivedName
            } else {
                title
            }

            CapturedStream(
                url = mediaUrl,
                title = streamTitle,
                pageUrl = url,
                mimeType = guessedMime,
                formatLabel = when {
                    isHls -> "HLS"
                    isDash -> "DASH"
                    rawExt.isNotEmpty() -> rawExt.uppercase(Locale.US).take(4)
                    else -> "STREAM"
                },
                qualityLabel = if (height > 0) "${height}p" else if (isHls || isDash) "Adaptive" else "",
                heightPx = height,
                sizeBytes = -1L,
                isHls = isHls,
                isDash = isDash,
                isAudio = isAudio,
                referer = url,
                cookies = cookies,
                userAgent = userAgent,
                isProbing = true
            )
        }
    }

    /**
     * 1DM-style Website Grabber: crawls a webpage's HTML to collect links, media, documents,
     * archives, and images so the user can filter and batch-download selected items.
     */
    suspend fun crawlPageLinks(
        client: OkHttpClient,
        pageUrl: String,
        cookies: String = "",
        userAgent: String = ""
    ): List<GrabbedLinkItem> = withContext(Dispatchers.IO) {
        if (!pageUrl.startsWith("http://", true) && !pageUrl.startsWith("https://", true)) {
            return@withContext emptyList()
        }
        val req = Request.Builder().url(pageUrl).applyHeaders(pageUrl, cookies, userAgent).get().build()
        val html = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) "" else resp.body?.string().orEmpty().take(768_000)
            }
        }.getOrDefault("")
        if (html.isBlank()) return@withContext emptyList()

        val found = linkedMapOf<String, GrabbedLinkItem>()
        val attrRegex = Regex("""<(?:a|video|audio|source|img)[^>]+(?:href|src)=["']([^"'#]+)["']""", RegexOption.IGNORE_CASE)
        attrRegex.findAll(html).forEach { match ->
            val raw = match.groupValues.getOrNull(1)?.trim().orEmpty()
                .replace("&amp;", "&")
            if (raw.isBlank() || raw.startsWith("javascript:", true) || raw.startsWith("mailto:", true) || raw.startsWith("data:", true) || raw.startsWith("blob:", true)) {
                return@forEach
            }
            val abs = resolveUrl(pageUrl, raw)
            if (!abs.startsWith("http://", true) && !abs.startsWith("https://", true)) return@forEach
            if (SnifferJs.isAdOrTracker(abs)) return@forEach
            if (found.containsKey(abs)) return@forEach

            val ext = abs.substringBefore('?').substringBefore('#').substringAfterLast('.', "").lowercase(Locale.US)
            val category = when {
                ext in MEDIA_EXTENSIONS || abs.contains("mime=video", true) || abs.contains("mime=audio", true) -> GrabbedCategory.MEDIA
                ext in DOC_EXTENSIONS -> GrabbedCategory.DOCS
                ext in ARCHIVE_EXTENSIONS -> GrabbedCategory.ARCHIVES
                ext in IMAGE_EXTENSIONS -> GrabbedCategory.IMAGES
                else -> return@forEach
            }
            val label = FormatUtils.deriveFileName(abs)
            found[abs] = GrabbedLinkItem(
                url = abs,
                label = label,
                formatLabel = ext.ifBlank { "FILE" }.uppercase(Locale.US).take(5),
                category = category,
                mimeType = FormatUtils.guessMimeType(label),
                selected = category == GrabbedCategory.MEDIA
            )
        }
        found.values.take(120)
    }

    fun probeHlsPlaylist(
        client: OkHttpClient,
        playlistUrl: String,
        referer: String = "",
        cookies: String = "",
        userAgent: String = ""
    ): HlsPlaylistProbe? {
        val req = Request.Builder().url(playlistUrl).applyHeaders(referer, cookies, userAgent).get().build()
        val text = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }
        }.getOrNull() ?: return null

        if (!text.contains("#EXTM3U", ignoreCase = true)) return null
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

        // Master playlist?
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF", ignoreCase = true) }) {
            val variants = mutableListOf<HlsVariant>()
            val rawSubtitles = mutableListOf<SubtitleTrack>()
            var i = 0
            while (i < lines.size) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-MEDIA:", ignoreCase = true)) {
                    val type = extractM3u8Attr(line, "TYPE").uppercase(Locale.US)
                    if (type == "SUBTITLES") {
                        val subUri = extractM3u8Attr(line, "URI")
                        if (subUri.isNotBlank()) {
                            val absSubUrl = resolveUrl(playlistUrl, subUri)
                            val lang = extractM3u8Attr(line, "LANGUAGE")
                            val name = extractM3u8Attr(line, "NAME").ifBlank { lang.ifBlank { "Subtitle" } }
                            val isM3u8Sub = absSubUrl.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
                            rawSubtitles.add(
                                SubtitleTrack(
                                    url = absSubUrl,
                                    name = name,
                                    language = lang,
                                    mimeType = if (absSubUrl.contains(".srt", true)) "application/x-subrip" else "text/vtt",
                                    isHls = isM3u8Sub
                                )
                            )
                        }
                    }
                } else if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                    val bw = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val res = Regex("RESOLUTION=(\\d+x\\d+)").find(line)?.groupValues?.get(1).orEmpty()
                    val height = res.substringAfter('x', "").toIntOrNull() ?: 0
                    val codecs = Regex("CODECS=\"([^\"]+)\"").find(line)?.groupValues?.get(1).orEmpty()
                    val nextUrlLine = lines.drop(i + 1).firstOrNull { !it.startsWith("#") }
                    if (!nextUrlLine.isNullOrBlank()) {
                        val absUrl = resolveUrl(playlistUrl, nextUrlLine)
                        variants.add(
                            HlsVariant(
                                url = absUrl,
                                resolution = res,
                                heightPx = if (height > 0) height else SnifferJs.inferHeightFromUrl(absUrl),
                                bandwidthBps = bw,
                                codecs = codecs
                            )
                        )
                    }
                }
                i++
            }
            val enrichedVariants = variants
                .distinctBy { it.url }
                .sortedByDescending { if (it.heightPx > 0) it.heightPx else (it.bandwidthBps / 1000).toInt() }
                .take(8)
                .map { variant ->
                    val child = probeMediaPlaylistFast(client, variant.url, variant.bandwidthBps, referer, cookies, userAgent)
                    if (child != null) {
                        variant.copy(
                            estimatedSizeBytes = child.estimatedSizeBytes,
                            segmentCount = child.segmentUrls.size,
                            totalDurationSec = child.totalDurationSec
                        )
                    } else variant
                }
            val defaultDur = enrichedVariants.firstOrNull { it.totalDurationSec > 0.0 }?.totalDurationSec ?: 0.0
            val defaultParts = enrichedVariants.firstOrNull { it.segmentCount > 0 }?.segmentCount ?: 0
            val enrichedSubs = rawSubtitles
                .distinctBy { it.url }
                .take(20)
                .mapIndexed { idx, sub ->
                    // Probe the first few subtitle playlists quickly for exact part count & duration; fallback to video duration
                    if (sub.isHls && idx < 3) {
                        val subProbe = probeMediaPlaylistFast(client, sub.url, 0L, referer, cookies, userAgent)
                        if (subProbe != null) {
                            sub.copy(
                                segmentCount = subProbe.segmentUrls.size,
                                durationSec = subProbe.totalDurationSec.takeIf { it > 0.0 } ?: defaultDur
                            )
                        } else {
                            sub.copy(durationSec = defaultDur, segmentCount = defaultParts)
                        }
                    } else {
                        sub.copy(durationSec = defaultDur, segmentCount = if (sub.isHls) defaultParts else 1)
                    }
                }
            return HlsPlaylistProbe(isMaster = true, variants = enrichedVariants, subtitles = enrichedSubs)
        }

        // Media playlist
        return probeMediaPlaylistFromLines(playlistUrl, lines, 0L)
    }

    private fun extractM3u8Attr(line: String, key: String): String {
        val quoted = Regex("""\b$key="([^"]*)"""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.getOrNull(1)
        if (quoted != null) return quoted.trim()
        return Regex("""\b$key=([^,\s]+)""", RegexOption.IGNORE_CASE).find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    /**
     * Parses unencrypted DASH .mpd manifests to surface video/audio representations,
     * resolution labels, duration, and estimated sizes. Flags DRM-protected manifests cleanly.
     */
    fun probeDashManifest(
        client: OkHttpClient,
        mpdUrl: String,
        referer: String = "",
        cookies: String = "",
        userAgent: String = ""
    ): DashManifestProbe? {
        val req = Request.Builder().url(mpdUrl).applyHeaders(referer, cookies, userAgent).get().build()
        val xml = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty().take(512_000)
            }
        }.getOrNull() ?: return null
        if (!xml.contains("<MPD", ignoreCase = true)) return null

        val isDrm = xml.contains("<ContentProtection", ignoreCase = true)
        val durationSec = parseIsoDurationSec(
            Regex("""mediaPresentationDuration=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(xml)?.groupValues?.getOrNull(1).orEmpty()
        )
        val mpdBaseUrl = Regex("""<MPD[^>]*>.*?<BaseURL[^>]*>([^<]+)</BaseURL>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            .let { if (it.isNotBlank()) resolveUrl(mpdUrl, it) else mpdUrl }

        val reps = mutableListOf<DashRepresentation>()
        val adaptationRegex = Regex("""<AdaptationSet([^>]*)>(.*?)</AdaptationSet>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val repRegex = Regex("""<Representation([^>]*)(?:>(.*?)</Representation>|/>)""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

        adaptationRegex.findAll(xml).forEach { setMatch ->
            val setAttrs = setMatch.groupValues[1]
            val setBody = setMatch.groupValues[2]
            val setMime = extractXmlAttr(setAttrs, "mimeType")
            val setContentType = extractXmlAttr(setAttrs, "contentType")

            repRegex.findAll(setBody).forEach { repMatch ->
                val repAttrs = repMatch.groupValues[1]
                val repBody = repMatch.groupValues.getOrNull(2).orEmpty()
                val mime = extractXmlAttr(repAttrs, "mimeType").ifBlank { setMime }
                val isAudio = mime.startsWith("audio/", true) || setContentType.equals("audio", true)
                val bw = extractXmlAttr(repAttrs, "bandwidth").toLongOrNull() ?: 0L
                val w = extractXmlAttr(repAttrs, "width").toIntOrNull() ?: 0
                val h = extractXmlAttr(repAttrs, "height").toIntOrNull() ?: 0
                val baseTag = Regex("""<BaseURL[^>]*>([^<]+)</BaseURL>""", RegexOption.IGNORE_CASE)
                    .find(repBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val hasDirectBase = baseTag.isNotBlank()
                val repUrl = if (hasDirectBase) resolveUrl(mpdBaseUrl, baseTag) else mpdUrl
                val estSize = if (bw > 0L && durationSec > 0.0) ((bw / 8.0) * durationSec).toLong() else -1L
                reps.add(
                    DashRepresentation(
                        url = repUrl,
                        width = w,
                        height = h,
                        bandwidthBps = bw,
                        mimeType = mime.ifBlank { if (isAudio) "audio/mp4" else "video/mp4" },
                        isAudio = isAudio,
                        isDirectBaseUrl = hasDirectBase,
                        estimatedSizeBytes = estSize
                    )
                )
            }
        }

        val sorted = reps
            .distinctBy { "${it.url}_${it.height}_${it.bandwidthBps}" }
            .sortedWith(compareBy<DashRepresentation> { it.isAudio }.thenByDescending { it.height }.thenByDescending { it.bandwidthBps })
            .take(8)
        return DashManifestProbe(
            totalDurationSec = durationSec,
            isDrmProtected = isDrm,
            representations = sorted
        )
    }

    private fun extractXmlAttr(attrs: String, name: String): String {
        return Regex("""\b$name=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(attrs)?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun parseIsoDurationSec(iso: String): Double {
        if (iso.isBlank()) return 0.0
        val match = Regex("""PT(?:(\d+(?:\.\d+)?)H)?(?:(\d+(?:\.\d+)?)M)?(?:(\d+(?:\.\d+)?)S)?""", RegexOption.IGNORE_CASE)
            .find(iso) ?: return 0.0
        val h = match.groupValues[1].toDoubleOrNull() ?: 0.0
        val m = match.groupValues[2].toDoubleOrNull() ?: 0.0
        val s = match.groupValues[3].toDoubleOrNull() ?: 0.0
        return h * 3600.0 + m * 60.0 + s
    }

    private fun probeMediaPlaylistFast(
        client: OkHttpClient,
        url: String,
        bandwidthBps: Long,
        referer: String,
        cookies: String,
        userAgent: String
    ): HlsPlaylistProbe? {
        val req = Request.Builder().url(url).applyHeaders(referer, cookies, userAgent).get().build()
        val text = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string().orEmpty()
            }
        }.getOrNull() ?: return null
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        return probeMediaPlaylistFromLines(url, lines, bandwidthBps)
    }

    private fun probeMediaPlaylistFromLines(
        baseUrl: String,
        lines: List<String>,
        knownBandwidthBps: Long
    ): HlsPlaylistProbe {
        var totalDuration = 0.0
        var initMapUrl = ""
        var mediaSequence = 0L
        var currentKey: HlsKeyInfo? = null
        var hasUnsupported = false
        var unsupportedMethod = ""
        val segments = mutableListOf<String>()
        val segmentKeys = mutableListOf<HlsKeyInfo?>()

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:", ignoreCase = true) -> {
                    mediaSequence = line.substringAfter(':').trim().toLongOrNull() ?: 0L
                }
                line.startsWith("#EXT-X-MAP:", ignoreCase = true) -> {
                    val uri = Regex("""URI="([^"]+)"""").find(line)?.groupValues?.getOrNull(1).orEmpty()
                    if (uri.isNotBlank() && initMapUrl.isBlank()) {
                        initMapUrl = resolveUrl(baseUrl, uri)
                    }
                }
                line.startsWith("#EXT-X-KEY:", ignoreCase = true) -> {
                    val method = Regex("""METHOD=([^,\s]+)""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)?.uppercase(Locale.US).orEmpty()
                    when (method) {
                        "", "NONE" -> currentKey = null
                        "AES-128" -> {
                            val uri = Regex("""URI="([^"]+)"""").find(line)?.groupValues?.getOrNull(1).orEmpty()
                            val iv = Regex("""IV=0x([0-9a-fA-F]+)""", RegexOption.IGNORE_CASE)
                                .find(line)?.groupValues?.getOrNull(1).orEmpty()
                            currentKey = if (uri.isNotBlank()) {
                                HlsKeyInfo(
                                    method = "AES-128",
                                    uri = resolveUrl(baseUrl, uri),
                                    ivHex = iv
                                )
                            } else {
                                hasUnsupported = true
                                unsupportedMethod = "AES-128 (missing key URI)"
                                null
                            }
                        }
                        else -> {
                            hasUnsupported = true
                            unsupportedMethod = method
                            currentKey = null
                        }
                    }
                }
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val dur = line.substringAfter(':').substringBefore(',').trim().toDoubleOrNull() ?: 0.0
                    totalDuration += dur
                }
                !line.startsWith("#") -> {
                    segments.add(resolveUrl(baseUrl, line))
                    segmentKeys.add(currentKey)
                }
            }
        }
        val estimatedBytes = if (knownBandwidthBps > 0L && totalDuration > 0.0) {
            ((knownBandwidthBps / 8.0) * totalDuration).toLong()
        } else {
            -1L
        }
        return HlsPlaylistProbe(
            isMaster = false,
            segmentUrls = segments,
            segmentKeys = segmentKeys,
            initMapUrl = initMapUrl,
            mediaSequence = mediaSequence,
            hasUnsupportedEncryption = hasUnsupported,
            unsupportedMethod = unsupportedMethod,
            totalDurationSec = totalDuration,
            estimatedSizeBytes = estimatedBytes,
            bandwidthBps = knownBandwidthBps
        )
    }

    private fun hlsProbeToStreams(
        rootUrl: String,
        title: String,
        referer: String,
        cookies: String,
        userAgent: String,
        probe: HlsPlaylistProbe?
    ): List<CapturedStream> {
        if (probe == null) {
            return listOf(
                CapturedStream(
                    url = rootUrl,
                    title = title,
                    pageUrl = referer.ifBlank { rootUrl },
                    mimeType = "application/vnd.apple.mpegurl",
                    formatLabel = "HLS",
                    qualityLabel = "Stream",
                    isHls = true,
                    referer = referer,
                    cookies = cookies,
                    userAgent = userAgent,
                    isProbing = false
                )
            )
        }
        if (probe.isMaster && probe.variants.isNotEmpty()) {
            val videoRows = probe.variants.map { v ->
                val label = when {
                    v.heightPx > 0 -> "${v.heightPx}p"
                    v.resolution.isNotBlank() -> v.resolution
                    v.bandwidthBps > 0 -> "${v.bandwidthBps / 1000} kbps"
                    else -> "HLS"
                }
                CapturedStream(
                    url = v.url,
                    title = title,
                    pageUrl = referer.ifBlank { rootUrl },
                    mimeType = "video/mp4",
                    formatLabel = "HLS",
                    qualityLabel = label,
                    resolution = v.resolution,
                    heightPx = v.heightPx,
                    sizeBytes = v.estimatedSizeBytes,
                    isEstimatedSize = v.estimatedSizeBytes > 0L,
                    isHls = true,
                    isHlsMaster = false,
                    referer = referer,
                    cookies = cookies,
                    userAgent = userAgent,
                    isProbing = false,
                    durationSec = v.totalDurationSec,
                    segmentCount = v.segmentCount,
                    availableSubtitles = probe.subtitles
                )
            }
            val subtitleRows = probe.subtitles.map { sub ->
                val isSrt = sub.mimeType.contains("subrip", true) || sub.url.contains(".srt", true)
                CapturedStream(
                    url = sub.url,
                    title = "$title (${sub.name})",
                    pageUrl = referer.ifBlank { rootUrl },
                    mimeType = sub.mimeType,
                    formatLabel = if (isSrt) "SRT" else "VTT",
                    qualityLabel = sub.name,
                    sizeBytes = sub.sizeBytes,
                    isHls = sub.isHls,
                    isSubtitle = true,
                    language = sub.language,
                    languageName = sub.name,
                    referer = referer,
                    cookies = cookies,
                    userAgent = userAgent,
                    isProbing = false,
                    durationSec = sub.durationSec,
                    segmentCount = sub.segmentCount
                )
            }
            return videoRows + subtitleRows
        }
        val height = SnifferJs.inferHeightFromUrl(rootUrl)
        return listOf(
            CapturedStream(
                url = rootUrl,
                title = title,
                pageUrl = referer.ifBlank { rootUrl },
                mimeType = "video/mp4",
                formatLabel = "HLS",
                qualityLabel = if (height > 0) "${height}p" else "Stream",
                heightPx = height,
                sizeBytes = probe.estimatedSizeBytes,
                isEstimatedSize = probe.estimatedSizeBytes > 0L,
                isHls = true,
                referer = referer,
                cookies = cookies,
                userAgent = userAgent,
                isProbing = false,
                durationSec = probe.totalDurationSec,
                segmentCount = probe.segmentUrls.size
            )
        )
    }

    fun dashProbeToStreams(
        rootUrl: String,
        title: String,
        referer: String,
        cookies: String,
        userAgent: String,
        probe: DashManifestProbe?
    ): List<CapturedStream> {
        if (probe == null || probe.representations.isEmpty()) {
            return listOf(
                CapturedStream(
                    url = rootUrl,
                    title = title,
                    pageUrl = referer.ifBlank { rootUrl },
                    mimeType = "application/dash+xml",
                    formatLabel = "DASH",
                    qualityLabel = if (probe?.isDrmProtected == true) "DRM" else "Stream",
                    isDash = true,
                    durationSec = probe?.totalDurationSec ?: 0.0,
                    referer = referer,
                    cookies = cookies,
                    userAgent = userAgent,
                    isProbing = false
                )
            )
        }
        return probe.representations.map { rep ->
            val qLabel = when {
                probe.isDrmProtected -> "DRM"
                rep.isAudio && rep.bandwidthBps > 0 -> "${rep.bandwidthBps / 1000} kbps"
                rep.isAudio -> "Audio"
                rep.height > 0 -> "${rep.height}p"
                rep.bandwidthBps > 0 -> "${rep.bandwidthBps / 1000} kbps"
                else -> "DASH"
            }
            val fmt = when {
                rep.isAudio -> "M4A"
                rep.isDirectBaseUrl -> rep.mimeType.substringAfter('/', "MP4").uppercase(Locale.US).take(4)
                else -> "DASH"
            }
            val exactRes = if (rep.width > 0 && rep.height > 0) "${rep.width}x${rep.height}" else ""
            CapturedStream(
                url = rep.url,
                title = title,
                pageUrl = referer.ifBlank { rootUrl },
                mimeType = rep.mimeType,
                formatLabel = fmt,
                qualityLabel = qLabel,
                resolution = exactRes,
                heightPx = rep.height,
                sizeBytes = rep.estimatedSizeBytes,
                isEstimatedSize = rep.estimatedSizeBytes > 0L,
                isDash = !rep.isDirectBaseUrl,
                isAudio = rep.isAudio,
                durationSec = probe.totalDurationSec,
                referer = referer,
                cookies = cookies,
                userAgent = userAgent,
                isProbing = false
            )
        }
    }

    /**
     * Converts WebVTT subtitle text (including concatenated HLS subtitle segments)
     * into clean, sequentially numbered SRT format compatible with VLC, MX Player, etc.
     */
    fun vttToSrt(rawVtt: String): String {
        val normalized = rawVtt
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .removePrefix("\uFEFF")
        val timeLineRegex = Regex("""(\d{1,2}:)?(\d{2}:\d{2})\.(\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}:\d{2})\.(\d{3}).*""")
        val blocks = normalized.split(Regex("""\n{2,}"""))
        val out = StringBuilder()
        var index = 1
        val seenCues = LinkedHashSet<String>()
        for (rawBlock in blocks) {
            val lines = rawBlock.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val first = lines.first().trim()
            if (first.startsWith("WEBVTT", true) ||
                first.startsWith("NOTE", true) ||
                first.startsWith("STYLE", true) ||
                first.startsWith("REGION", true) ||
                first.startsWith("X-TIMESTAMP-MAP", true)
            ) continue
            val timeIdx = lines.indexOfFirst { timeLineRegex.matches(it.trim()) }
            if (timeIdx < 0) continue
            val m = timeLineRegex.matchEntire(lines[timeIdx].trim()) ?: continue
            val startHr = m.groupValues[1].ifBlank { "00:" }.padStart(3, '0')
            val startTime = "$startHr${m.groupValues[2]},${m.groupValues[3]}"
            val endHr = m.groupValues[4].ifBlank { "00:" }.padStart(3, '0')
            val endTime = "$endHr${m.groupValues[5]},${m.groupValues[6]}"
            val textLines = lines.drop(timeIdx + 1)
                .map { it.replace(Regex("</?[^>]+>"), "").trim() }
                .filter { it.isNotBlank() }
            if (textLines.isEmpty()) continue
            val cueKey = "$startTime-->$endTime|${textLines.joinToString("\n")}"
            if (!seenCues.add(cueKey)) continue
            out.append(index++).append('\n')
            out.append(startTime).append(" --> ").append(endTime).append('\n')
            textLines.forEach { out.append(it).append('\n') }
            out.append('\n')
        }
        return if (out.isNotEmpty()) out.toString() else rawVtt
    }

    fun resolveUrl(baseUrl: String, relative: String): String {
        return try {
            URI(baseUrl).resolve(relative).toString()
        } catch (_: Exception) {
            relative
        }
    }

    fun Request.Builder.applyHeaders(
        referer: String = "",
        cookies: String = "",
        userAgent: String = ""
    ): Request.Builder {
        if (referer.isNotBlank()) header("Referer", referer)
        if (cookies.isNotBlank()) header("Cookie", cookies)
        if (userAgent.isNotBlank()) {
            header("User-Agent", userAgent)
        } else {
            header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36 Wolfy/0.5")
        }
        return this
    }
}
