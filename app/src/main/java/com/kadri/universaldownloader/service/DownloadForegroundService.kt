package com.kadri.universaldownloader.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.kadri.universaldownloader.R
import com.kadri.universaldownloader.data.model.DownloadStatus
import com.kadri.universaldownloader.engine.DownloadEngine

class DownloadForegroundService : Service() {

    private var activeDownloadId: String? = null
    private var lastFileName: String = "ملف التحميل"
    private var lastUpdateTimestamp = 0L

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                activeDownloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
                val notification = NotificationHelper.buildDownloadNotification(
                    context = this,
                    fileName = getString(R.string.status_downloading),
                    downloadedBytes = 0L,
                    totalBytes = 0L,
                    speedBytesPerSec = 0L,
                    status = DownloadStatus.QUEUED
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NotificationHelper.NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    )
                } else {
                    startForeground(NotificationHelper.NOTIFICATION_ID, notification)
                }
            }

            ACTION_UPDATE_PROGRESS -> {
                val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: lastFileName
                lastFileName = fileName
                val downloaded = intent.getLongExtra(EXTRA_DOWNLOADED, 0L)
                val total = intent.getLongExtra(EXTRA_TOTAL, 0L)
                val speed = intent.getLongExtra(EXTRA_SPEED, 0L)
                val statusName = intent.getStringExtra(EXTRA_STATUS) ?: DownloadStatus.DOWNLOADING.name
                val status = try {
                    DownloadStatus.valueOf(statusName)
                } catch (_: Exception) {
                    DownloadStatus.DOWNLOADING
                }

                val now = System.currentTimeMillis()
                if (now - lastUpdateTimestamp >= 600 || status != DownloadStatus.DOWNLOADING) {
                    lastUpdateTimestamp = now
                    val notification = NotificationHelper.buildDownloadNotification(
                        context = this,
                        fileName = fileName,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        speedBytesPerSec = speed,
                        status = status
                    )
                    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    manager.notify(NotificationHelper.NOTIFICATION_ID, notification)
                }
            }

            ACTION_PAUSE_CURRENT -> {
                activeDownloadId?.let { id ->
                    DownloadEngine.getInstance(this).pauseDownload(id)
                }
            }

            ACTION_CANCEL_CURRENT -> {
                activeDownloadId?.let { id ->
                    DownloadEngine.getInstance(this).cancelDownload(id)
                }
            }

            ACTION_STOP -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(true)
                }
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.kadri.universaldownloader.action.START"
        const val ACTION_UPDATE_PROGRESS = "com.kadri.universaldownloader.action.UPDATE_PROGRESS"
        const val ACTION_PAUSE_CURRENT = "com.kadri.universaldownloader.action.PAUSE_CURRENT"
        const val ACTION_CANCEL_CURRENT = "com.kadri.universaldownloader.action.CANCEL_CURRENT"
        const val ACTION_STOP = "com.kadri.universaldownloader.action.STOP"

        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
        const val EXTRA_FILE_NAME = "extra_file_name"
        const val EXTRA_DOWNLOADED = "extra_downloaded"
        const val EXTRA_TOTAL = "extra_total"
        const val EXTRA_SPEED = "extra_speed"
        const val EXTRA_STATUS = "extra_status"

        fun startService(context: Context, downloadId: String) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DOWNLOAD_ID, downloadId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun updateProgress(
            context: Context,
            fileName: String,
            downloaded: Long,
            total: Long,
            speed: Long,
            status: DownloadStatus
        ) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_UPDATE_PROGRESS
                putExtra(EXTRA_FILE_NAME, fileName)
                putExtra(EXTRA_DOWNLOADED, downloaded)
                putExtra(EXTRA_TOTAL, total)
                putExtra(EXTRA_SPEED, speed)
                putExtra(EXTRA_STATUS, status.name)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {}
        }

        fun stopService(context: Context) {
            val intent = Intent(context, DownloadForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {}
        }
    }
}
