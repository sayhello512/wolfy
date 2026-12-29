package com.example.engine

import android.util.Log
import com.example.data.CapturedStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class PlaylistEntry(
    val title: String,
    val url: String,
    val durationSec: Long = 0L
)

data class PlaylistExtractResult(
    val title: String,
    val entries: List<PlaylistEntry>
)

/**
 * Fast pure-JVM YouTube extractor powered by NewPipeExtractor.
 * - Pre-warmed at app launch (zero first-share lag)
 * - 5-minute in-memory URL cache (0 ms re-share)
 * - Direct bitrate/contentLength size estimation (zero extra HEAD/Range HTTP requests)
 */
object NewPipeEngine {
    private const val TAG = "WolfyNewPipe"
    private const val CACHE_TTL_MS = 5 * 60 * 1000L
    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"

    @Volatile
    private var initialized = false

    private data class CacheEntry<T>(val value: T, val storedAtMs: Long)
    private val streamCache = ConcurrentHashMap<String, CacheEntry<List<CapturedStream>>>()
    private val playlistCache = ConcurrentHashMap<String, CacheEntry<PlaylistExtractResult>>()

    fun warmUp(baseClient: OkHttpClient) {
        runCatching { ensureInit(baseClient) }
    }

    private fun ensureInit(baseClient: OkHttpClient) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val client = baseClient.newBuilder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .followRedirects(true)
                .build()
            NewPipe.init(OkHttpNewPipeDownloader(client))
            initialized = true
        }
    }

    fun isPlaylistUrl(url: String): Boolean {
        val lower = url.trim().lowercase(Locale.US)
        return lower.contains("youtube.com/playlist") && lower.contains("list=")
    }

    suspend fun extractPlaylist(baseClient: OkHttpClient, url: String): PlaylistExtractResult? =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            playlistCache[url]?.let { cached ->
                if (now - cached.storedAtMs < CACHE_TTL_MS) return@withContext cached.value
                playlistCache.remove(url)
            }
            runCatching {
                ensureInit(baseClient)
                val info = PlaylistInfo.getInfo(ServiceList.YouTube, url)
                val title = info.name?.takeIf { it.isNotBlank() } ?: "YouTube Playlist"
                val entries = info.relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .filter { it.url.startsWith("http") }
                    .map { item ->
                        PlaylistEntry(
                            title = item.name?.takeIf { it.isNotBlank() } ?: "Video",
                            url = item.url,
                            durationSec = item.duration.coerceAtLeast(0L)
                        )
                    }
                if (entries.isEmpty()) null
                else PlaylistExtractResult(title, entries).also {
                    playlistCache[url] = CacheEntry(it, System.currentTimeMillis())
                }
            }.onFailure { e ->
                Log.w(TAG, "NewPipe playlist extraction failed: ${e.message}")
            }.getOrNull()
        }

    suspend fun extractStreams(
        baseClient: OkHttpClient,
        url: String,
        forceRefresh: Boolean = false
    ): List<CapturedStream> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            if (forceRefresh) {
                streamCache.remove(url)
            } else {
                streamCache[url]?.let { cached ->
                    if (now - cached.storedAtMs < CACHE_TTL_MS) return@withContext cached.value
                    streamCache.remove(url)
                }
            }
            runCatching {
                ensureInit(baseClient)
                val info = StreamInfo.getInfo(ServiceList.YouTube, url)
                val title = info.name?.takeIf { it.isNotBlank() } ?: "YouTube_Video"
                val durationSec = info.duration.toDouble().coerceAtLeast(0.0)
                val streams = mutableListOf<CapturedStream>()

                // Best audio track for muxing with adaptive HD video-only streams
                val bestAudio = info.audioStreams
                    .filter { it.content.startsWith("http") && it.format?.suffix == "m4a" }
                    .maxByOrNull { it.averageBitrate }
                    ?: info.audioStreams.filter { it.content.startsWith("http") }.maxByOrNull { it.averageBitrate }

                val audioSizeEst = bestAudio?.let { estimateSizeBytes(it.itagItem?.contentLength ?: -1L, it.averageBitrate.toLong(), durationSec) } ?: -1L

                // Progressive MP4 streams (video+audio already combined — fastest direct download!)
                val progressive = info.videoStreams
                    .filter { it.content.startsWith("http") && it.format?.suffix == "mp4" }
                    .sortedByDescending { it.height }

                // Adaptive HD video-only MP4 streams (1080p, 1440p, 2160p — muxed via Wolfy MediaMuxer)
                val adaptive = info.videoOnlyStreams
                    .filter { it.content.startsWith("http") && it.format?.suffix == "mp4" && it.height > 0 }
                    .sortedByDescending { it.height }

                val seenHeights = mutableSetOf<Int>()

                for (vs in progressive) {
                    val h = vs.height.takeIf { it > 0 } ?: continue
                    if (!seenHeights.add(h)) continue
                    val res = if (vs.width > 0) "${vs.width}x$h" else "${h}p"
                    val vSize = estimateSizeBytes(vs.itagItem?.contentLength ?: -1L, vs.bitrate.toLong(), durationSec)
                    streams.add(
                        CapturedStream(
                            url = vs.content,
                            title = title,
                            pageUrl = url,
                            mimeType = "video/mp4",
                            formatLabel = "MP4",
                            qualityLabel = "${h}p",
                            resolution = res,
                            heightPx = h,
                            sizeBytes = vSize,
                            isEstimatedSize = vSize > 0L,
                            durationSec = durationSec,
                            isProbing = false,
                            referer = "https://www.youtube.com/"
                        )
                    )
                }

                if (bestAudio != null) {
                    for (vs in adaptive) {
                        val h = vs.height
                        if (h <= 0 || !seenHeights.add(h)) continue
                        if (streams.size >= 6) break
                        val res = if (vs.width > 0) "${vs.width}x$h" else "${h}p"
                        val vSize = estimateSizeBytes(vs.itagItem?.contentLength ?: -1L, vs.bitrate.toLong(), durationSec)
                        val totalEst = when {
                            vSize > 0L && audioSizeEst > 0L -> vSize + audioSizeEst
                            vSize > 0L -> vSize
                            else -> -1L
                        }
                        streams.add(
                            CapturedStream(
                                url = vs.content,
                                title = title,
                                pageUrl = url,
                                mimeType = "video/mp4",
                                formatLabel = "MP4",
                                qualityLabel = "${h}p",
                                resolution = res,
                                heightPx = h,
                                sizeBytes = totalEst,
                                isEstimatedSize = totalEst > 0L,
                                durationSec = durationSec,
                                isProbing = false,
                                audioTrackUrl = bestAudio.content,
                                referer = "https://www.youtube.com/"
                            )
                        )
                    }
                }

                if (bestAudio != null) {
                    val kbps = bestAudio.averageBitrate.takeIf { it > 0 }
                    streams.add(
                        CapturedStream(
                            url = bestAudio.content,
                            title = title,
                            pageUrl = url,
                            mimeType = "audio/mp4",
                            formatLabel = "M4A",
                            qualityLabel = if (kbps != null) "${kbps}k" else "Audio",
                            sizeBytes = audioSizeEst,
                            isEstimatedSize = audioSizeEst > 0L,
                            durationSec = durationSec,
                            isAudio = true,
                            isProbing = false,
                            referer = "https://www.youtube.com/"
                        )
                    )
                }

                val sorted = streams.sortedWith(
                    compareBy<CapturedStream> { it.isAudio }.thenByDescending { it.heightPx }
                )
                if (sorted.isNotEmpty()) {
                    streamCache[url] = CacheEntry(sorted, System.currentTimeMillis())
                }
                sorted
            }.onFailure { e ->
                Log.w(TAG, "NewPipe extraction failed (will fall back to yt-dlp): ${e.message}")
            }.getOrDefault(emptyList())
        }

    private fun estimateSizeBytes(contentLength: Long, bitrateBps: Long, durationSec: Double): Long {
        if (contentLength > 0L) return contentLength
        if (bitrateBps > 0L && durationSec > 0.0) {
            val bps = if (bitrateBps < 2_000L) bitrateBps * 1_000L else bitrateBps
            return ((bps / 8.0) * durationSec).toLong()
        }
        return -1L
    }

    private class OkHttpNewPipeDownloader(
        private val client: OkHttpClient
    ) : Downloader() {
        @Throws(IOException::class, ReCaptchaException::class)
        override fun execute(request: Request): Response {
            val httpMethod = request.httpMethod()
            val url = request.url()
            val headers = request.headers()
            val dataToSend = request.dataToSend()

            val body = dataToSend?.toRequestBody(null)
                ?: if (httpMethod == "POST") ByteArray(0).toRequestBody("application/octet-stream".toMediaTypeOrNull()) else null

            val builder = okhttp3.Request.Builder()
                .method(httpMethod, body)
                .url(url)
                .header("User-Agent", USER_AGENT)

            for ((headerName, headerValues) in headers) {
                if (headerValues.size > 1) {
                    builder.removeHeader(headerName)
                    for (v in headerValues) builder.addHeader(headerName, v)
                } else if (headerValues.size == 1) {
                    builder.header(headerName, headerValues[0])
                }
            }

            client.newCall(builder.build()).execute().use { resp ->
                if (resp.code == 429) {
                    throw ReCaptchaException("reCaptcha Challenge requested", url)
                }
                val responseBody = resp.body?.string().orEmpty()
                val latestUrl = resp.request.url.toString()
                return Response(
                    resp.code,
                    resp.message,
                    resp.headers.toMultimap(),
                    responseBody,
                    latestUrl
                )
            }
        }
    }
}
