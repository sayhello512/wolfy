package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.currentWolfyPalette

private val OutlineColor: Color
    get() = if (currentWolfyPalette().isLight) Color(0xFF2D3142) else Color(0xFFE2E8F0)

@Composable
fun IllustratedFileIcon(
    category: FileCategory,
    badgeLabel: String = "",
    isFolder: Boolean = false,
    isFailed: Boolean = false,
    size: Dp = 44.dp
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = this.size.minDimension
            val stroke = Stroke(width = s * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when {
                isFolder -> drawPlaylistFolder(s, stroke)
                category == FileCategory.VIDEO -> drawClapperboard(s, stroke)
                category == FileCategory.MUSIC -> drawMusicNotes(s, stroke)
                category == FileCategory.PDF -> drawDocSheet(s, stroke, Color(0xFFFDE68A), Color(0xFF60A5FA))
                category == FileCategory.DOC -> drawDocSheet(s, stroke, Color(0xFFE0F2FE), Color(0xFF38BDF8))
                category == FileCategory.APK -> drawAndroidBot(s, stroke)
                category == FileCategory.TORRENT -> drawTorrentMagnet(s, stroke)
                category == FileCategory.IMAGE -> drawImageFrame(s, stroke)
                category == FileCategory.ARCHIVE -> drawZipFolder(s, stroke)
                else -> drawGenericFile(s, stroke)
            }
        }

        // Small crisp badge label for PDF/DOC cards
        if (!isFolder && (category == FileCategory.PDF || category == FileCategory.DOC)) {
            val tag = if (category == FileCategory.PDF) "PDF" else badgeLabel.ifBlank { "DOC" }.take(4)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-2).dp, y = (-7).dp)
                    .clip(CircleShape)
                    .background(if (category == FileCategory.PDF) Color(0xFF60A5FA) else Color(0xFF38BDF8))
                    .border(1.dp, OutlineColor, CircleShape)
            ) {
                Text(
                    text = " $tag ",
                    color = Color.White,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 9.sp
                )
            }
        }

        // Small red indicator dot on failed downloads
        if (isFailed) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 1.dp, y = (-1).dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "!",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 9.sp
                )
            }
        }
    }
}

private fun DrawScope.drawClapperboard(s: Float, stroke: Stroke) {
    val left = s * 0.12f
    val right = s * 0.88f
    val w = right - left
    // Body
    drawRoundRect(
        color = Color(0xFFFCA5A5),
        topLeft = Offset(left, s * 0.34f),
        size = Size(w, s * 0.50f),
        cornerRadius = CornerRadius(s * 0.08f, s * 0.08f)
    )
    drawRoundRect(
        color = OutlineColor,
        topLeft = Offset(left, s * 0.34f),
        size = Size(w, s * 0.50f),
        cornerRadius = CornerRadius(s * 0.08f, s * 0.08f),
        style = stroke
    )
    // Clapper top bar
    val topPath = Path().apply {
        moveTo(left, s * 0.34f)
        lineTo(left - s * 0.02f, s * 0.21f)
        lineTo(right - s * 0.04f, s * 0.14f)
        lineTo(right - s * 0.01f, s * 0.28f)
        close()
    }
    drawPath(topPath, color = Color(0xFFFECACA))
    drawLine(OutlineColor, Offset(left + w * 0.25f, s * 0.31f), Offset(left + w * 0.17f, s * 0.19f), strokeWidth = stroke.width * 1.1f)
    drawLine(OutlineColor, Offset(left + w * 0.52f, s * 0.28f), Offset(left + w * 0.44f, s * 0.17f), strokeWidth = stroke.width * 1.1f)
    drawLine(OutlineColor, Offset(left + w * 0.78f, s * 0.26f), Offset(left + w * 0.70f, s * 0.15f), strokeWidth = stroke.width * 1.1f)
    drawPath(topPath, color = OutlineColor, style = stroke)

    // White play triangle
    val play = Path().apply {
        moveTo(s * 0.44f, s * 0.49f)
        lineTo(s * 0.44f, s * 0.71f)
        lineTo(s * 0.62f, s * 0.60f)
        close()
    }
    drawPath(play, color = Color.White)
    drawPath(play, color = OutlineColor, style = stroke)
}

private fun DrawScope.drawMusicNotes(s: Float, stroke: Stroke) {
    val fill = Color(0xFFC084FC)
    // Soundwave arcs
    drawArc(
        color = Color(0xFFE9D5FF),
        startAngle = 150f,
        sweepAngle = 60f,
        useCenter = false,
        topLeft = Offset(s * 0.06f, s * 0.26f),
        size = Size(s * 0.26f, s * 0.36f),
        style = Stroke(width = stroke.width * 0.9f, cap = StrokeCap.Round)
    )
    drawArc(
        color = Color(0xFFE9D5FF),
        startAngle = -30f,
        sweepAngle = 60f,
        useCenter = false,
        topLeft = Offset(s * 0.68f, s * 0.26f),
        size = Size(s * 0.26f, s * 0.36f),
        style = Stroke(width = stroke.width * 0.9f, cap = StrokeCap.Round)
    )
    // Stems & beam
    drawLine(OutlineColor, Offset(s * 0.38f, s * 0.72f), Offset(s * 0.38f, s * 0.25f), strokeWidth = stroke.width * 1.2f, cap = StrokeCap.Round)
    drawLine(OutlineColor, Offset(s * 0.72f, s * 0.64f), Offset(s * 0.72f, s * 0.17f), strokeWidth = stroke.width * 1.2f, cap = StrokeCap.Round)
    val beam = Path().apply {
        moveTo(s * 0.38f, s * 0.25f)
        lineTo(s * 0.72f, s * 0.17f)
        lineTo(s * 0.72f, s * 0.29f)
        lineTo(s * 0.38f, s * 0.37f)
        close()
    }
    drawPath(beam, color = fill)
    drawPath(beam, color = OutlineColor, style = stroke)
    // Note heads
    drawOval(fill, topLeft = Offset(s * 0.21f, s * 0.63f), size = Size(s * 0.20f, s * 0.16f))
    drawOval(OutlineColor, topLeft = Offset(s * 0.21f, s * 0.63f), size = Size(s * 0.20f, s * 0.16f), style = stroke)
    drawOval(fill, topLeft = Offset(s * 0.55f, s * 0.55f), size = Size(s * 0.20f, s * 0.16f))
    drawOval(OutlineColor, topLeft = Offset(s * 0.55f, s * 0.55f), size = Size(s * 0.20f, s * 0.16f), style = stroke)
}

private fun DrawScope.drawDocSheet(s: Float, stroke: Stroke, paperColor: Color, accent: Color) {
    val sheet = Path().apply {
        moveTo(s * 0.20f, s * 0.12f)
        lineTo(s * 0.62f, s * 0.12f)
        lineTo(s * 0.78f, s * 0.28f)
        lineTo(s * 0.78f, s * 0.88f)
        lineTo(s * 0.20f, s * 0.88f)
        close()
    }
    drawPath(sheet, color = paperColor)
    drawPath(sheet, color = OutlineColor, style = stroke)
    // Fold corner
    val fold = Path().apply {
        moveTo(s * 0.62f, s * 0.12f)
        lineTo(s * 0.62f, s * 0.28f)
        lineTo(s * 0.78f, s * 0.28f)
        close()
    }
    drawPath(fold, color = Color.White.copy(alpha = 0.7f))
    drawPath(fold, color = OutlineColor, style = stroke)
    // Text lines
    drawLine(OutlineColor.copy(alpha = 0.55f), Offset(s * 0.30f, s * 0.40f), Offset(s * 0.64f, s * 0.40f), strokeWidth = stroke.width * 0.9f, cap = StrokeCap.Round)
    drawLine(OutlineColor.copy(alpha = 0.55f), Offset(s * 0.30f, s * 0.52f), Offset(s * 0.62f, s * 0.52f), strokeWidth = stroke.width * 0.9f, cap = StrokeCap.Round)
    drawLine(accent.copy(alpha = 0.85f), Offset(s * 0.30f, s * 0.64f), Offset(s * 0.50f, s * 0.64f), strokeWidth = stroke.width * 0.9f, cap = StrokeCap.Round)
}

private fun DrawScope.drawAndroidBot(s: Float, stroke: Stroke) {
    val green = Color(0xFF6EE7B7)
    // Antennae
    drawLine(OutlineColor, Offset(s * 0.34f, s * 0.28f), Offset(s * 0.27f, s * 0.16f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    drawLine(OutlineColor, Offset(s * 0.66f, s * 0.28f), Offset(s * 0.73f, s * 0.16f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    // Head dome
    drawArc(
        color = green,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(s * 0.20f, s * 0.24f),
        size = Size(s * 0.60f, s * 0.44f)
    )
    drawArc(
        color = OutlineColor,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(s * 0.20f, s * 0.24f),
        size = Size(s * 0.60f, s * 0.44f),
        style = stroke
    )
    // Eyes
    drawCircle(OutlineColor, radius = s * 0.036f, center = Offset(s * 0.39f, s * 0.37f))
    drawCircle(OutlineColor, radius = s * 0.036f, center = Offset(s * 0.61f, s * 0.37f))
    // Lower body
    drawRoundRect(
        color = green,
        topLeft = Offset(s * 0.20f, s * 0.52f),
        size = Size(s * 0.60f, s * 0.32f),
        cornerRadius = CornerRadius(s * 0.09f, s * 0.09f)
    )
    drawRoundRect(
        color = OutlineColor,
        topLeft = Offset(s * 0.20f, s * 0.52f),
        size = Size(s * 0.60f, s * 0.32f),
        cornerRadius = CornerRadius(s * 0.09f, s * 0.09f),
        style = stroke
    )
    // Smile/pill detail
    drawLine(Color.White.copy(alpha = 0.85f), Offset(s * 0.38f, s * 0.68f), Offset(s * 0.62f, s * 0.68f), strokeWidth = stroke.width * 1.1f, cap = StrokeCap.Round)
}

private fun DrawScope.drawTorrentMagnet(s: Float, stroke: Stroke) {
    // Blue file sheet
    val sheet = Path().apply {
        moveTo(s * 0.30f, s * 0.14f)
        lineTo(s * 0.68f, s * 0.14f)
        lineTo(s * 0.84f, s * 0.30f)
        lineTo(s * 0.84f, s * 0.86f)
        lineTo(s * 0.30f, s * 0.86f)
        close()
    }
    drawPath(sheet, color = Color(0xFF93C5FD))
    drawPath(sheet, color = OutlineColor, style = stroke)
    // Inner swirl dot
    drawCircle(Color.White.copy(alpha = 0.6f), radius = s * 0.12f, center = Offset(s * 0.58f, s * 0.50f))
    // Horseshoe magnet on bottom-left
    drawArc(
        color = Color(0xFFF87171),
        startAngle = 90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(s * 0.14f, s * 0.44f),
        size = Size(s * 0.36f, s * 0.36f),
        style = Stroke(width = s * 0.12f, cap = StrokeCap.Butt)
    )
    drawArc(
        color = OutlineColor,
        startAngle = 90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(s * 0.10f, s * 0.40f),
        size = Size(s * 0.44f, s * 0.44f),
        style = Stroke(width = stroke.width * 0.9f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawImageFrame(s: Float, stroke: Stroke) {
    // Outer cream frame
    drawRoundRect(
        color = Color(0xFFFDE68A),
        topLeft = Offset(s * 0.12f, s * 0.20f),
        size = Size(s * 0.76f, s * 0.60f),
        cornerRadius = CornerRadius(s * 0.08f, s * 0.08f)
    )
    drawRoundRect(
        color = OutlineColor,
        topLeft = Offset(s * 0.12f, s * 0.20f),
        size = Size(s * 0.76f, s * 0.60f),
        cornerRadius = CornerRadius(s * 0.08f, s * 0.08f),
        style = stroke
    )
    // Sky inside
    drawRoundRect(
        color = Color(0xFFBAE6FD),
        topLeft = Offset(s * 0.20f, s * 0.28f),
        size = Size(s * 0.60f, s * 0.44f),
        cornerRadius = CornerRadius(s * 0.04f, s * 0.04f)
    )
    // Sun
    drawCircle(Color(0xFFFBBF24), radius = s * 0.065f, center = Offset(s * 0.66f, s * 0.40f))
    // Green mountain
    val hill = Path().apply {
        moveTo(s * 0.20f, s * 0.72f)
        lineTo(s * 0.39f, s * 0.46f)
        lineTo(s * 0.56f, s * 0.65f)
        lineTo(s * 0.68f, s * 0.53f)
        lineTo(s * 0.80f, s * 0.72f)
        close()
    }
    drawPath(hill, color = Color(0xFF86EFAC))
    drawRoundRect(
        color = OutlineColor,
        topLeft = Offset(s * 0.20f, s * 0.28f),
        size = Size(s * 0.60f, s * 0.44f),
        cornerRadius = CornerRadius(s * 0.04f, s * 0.04f),
        style = stroke
    )
}

private fun DrawScope.drawZipFolder(s: Float, stroke: Stroke) {
    drawPlaylistFolder(s, stroke, Color(0xFFFCD34D))
    // Zipper track down the middle
    val cx = s * 0.50f
    var y = s * 0.34f
    while (y < s * 0.66f) {
        drawLine(OutlineColor, Offset(cx - s * 0.03f, y), Offset(cx + s * 0.03f, y), strokeWidth = stroke.width * 0.8f, cap = StrokeCap.Round)
        y += s * 0.08f
    }
    // Zipper pull tab
    drawRoundRect(
        color = Color(0xFFE2E8F0),
        topLeft = Offset(cx - s * 0.055f, s * 0.62f),
        size = Size(s * 0.11f, s * 0.16f),
        cornerRadius = CornerRadius(s * 0.03f, s * 0.03f)
    )
    drawRoundRect(
        color = OutlineColor,
        topLeft = Offset(cx - s * 0.055f, s * 0.62f),
        size = Size(s * 0.11f, s * 0.16f),
        cornerRadius = CornerRadius(s * 0.03f, s * 0.03f),
        style = stroke
    )
}

private fun DrawScope.drawPlaylistFolder(s: Float, stroke: Stroke, fill: Color = Color(0xFFFBBF24)) {
    val tabPath = Path().apply {
        moveTo(s * 0.12f, s * 0.30f)
        lineTo(s * 0.12f, s * 0.22f)
        lineTo(s * 0.42f, s * 0.22f)
        lineTo(s * 0.48f, s * 0.30f)
        lineTo(s * 0.88f, s * 0.30f)
        lineTo(s * 0.88f, s * 0.80f)
        lineTo(s * 0.12f, s * 0.80f)
        close()
    }
    drawPath(tabPath, color = fill)
    drawLine(Color.White.copy(alpha = 0.55f), Offset(s * 0.18f, s * 0.39f), Offset(s * 0.82f, s * 0.39f), strokeWidth = stroke.width * 0.9f, cap = StrokeCap.Round)
    drawPath(tabPath, color = OutlineColor, style = stroke)
}

private fun DrawScope.drawGenericFile(s: Float, stroke: Stroke) {
    drawDocSheet(s, stroke, Color(0xFFE2E8F0), Color(0xFF64748B))
}
