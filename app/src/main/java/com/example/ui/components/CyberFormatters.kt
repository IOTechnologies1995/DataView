package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.data.FileCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups == 0) {
        "$bytes B"
    } else {
        String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }
}

fun formatTimestamp(epochMillis: Long): String {
    if (epochMillis <= 0L) return "--"
    val formatter = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.US)
    return formatter.format(Date(epochMillis))
}

fun categoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.FOLDER -> Icons.Rounded.Folder
    FileCategory.IMAGE -> Icons.Rounded.Image
    FileCategory.PDF -> Icons.Rounded.PictureAsPdf
    FileCategory.TEXT -> Icons.Rounded.Description
    FileCategory.ARCHIVE -> Icons.Rounded.FolderZip
    FileCategory.AUDIO -> Icons.Rounded.AudioFile
    FileCategory.VIDEO -> Icons.Rounded.VideoFile
    FileCategory.OTHER -> Icons.Rounded.InsertDriveFile
}

fun categoryTag(category: FileCategory, extension: String): String = when (category) {
    FileCategory.FOLDER -> "DIR"
    FileCategory.IMAGE -> extension.uppercase().ifEmpty { "IMG" }
    FileCategory.PDF -> "PDF"
    FileCategory.TEXT -> extension.uppercase().ifEmpty { "TXT" }
    FileCategory.ARCHIVE -> extension.uppercase().ifEmpty { "ARC" }
    FileCategory.AUDIO -> extension.uppercase().ifEmpty { "AUD" }
    FileCategory.VIDEO -> extension.uppercase().ifEmpty { "VID" }
    FileCategory.OTHER -> extension.uppercase().ifEmpty { "BIN" }
}

fun Modifier.cyberGridBackground(
    gridColor: Color,
    accentColor: Color
): Modifier = this.drawBehind {
    val step = 36.dp.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(
            color = gridColor.copy(alpha = 0.28f),
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1f
        )
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(
            color = gridColor.copy(alpha = 0.28f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f
        )
        y += step
    }
    // Subtle top neon horizon glow line
    drawLine(
        color = accentColor.copy(alpha = 0.22f),
        start = Offset(0f, 0f),
        end = Offset(size.width, 0f),
        strokeWidth = 2f
    )
}
