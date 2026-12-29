package com.example.engine

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

object MediaMuxerHelper {
    private const val DEFAULT_BUFFER_SIZE = 1024 * 1024

    /**
     * Merges a separate video track and audio track into a single MP4 container using
     * Android's native MediaMuxer without any external FFmpeg binaries.
     */
    fun muxVideoAndAudio(
        videoFile: File,
        audioFile: File,
        outputFile: File,
        onProgress: (Float) -> Unit = {}
    ): Result<File> {
        var muxer: MediaMuxer? = null
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()

        return try {
            require(videoFile.exists() && videoFile.length() > 0L) { "Video track file is missing" }
            require(audioFile.exists() && audioFile.length() > 0L) { "Audio track file is missing" }

            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoTrackIndex = findTrackIndex(videoExtractor, "video/")
                ?: return Result.failure(IllegalStateException("No video track found"))
            val audioTrackIndex = findTrackIndex(audioExtractor, "audio/")
                ?: return Result.failure(IllegalStateException("No audio track found"))

            videoExtractor.selectTrack(videoTrackIndex)
            audioExtractor.selectTrack(audioTrackIndex)

            val videoFormat = videoExtractor.getTrackFormat(videoTrackIndex)
            val audioFormat = audioExtractor.getTrackFormat(audioTrackIndex)

            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outVideoTrack = muxer.addTrack(videoFormat)
            val outAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val bufferSize = maxOf(
                DEFAULT_BUFFER_SIZE,
                videoFormat.getIntegerOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, DEFAULT_BUFFER_SIZE),
                audioFormat.getIntegerOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, DEFAULT_BUFFER_SIZE)
            )
            val buffer = ByteBuffer.allocate(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            val videoDurationUs = videoFormat.getLongOrDefault(MediaFormat.KEY_DURATION, 1L).coerceAtLeast(1L)

            copySamples(videoExtractor, muxer, outVideoTrack, buffer, bufferInfo) { pts ->
                onProgress(((pts.toFloat() / videoDurationUs.toFloat()) * 0.7f).coerceIn(0f, 0.7f))
            }
            copySamples(audioExtractor, muxer, outAudioTrack, buffer, bufferInfo) { _ ->
                onProgress(0.85f)
            }

            muxer.stop()
            onProgress(1f)
            Result.success(outputFile)
        } catch (e: Exception) {
            runCatching { if (outputFile.exists()) outputFile.delete() }
            Result.failure(e)
        } finally {
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
            runCatching { muxer?.release() }
        }
    }

    private fun findTrackIndex(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(mimePrefix)) return i
        }
        return null
    }

    private fun copySamples(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        outputTrackIndex: Int,
        buffer: ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo,
        onPts: (Long) -> Unit
    ) {
        var lastPts = -1L
        while (true) {
            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break

            val sampleTime = extractor.sampleTime
            if (sampleTime >= 0L && sampleTime >= lastPts) {
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = sampleTime
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(outputTrackIndex, buffer, bufferInfo)
                lastPts = sampleTime
                onPts(sampleTime)
            }
            if (!extractor.advance()) break
        }
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int {
        return if (containsKey(key)) getInteger(key) else default
    }

    private fun MediaFormat.getLongOrDefault(key: String, default: Long): Long {
        return if (containsKey(key)) getLong(key) else default
    }
}
