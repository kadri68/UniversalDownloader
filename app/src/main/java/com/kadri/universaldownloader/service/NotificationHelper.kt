package com.kadri.universaldownloader.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.kadri.universaldownloader.MainActivity
import com.kadri.universaldownloader.R
import com.kadri.universaldownloader.data.model.DownloadStatus
import com.kadri.universaldownloader.ui.components.NumberFormatters
import java.util.Locale

object NotificationHelper {

    const val CHANNEL_ID = "universal_download_channel"
    const val NOTIFICATION_ID = 1001

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = context.getString(R.string.notification_channel_name)
            val descriptionText = context.getString(R.string.notification_channel_desc)
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                setShowBadge(false)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun buildDownloadNotification(
        context: Context,
        fileName: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        status: DownloadStatus
    ): Notification {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_PAUSE_CURRENT
        }
        val pausePendingIntent = PendingIntent.getService(
            context,
            1,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(context, DownloadForegroundService::class.java).apply {
            action = DownloadForegroundService.ACTION_CANCEL_CURRENT
        }
        val cancelPendingIntent = PendingIntent.getService(
            context,
            2,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val progressPercent = if (totalBytes > 0) {
            ((downloadedBytes.toDouble() / totalBytes.toDouble()) * 100).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val speedText = NumberFormatters.formatSpeed(speedBytesPerSec)
        val downloadedText = NumberFormatters.formatFileSize(downloadedBytes)
        val totalText = if (totalBytes > 0) NumberFormatters.formatFileSize(totalBytes) else "--"

        val statusText = when (status) {
            DownloadStatus.DOWNLOADING -> "$progressPercent% • $speedText • ($downloadedText / $totalText)"
            DownloadStatus.MUXING -> context.getString(R.string.status_muxing)
            DownloadStatus.PAUSED -> context.getString(R.string.status_paused)
            DownloadStatus.COMPLETED -> context.getString(R.string.status_completed)
            DownloadStatus.FAILED -> context.getString(R.string.status_failed)
            DownloadStatus.CANCELLED -> context.getString(R.string.status_cancelled)
            DownloadStatus.QUEUED -> "قيد الانتظار…"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(fileName)
            .setContentText(statusText)
            .setContentIntent(contentPendingIntent)
            .setOngoing(status == DownloadStatus.DOWNLOADING || status == DownloadStatus.MUXING)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (status == DownloadStatus.MUXING) {
            builder.setProgress(0, 0, true)
        } else if (totalBytes > 0) {
            builder.setProgress(100, progressPercent, false)
        } else {
            builder.setProgress(0, 0, true)
        }

        if (status == DownloadStatus.DOWNLOADING) {
            builder.addAction(
                android.R.drawable.ic_media_pause,
                context.getString(R.string.notification_action_pause),
                pausePendingIntent
            )
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                context.getString(R.string.notification_action_cancel),
                cancelPendingIntent
            )
        }

        return builder.build()
    }
}
