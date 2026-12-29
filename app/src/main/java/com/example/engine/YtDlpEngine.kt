package com.example.engine

import android.content.Context
import android.util.Log
import com.example.data.CapturedStream
import com.example.data.FormatUtils
import com.example.data.SubtitleTrack
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * SnapTube-style runtime extractor & FFmpeg muxing engine powered by youtubedl-android (yt-dlp).
 * Handles YouTube videos/Shorts/playlists, Dailymotion, Facebook, TikTok, Vimeo, Instagram, etc.
 * Supports runtime yt-dlp updates without reinstalling the app.
 */
object YtDlpEngine {
    private const val TAG = "WolfyYtDlp"
    private val initMutex = Mutex()

    @Volatile
    private var initialized = false

    suspend fun ensureInitialized(context: Context): Boolean = withContext(Dispatchers.IO) {
        if (initialized) return@withContext true
        initMutex.withLock {
            if (initialized) return@withLock true
            val ok = runCatching {
                val appCtx = context.applicationContext
                YoutubeDL.getInstance().init(appCtx)
                FFmpeg.getInstance().init(appCtx)
                true
            }.onFailure { e ->
                Log.e(TAG, "Failed to initialize yt-dlp/FFmpeg", e)
            }.getOrDefault(false)
            initialized = ok
            ok
        }
    }

    suspend fun updateExtractor(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            check(ensureInitialized(context)) { "yt-dlp engine not initialized" }
            val status = YoutubeDL.getInstance().updateYoutubeDL(context.applicationContext, YoutubeDL.UpdateChannel._STABLE)
            val version = runCatching { YoutubeDL.getInstance().version(context.applicationContext) }.getOrNull().orEmpty()
            when (status) {
                YoutubeDL.UpdateStatus.DONE -> "Updated yt-dlp to $version"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp is already up to date ($version)"
                else -> "yt-dlp status: $status"
            }
        }
    }

    suspend fun extractStreams(context: Context, url: String): List<CapturedStream> = withContext(Dispatchers.IO) {
        if (!ensureInitialized(context)) return@withContext emptyList()
        runCatching {
            val request = YoutubeDLRequest(url).apply {
                addOption("--no-check-certificates")
                addOption("--no-warnings")
                addOption("--no-check-formats")
                addOption("--skip-download")
                if (isLikelyPlaylist(url)) {
                    addOption("--flat-playlist")
                } else {
                    addOption("--no-playlist")
                }
            }
            val info = YoutubeDL.getInstance().getInfo(request)
            val title = info.title?.takeIf { it.isNotBlank() } ?: FormatUtils.extractHost(url).ifBlank { "video" }
            val durationSec = info.duration.toDouble().coerceAtLeast(0.0)
            val formats = info.formats.orEmpty()

            val videoHeights = listOf(2160, 1440, 1080, 720, 480, 360, 240)
            val streams = mutableListOf<CapturedStream>()

            val discoveredHeights = formats
                .filter { (it.vcodec ?: "none") != "none" && it.height > 0 }
                .map { it.height }
                .distinct()
                .sortedDescending()

            val heightsToOffer = discoveredHeights.ifEmpty { emptyList() }
                .filter { h -> h in videoHeights || discoveredHeights.size <= 6 }
                .take(6)

            for (h in heightsToOffer) {
                val matchingVideo = formats
                    .filter { (it.vcodec ?: "none") != "none" && it.height == h }
                    .maxByOrNull { it.fileSize.coerceAtLeast(it.fileSizeApproximate) }
                val bestAudio = formats
                    .filter { (it.vcodec ?: "none") == "none" && (it.acodec ?: "none") != "none" }
                    .maxByOrNull { it.fileSize.coerceAtLeast(it.fileSizeApproximate) }

                val videoSize = matchingVideo?.fileSize?.takeIf { it > 0L }
                    ?: matchingVideo?.fileSizeApproximate?.takeIf { it > 0L } ?: -1L
                val needsAudio = matchingVideo != null && (matchingVideo.acodec ?: "none") == "none"
                val audioSize = if (needsAudio) {
                    bestAudio?.fileSize?.takeIf { it > 0L }
                        ?: bestAudio?.fileSizeApproximate?.takeIf { it > 0L } ?: 0L
                } else 0L
                val totalEst = if (videoSize > 0L) videoSize + audioSize else -1L
                val w = matchingVideo?.width ?: 0
                val res = if (w > 0) "${w}x$h" else "${h}p"
                val formatId = "bestvideo[height<=$h][ext=mp4]+bestaudio[ext=m4a]/best[height<=$h][ext=mp4]/best[height<=$h]"

                streams.add(
                    CapturedStream(
                        url = url,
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
                        isYtDlp = true,
                        ytDlpFormatId = formatId
                    )
                )
            }

            // Always offer a Best Audio (M4A/MP3) option if audio exists
            val bestAudio = formats
                .filter { (it.vcodec ?: "none") == "none" && (it.acodec ?: "none") != "none" }
                .maxByOrNull { it.fileSize.coerceAtLeast(it.fileSizeApproximate) }
            if (bestAudio != null) {
                val aSize = bestAudio.fileSize.takeIf { it > 0L }
                    ?: bestAudio.fileSizeApproximate.takeIf { it > 0L } ?: -1L
                streams.add(
                    CapturedStream(
                        url = url,
                        title = title,
                        pageUrl = url,
                        mimeType = "audio/mp4",
                        formatLabel = "M4A",
                        qualityLabel = "Audio",
                        sizeBytes = aSize,
                        isEstimatedSize = aSize > 0L,
                        isAudio = true,
                        durationSec = durationSec,
                        isProbing = false,
                        isYtDlp = true,
                        ytDlpFormatId = "bestaudio[ext=m4a]/bestaudio"
                    )
                )
            }

            // Fallback generic Best format if site didn't expose height metadata
            if (streams.isEmpty()) {
                streams.add(
                    CapturedStream(
                        url = url,
                        title = title,
                        pageUrl = url,
                        mimeType = "video/mp4",
                        formatLabel = "MP4",
                        qualityLabel = "Best",
                        durationSec = durationSec,
                        isProbing = false,
                        isYtDlp = true,
                        ytDlpFormatId = "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best"
                    )
                )
            }

            streams
        }.onFailure { e ->
            Log.e(TAG, "extractStreams failed for $url", e)
        }.getOrDefault(emptyList())
    }

    suspend fun download(
        context: Context,
        processId: String,
        url: String,
        formatId: String,
        outputDir: File,
        desiredFileName: String,
        isAudio: Boolean = false,
        onProgress: (percent: Float, etaSeconds: Long, line: String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            check(ensureInitialized(context)) { "yt-dlp engine failed to initialize" }
            outputDir.mkdirs()

            val baseName = FormatUtils.sanitizeFileName(desiredFileName, "")
                .substringBeforeLast('.')
                .ifBlank { "wolfy_video_${System.currentTimeMillis() / 1000}" }
            val ext = if (isAudio) "m4a" else "mp4"
            val outputTemplate = File(outputDir, "$baseName.%(ext)s").absolutePath

            val request = YoutubeDLRequest(url).apply {
                addOption("--no-check-certificates")
                addOption("--no-warnings")
                addOption("--no-mtime")
                addOption("--no-playlist")
                addOption("--concurrent-fragments", "4")
                addOption("--retries", "3")
                addOption("--fragment-retries", "3")
                if (url.contains("youtube.com", true) || url.contains("youtu.be", true)) {
                    addOption("--extractor-args", "youtube:player_client=android,ios,web")
                }
                addOption("-f", formatId.ifBlank {
                    if (isAudio) "bestaudio[ext=m4a]/bestaudio"
                    else "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best"
                })
                if (!isAudio) {
                    addOption("--merge-output-format", "mp4")
                }
                addOption("-o", outputTemplate)
            }

            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                onProgress(progress.coerceIn(0f, 100f), etaInSeconds, line.orEmpty())
            }

            // Locate the produced file (prefer exact baseName.ext, else newest file in outputDir)
            val exact = File(outputDir, "$baseName.$ext")
            if (exact.exists() && exact.length() > 0L) return@runCatching exact
            val newest = outputDir.listFiles()
                ?.filter { it.isFile && it.length() > 0L && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }
                ?.maxByOrNull { it.lastModified() }
            newest ?: error("yt-dlp finished but output file was not found")
        }
    }

    fun cancel(processId: String) {
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }
    }

    fun isLikelyPlaylist(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return lower.contains("list=") && (lower.contains("youtube.com/") || lower.contains("youtu.be/"))
    }
}
