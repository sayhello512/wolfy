package com.example.engine

import android.net.Uri
import com.example.data.TorrentFileEntry
import com.example.data.TorrentMetadata
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

/**
 * Pure-Kotlin magnet URI & .torrent Bencode metadata parser.
 * Parses authentic info-hashes, trackers, piece sizes, and file trees without native binaries.
 */
object TorrentManager {

    fun isMagnetUri(raw: String): Boolean = raw.trim().startsWith("magnet:?", ignoreCase = true)

    fun parseMagnetUri(magnetUri: String): Result<TorrentMetadata> {
        val trimmed = magnetUri.trim()
        if (!isMagnetUri(trimmed)) {
            return Result.failure(IllegalArgumentException("Not a valid magnet link"))
        }
        return runCatching {
            val query = trimmed.substringAfter('?', "")
            val params = mutableMapOf<String, MutableList<String>>()
            query.split('&').forEach { pair ->
                if (pair.isBlank()) return@forEach
                val eq = pair.indexOf('=')
                if (eq <= 0) return@forEach
                val key = pair.substring(0, eq).trim().lowercase(Locale.US)
                val rawVal = pair.substring(eq + 1)
                val decoded = runCatching {
                    java.net.URLDecoder.decode(rawVal, "UTF-8")
                }.getOrDefault(rawVal)
                params.getOrPut(key) { mutableListOf() }.add(decoded)
            }

            val xtValues = params["xt"].orEmpty()
            val btih = xtValues
                .firstOrNull { it.startsWith("urn:btih:", ignoreCase = true) }
                ?.substringAfter("urn:btih:")
                ?.uppercase(Locale.US)
                ?: throw IllegalArgumentException("Magnet link missing btih info-hash")

            val displayName = params["dn"]
                ?.firstOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "torrent_${btih.take(10)}"

            val trackers = params["tr"]
                .orEmpty()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            val exactLength = params["xl"]?.firstOrNull()?.toLongOrNull() ?: 0L

            TorrentMetadata(
                infoHash = btih,
                name = displayName,
                totalBytes = exactLength,
                trackers = trackers,
                files = if (exactLength > 0L) {
                    listOf(TorrentFileEntry(displayName, exactLength))
                } else emptyList(),
                magnetUri = trimmed
            )
        }
    }

    fun parseTorrentBytes(bytes: ByteArray): Result<TorrentMetadata> {
        return runCatching {
            val parser = BencodeParser(bytes)
            val root = parser.parse() as? Map<*, *>
                ?: throw IllegalArgumentException("Invalid .torrent root dictionary")

            val infoBytes = parser.rawSliceForKey("info")
                ?: throw IllegalArgumentException("Missing info dictionary in .torrent file")
            val infoHash = sha1Hex(infoBytes).uppercase(Locale.US)

            val info = root["info"] as? Map<*, *>
                ?: throw IllegalArgumentException("Malformed info dictionary")

            val name = decodeString(info["name"]) ?: "torrent_${infoHash.take(10)}"
            val pieceLength = (info["piece length"] as? Long) ?: 0L
            val comment = decodeString(root["comment"]).orEmpty()
            val createdBy = decodeString(root["created by"]).orEmpty()

            val trackers = mutableListOf<String>()
            decodeString(root["announce"])?.takeIf { it.isNotBlank() }?.let { trackers.add(it) }
            val announceList = root["announce-list"] as? List<*>
            announceList?.forEach { tier ->
                (tier as? List<*>)?.forEach { item ->
                    decodeString(item)?.takeIf { it.isNotBlank() && it !in trackers }?.let { trackers.add(it) }
                }
            }

            val files = mutableListOf<TorrentFileEntry>()
            val multiFiles = info["files"] as? List<*>
            val totalBytes: Long
            if (multiFiles != null) {
                var sum = 0L
                for (entry in multiFiles) {
                    val map = entry as? Map<*, *> ?: continue
                    val len = (map["length"] as? Long) ?: 0L
                    sum += len
                    val pathParts = (map["path"] as? List<*>)
                        ?.mapNotNull { decodeString(it) }
                        ?.joinToString("/")
                        .orEmpty()
                        .ifBlank { "file" }
                    files.add(TorrentFileEntry(pathParts, len))
                }
                totalBytes = sum
            } else {
                val len = (info["length"] as? Long) ?: 0L
                totalBytes = len
                files.add(TorrentFileEntry(name, len))
            }

            val magnet = buildString {
                append("magnet:?xt=urn:btih:")
                append(infoHash)
                append("&dn=")
                append(Uri.encode(name))
                trackers.take(10).forEach { tr ->
                    append("&tr=")
                    append(Uri.encode(tr))
                }
            }

            TorrentMetadata(
                infoHash = infoHash,
                name = name,
                totalBytes = totalBytes,
                pieceLength = pieceLength,
                comment = comment,
                createdBy = createdBy,
                trackers = trackers,
                files = files,
                magnetUri = magnet
            )
        }
    }

    private fun decodeString(value: Any?): String? {
        return when (value) {
            is ByteArray -> String(value, StandardCharsets.UTF_8)
            is String -> value
            else -> null
        }
    }

    private fun sha1Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(data)
        return buildString(digest.size * 2) {
            for (b in digest) {
                append(String.format(Locale.US, "%02x", b))
            }
        }
    }

    private class BencodeParser(private val data: ByteArray) {
        private var pos = 0
        private val rawSlices = mutableMapOf<String, ByteArray>()

        fun rawSliceForKey(key: String): ByteArray? = rawSlices[key]

        fun parse(captureDepth: Int = 0): Any {
            if (pos >= data.size) throw IllegalArgumentException("Unexpected end of bencode data")
            return when (data[pos].toInt().toChar()) {
                'i' -> parseInt()
                'l' -> parseList(captureDepth)
                'd' -> parseDict(captureDepth)
                in '0'..'9' -> parseByteString()
                else -> throw IllegalArgumentException("Invalid bencode token at $pos")
            }
        }

        private fun parseInt(): Long {
            pos++ // skip 'i'
            val end = indexOf('e'.code.toByte())
            val numStr = String(data, pos, end - pos, StandardCharsets.US_ASCII)
            pos = end + 1
            return numStr.toLong()
        }

        private fun parseByteString(): ByteArray {
            val colon = indexOf(':'.code.toByte())
            val length = String(data, pos, colon - pos, StandardCharsets.US_ASCII).toInt()
            require(length >= 0 && colon + 1 + length <= data.size) { "Invalid bencode string length" }
            val start = colon + 1
            val out = data.copyOfRange(start, start + length)
            pos = start + length
            return out
        }

        private fun parseList(depth: Int): List<Any> {
            pos++ // skip 'l'
            val list = mutableListOf<Any>()
            while (pos < data.size && data[pos] != 'e'.code.toByte()) {
                list.add(parse(depth + 1))
            }
            if (pos >= data.size) throw IllegalArgumentException("Unterminated bencode list")
            pos++ // skip 'e'
            return list
        }

        private fun parseDict(depth: Int): Map<String, Any> {
            pos++ // skip 'd'
            val map = linkedMapOf<String, Any>()
            while (pos < data.size && data[pos] != 'e'.code.toByte()) {
                val key = String(parseByteString(), StandardCharsets.UTF_8)
                val valueStart = pos
                val value = parse(depth + 1)
                val valueEnd = pos
                if (depth == 0 && key == "info") {
                    rawSlices["info"] = data.copyOfRange(valueStart, valueEnd)
                }
                map[key] = value
            }
            if (pos >= data.size) throw IllegalArgumentException("Unterminated bencode dictionary")
            pos++ // skip 'e'
            return map
        }

        private fun indexOf(target: Byte): Int {
            var i = pos
            while (i < data.size) {
                if (data[i] == target) return i
                i++
            }
            throw IllegalArgumentException("Missing bencode delimiter")
        }
    }
}
