package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.DownloadFilter
import com.example.data.DownloadItem
import com.example.data.DownloadStatus
import com.example.data.DownloadStatusFilter
import com.example.data.DownloadSubfolder
import com.example.data.DownloadType
import com.example.data.DownloadTypeFilter
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.InkSecondary
import java.util.Locale

enum class FileCategory {
    TORRENT, PDF, APK, VIDEO, MUSIC, IMAGE, ARCHIVE, DOC, OTHER
}

data class FileTypeVisual(
    val icon: ImageVector,
    val tint: Color,
    val badge: String,
    val category: FileCategory = FileCategory.OTHER
)

object FileTypeVisuals {

    private val VIDEO_EXTS = setOf("mp4", "m4v", "mkv", "webm", "mov", "avi", "flv", "3gp", "ts", "m3u8")
    private val AUDIO_EXTS = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav")
    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic")
    private val ARCHIVE_EXTS = setOf("zip", "rar", "7z", "tar", "gz", "bz2")
    private val DOC_EXTS = setOf("doc", "docx", "rtf", "odt", "txt", "md", "csv", "xls", "xlsx", "ppt", "pptx", "epub")

    private fun isHtmlMime(mime: String): Boolean {
        val clean = mime.substringBefore(';').trim().lowercase(Locale.US)
        return clean == "text/html" || clean == "application/xhtml+xml" || clean == "application/xhtml"
    }

    private fun classify(item: DownloadItem): FileCategory {
        if (item.type == DownloadType.TORRENT) return FileCategory.TORRENT
        val ext = item.fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = item.mimeType.lowercase(Locale.US)
        val html = isHtmlMime(mime)
        val isDocMime = (mime.startsWith("text/") && !html && mime != "text/javascript" && mime != "text/css") ||
            mime == "application/msword" ||
            mime.startsWith("application/vnd.openxmlformats-officedocument") ||
            mime == "application/epub+zip"

        return when {
            ext == "pdf" || mime == "application/pdf" -> FileCategory.PDF
            ext == "apk" || mime == "application/vnd.android.package-archive" -> FileCategory.APK
            item.type == DownloadType.HLS || item.type == DownloadType.DASH || item.type == DownloadType.MUXED ||
                ext in VIDEO_EXTS || mime.startsWith("video/") -> FileCategory.VIDEO
            ext in AUDIO_EXTS || mime.startsWith("audio/") -> FileCategory.MUSIC
            ext in IMAGE_EXTS || mime.startsWith("image/") -> FileCategory.IMAGE
            ext in ARCHIVE_EXTS || mime.contains("zip") || mime.contains("compressed") -> FileCategory.ARCHIVE
            ext in DOC_EXTS || isDocMime -> FileCategory.DOC
            item.subfolder == DownloadSubfolder.VIDEOS -> FileCategory.VIDEO
            item.subfolder == DownloadSubfolder.MUSIC -> FileCategory.MUSIC
            item.subfolder == DownloadSubfolder.IMAGES -> FileCategory.IMAGE
            item.subfolder == DownloadSubfolder.ARCHIVES -> FileCategory.ARCHIVE
            item.subfolder == DownloadSubfolder.APKS -> FileCategory.APK
            item.subfolder == DownloadSubfolder.DOCS && !html -> FileCategory.DOC
            else -> FileCategory.OTHER
        }
    }

    fun forItem(item: DownloadItem): FileTypeVisual {
        val ext = item.fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (classify(item)) {
            FileCategory.TORRENT ->
                FileTypeVisual(Icons.Rounded.SatelliteAlt, IncognitoAccent, "TORRENT", FileCategory.TORRENT)
            FileCategory.PDF ->
                FileTypeVisual(Icons.Rounded.PictureAsPdf, ErrorRed, "PDF", FileCategory.PDF)
            FileCategory.APK ->
                FileTypeVisual(Icons.Rounded.Android, EmeraldBright, "APK", FileCategory.APK)
            FileCategory.VIDEO ->
                FileTypeVisual(
                    Icons.Rounded.VideoFile,
                    EmeraldPrimary,
                    if (item.type == DownloadType.HLS) "HLS" else ext.uppercase(Locale.US).ifBlank { "VID" }.take(4),
                    FileCategory.VIDEO
                )
            FileCategory.MUSIC ->
                FileTypeVisual(Icons.Rounded.MusicNote, Color(0xFF38BDF8), ext.uppercase(Locale.US).ifBlank { "AUDIO" }.take(5), FileCategory.MUSIC)
            FileCategory.IMAGE ->
                FileTypeVisual(Icons.Rounded.Image, Color(0xFFF472B6), ext.uppercase(Locale.US).ifBlank { "IMG" }.take(4), FileCategory.IMAGE)
            FileCategory.ARCHIVE ->
                FileTypeVisual(Icons.Rounded.FolderZip, AmberWarning, ext.uppercase(Locale.US).ifBlank { "ZIP" }.take(4), FileCategory.ARCHIVE)
            FileCategory.DOC ->
                FileTypeVisual(
                    if (ext in setOf("txt", "md", "csv")) Icons.AutoMirrored.Rounded.Article else Icons.Rounded.Description,
                    CyanAccent,
                    ext.uppercase(Locale.US).ifBlank { "DOC" }.take(4),
                    FileCategory.DOC
                )
            FileCategory.OTHER ->
                FileTypeVisual(Icons.AutoMirrored.Rounded.InsertDriveFile, InkSecondary, ext.uppercase(Locale.US).ifBlank { "FILE" }.take(4), FileCategory.OTHER)
        }
    }

    fun matchesStatus(item: DownloadItem, statusFilter: DownloadStatusFilter): Boolean {
        return when (statusFilter) {
            DownloadStatusFilter.ALL -> true
            DownloadStatusFilter.ACTIVE ->
                item.isActive || item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED
            DownloadStatusFilter.COMPLETED ->
                item.status == DownloadStatus.COMPLETED
        }
    }

    fun matchesType(item: DownloadItem, typeFilter: DownloadTypeFilter): Boolean {
        if (typeFilter == DownloadTypeFilter.ALL) return true
        val cat = classify(item)
        return when (typeFilter) {
            DownloadTypeFilter.ALL -> true
            DownloadTypeFilter.VIDEOS -> cat == FileCategory.VIDEO
            DownloadTypeFilter.MUSIC -> cat == FileCategory.MUSIC
            DownloadTypeFilter.DOCS -> cat == FileCategory.PDF || cat == FileCategory.DOC
            DownloadTypeFilter.APKS -> cat == FileCategory.APK
            DownloadTypeFilter.TORRENTS -> cat == FileCategory.TORRENT
            DownloadTypeFilter.IMAGES -> cat == FileCategory.IMAGE
            DownloadTypeFilter.ARCHIVES -> cat == FileCategory.ARCHIVE
            DownloadTypeFilter.OTHERS -> cat == FileCategory.OTHER
        }
    }

    fun matchesFilter(item: DownloadItem, filter: DownloadFilter): Boolean {
        return when (filter) {
            DownloadFilter.ALL -> true
            DownloadFilter.ACTIVE -> matchesStatus(item, DownloadStatusFilter.ACTIVE)
            DownloadFilter.COMPLETED -> matchesStatus(item, DownloadStatusFilter.COMPLETED)
            DownloadFilter.VIDEOS -> matchesType(item, DownloadTypeFilter.VIDEOS)
            DownloadFilter.MUSIC -> matchesType(item, DownloadTypeFilter.MUSIC)
            DownloadFilter.DOCS -> matchesType(item, DownloadTypeFilter.DOCS)
            DownloadFilter.APKS -> matchesType(item, DownloadTypeFilter.APKS)
            DownloadFilter.TORRENTS -> matchesType(item, DownloadTypeFilter.TORRENTS)
            DownloadFilter.IMAGES -> matchesType(item, DownloadTypeFilter.IMAGES)
            DownloadFilter.ARCHIVES -> matchesType(item, DownloadTypeFilter.ARCHIVES)
            DownloadFilter.OTHERS -> matchesType(item, DownloadTypeFilter.OTHERS)
        }
    }
}
