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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kadri.universaldownloader.data.model.DownloadItem
import com.kadri.universaldownloader.data.model.DownloadStatus
import com.kadri.universaldownloader.data.model.MediaType

@Composable
fun ActiveDownloadCard(
    item: DownloadItem,
    onPauseClick: (String) -> Unit,
    onResumeClick: (DownloadItem) -> Unit,
    onCancelClick: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Header: Icon + Filename + Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (icon, tint) = getMediaTypeIconAndColor(item.mediaType, item.url)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when (item.status) {
                            DownloadStatus.DOWNLOADING -> "جارٍ التحميل…"
                            DownloadStatus.MUXING -> "جارٍ دمج ومعالجة المقاطع (MP4)…"
                            DownloadStatus.PAUSED -> "متوقف مؤقتاً"
                            DownloadStatus.QUEUED -> "قيد الانتظار…"
                            DownloadStatus.FAILED -> item.errorMessage ?: "فشل التحميل"
                            else -> item.status.name
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }

                // Pause / Resume Button
                if (item.status == DownloadStatus.DOWNLOADING) {
                    IconButton(
                        onClick = { onPauseClick(item.id) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Pause, contentDescription = "إيقاف مؤقت", tint = MaterialTheme.colorScheme.primary)
                    }
                } else if (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED) {
                    IconButton(
                        onClick = { onResumeClick(item) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (item.status == DownloadStatus.FAILED) Icons.Default.Refresh else Icons.Default.PlayArrow,
                            contentDescription = "استئناف",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Cancel Button
                IconButton(
                    onClick = { onCancelClick(item.id) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "إلغاء", tint = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Progress Bar
            if (item.status == DownloadStatus.MUXING || (item.totalBytes <= 0L && item.status == DownloadStatus.DOWNLOADING)) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                LinearProgressIndicator(
                    progress = { item.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (item.status == DownloadStatus.PAUSED) Color(0xFFEF6C00) else MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Stats row (Latin numbers LTR)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Speed and ETA
                    val speedStr = NumberFormatters.formatSpeed(item.speedBytesPerSec)
                    val etaStr = NumberFormatters.formatEta(item.downloadedBytes, item.totalBytes, item.speedBytesPerSec)
                    Text(
                        text = if (item.status == DownloadStatus.DOWNLOADING) "$speedStr • ETA $etaStr" else "--",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Downloaded / Total & Percent
                    val downloadedStr = NumberFormatters.formatFileSize(item.downloadedBytes)
                    val totalStr = if (item.totalBytes > 0) NumberFormatters.formatFileSize(item.totalBytes) else "--"
                    val percentStr = NumberFormatters.formatPercentage(item.percentage)

                    Text(
                        text = "$downloadedStr / $totalStr ($percentStr)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun CompletedDownloadCard(
    item: DownloadItem,
    onOpenClick: (DownloadItem) -> Unit,
    onShareClick: (DownloadItem) -> Unit,
    onDeleteClick: (DownloadItem) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (icon, tint) = getMediaTypeIconAndColor(item.mediaType, item.url)
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = NumberFormatters.formatFileSize(item.totalBytes.coerceAtLeast(item.downloadedBytes)),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = NumberFormatters.formatDate(item.createdAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Actions: Open, Share, Delete
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = { onOpenClick(item) }, modifier = Modifier.size(34.dp)) {
                    Icon(imageVector = Icons.Default.FolderOpen, contentDescription = "فتح", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onShareClick(item) }, modifier = Modifier.size(34.dp)) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = "مشاركة", tint = MaterialTheme.colorScheme.secondary)
                }
                IconButton(onClick = { onDeleteClick(item) }, modifier = Modifier.size(34.dp)) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
