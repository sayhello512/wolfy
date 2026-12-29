package com.example.engine

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.libtorrent4j.SessionManager
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentHandle
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class TorrentProgressSnapshot(
    val name: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val downloadRateBytesPerSec: Long,
    val numPeers: Int,
    val numSeeds: Int,
    val hasMetadata: Boolean
)

/**
 * Real in-app BitTorrent engine powered by libtorrent4j (C++ libtorrent 2.x, arm64-v8a).
 * Lazy-started only when a torrent/magnet download is actually queued so idle RAM stays low.
 */
object LibTorrentEngine {
    private const val TAG = "WolfyTorrent"

    @Volatile
    private var session: SessionManager? = null
    private val initLock = Any()

    // Maps Wolfy download item ID -> torrent SHA-1 info-hash hex (uppercase)
    private val activeHashes = ConcurrentHashMap<String, String>()

    private fun ensureSession(): SessionManager {
        session?.let {
            if (!it.isRunning) it.start()
            return it
        }
        synchronized(initLock) {
            session?.let {
                if (!it.isRunning) it.start()
                return it
            }
            val sm = SessionManager()
            sm.start()
            session = sm
            Log.i(TAG, "libtorrent4j SessionManager started")
            return sm
        }
    }

    private fun findHandle(sm: SessionManager, hashHex: String): TorrentHandle? {
        if (hashHex.isBlank()) return null
        return runCatching {
            val sha = Sha1Hash.parseHex(hashHex)
            val handle = sm.find(sha)
            if (handle != null && handle.isValid) handle else null
        }.getOrNull()
    }

    fun pause(itemId: String) {
        val hash = activeHashes[itemId] ?: return
        val sm = session ?: return
        runCatching {
            findHandle(sm, hash)?.pause()
        }
    }

    fun remove(itemId: String, deleteFiles: Boolean = false) {
        val hash = activeHashes.remove(itemId) ?: return
        val sm = session ?: return
        runCatching {
            val handle = findHandle(sm, hash) ?: return@runCatching
            sm.remove(handle)
        }
    }

    suspend fun download(
        itemId: String,
        magnetUri: String,
        expectedHashHex: String,
        saveDir: File,
        onProgress: (TorrentProgressSnapshot) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            saveDir.mkdirs()
            val sm = ensureSession()
            val normalizedHash = expectedHashHex.trim().uppercase()
            var handle = findHandle(sm, normalizedHash)
            if (handle == null) {
                val params = org.libtorrent4j.AddTorrentParams.parseMagnetUri(magnetUri)
                params.savePath = saveDir.absolutePath
                sm.swig().async_add_torrent(params.swig())
                // Wait briefly for libtorrent to register the handle
                var waited = 0
                while (handle == null && waited < 40 && currentCoroutineContext().isActive) {
                    delay(250L)
                    waited++
                    handle = findHandle(sm, normalizedHash)
                }
            } else {
                handle.resume()
            }

            val activeHandle = handle ?: error("Failed to register magnet in libtorrent4j")
            activeHashes[itemId] = activeHandle.infoHash().toHex().uppercase()

            try {
                while (currentCoroutineContext().isActive) {
                    if (!activeHandle.isValid) {
                        throw CancellationException("Torrent handle removed")
                    }
                    val st = activeHandle.status()
                    val name = st.name()?.takeIf { it.isNotBlank() } ?: ""
                    val done = st.totalDone().coerceAtLeast(0L)
                    val wanted = st.totalWanted().coerceAtLeast(0L)
                    val rate = st.downloadRate().toLong().coerceAtLeast(0L)
                    val peers = st.numPeers()
                    val seeds = st.numSeeds()
                    val hasMeta = st.hasMetadata()

                    onProgress(
                        TorrentProgressSnapshot(
                            name = name,
                            downloadedBytes = done,
                            totalBytes = wanted,
                            downloadRateBytesPerSec = rate,
                            numPeers = peers,
                            numSeeds = seeds,
                            hasMetadata = hasMeta
                        )
                    )

                    if (hasMeta && (st.isFinished || st.isSeeding)) {
                        // Stop seeding immediately to conserve battery & mobile data
                        runCatching { activeHandle.pause() }
                        val savedTarget = if (name.isNotBlank()) File(saveDir, name) else saveDir
                        return@runCatching savedTarget
                    }
                    delay(900L)
                }
                throw CancellationException("Paused")
            } catch (ce: CancellationException) {
                runCatching { activeHandle.pause() }
                throw ce
            }
        }
    }
}
