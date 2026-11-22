package com.kadri.universaldownloader.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadri.universaldownloader.data.model.MediaType
import com.kadri.universaldownloader.data.model.SniffedMedia

@Composable
fun SniffedMediaItemRow(
    media: SniffedMedia,
    onDownloadClick: (SniffedMedia) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon according to media type
            val (icon, tint) = getMediaTypeIconAndColor(media.mediaType, media.url)
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Details
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = media.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Format Tag
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(tint.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = getDisplayFormat(media),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = tint
                        )
                    }

                    // Size if available
                    if (media.contentLength > 0L) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = NumberFormatters.formatFileSize(media.contentLength),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Download Button
            Button(
                onClick = { onDownloadClick(media) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "تحميل", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun getDisplayFormat(media: SniffedMedia): String {
    val clean = media.url.substringBefore('?').lowercase()
    return when {
        clean.endsWith(".m3u8") -> "HLS (M3U8)"
        clean.endsWith(".mp4") -> "MP4"
        clean.endsWith(".mkv") -> "MKV"
        clean.endsWith(".webm") -> "WebM"
        clean.endsWith(".avi") -> "AVI"
        clean.endsWith(".mp3") -> "MP3"
        clean.endsWith(".m4a") -> "M4A"
        clean.endsWith(".pdf") -> "PDF"
        clean.endsWith(".apk") -> "APK"
        clean.endsWith(".zip") -> "ZIP"
        else -> media.mediaType.name
    }
}

@Composable
fun getMediaTypeIconAndColor(type: MediaType, url: String): Pair<ImageVector, Color> {
    val clean = url.substringBefore('?').lowercase()
    return when {
        clean.endsWith(".m3u8") -> Pair(Icons.Default.LiveTv, Color(0xFFE65100))
        type == MediaType.VIDEO -> Pair(Icons.Default.Movie, Color(0xFF0D47A1))
        type == MediaType.AUDIO -> Pair(Icons.Default.AudioFile, Color(0xFF00897B))
        type == MediaType.DOCUMENT -> Pair(Icons.Default.Description, Color(0xFFD84315))
        type == MediaType.ARCHIVE -> Pair(Icons.Default.FolderZip, Color(0xFF6A1B9A))
        type == MediaType.APK -> Pair(Icons.Default.PhoneAndroid, Color(0xFF2E7D32))
        else -> Pair(Icons.Default.InsertDriveFile, Color(0xFF546E7A))
    }
}
