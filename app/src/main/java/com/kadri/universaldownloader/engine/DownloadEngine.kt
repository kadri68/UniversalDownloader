package com.kadri.universaldownloader.engine

import android.content.Context
import com.kadri.universaldownloader.data.model.DownloadItem
import com.kadri.universaldownloader.data.model.DownloadStatus
import com.kadri.universaldownloader.data.repository.DownloadRepository
import com.kadri.universaldownloader.service.DownloadForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadEngine private constructor(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val httpDownloader = HttpDownloader(context, client)
    private val hlsDownloader = HlsM3u8Downloader(context, client)

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val _downloadEvents = MutableSharedFlow<DownloadItem>(replay = 1)
    val downloadEvents: SharedFlow<DownloadItem> = _downloadEvents

    private var repository: DownloadRepository? = null

    fun setRepository(repo: DownloadRepository) {
        this.repository = repo
    }

    fun startDownload(
        url: String,
        customFileName: String? = null,
        mimeType: String? = null
    ): String {
        val id = UUID.randomUUID().toString()
        val isM3u8 = isM3u8Url(url, mimeType)

        val guessedName = when {
            !customFileName.isNullOrBlank() -> customFileName
            isM3u8 -> guessM3u8Name(url)
            else -> guessDirectName(url)
        }

        val effectiveMime = mimeType ?: StorageHelper.getMimeType(guessedName)

        val item = DownloadItem(
            id = id,
            url = url,
            fileName = guessedName,
            mimeType = effectiveMime,
            isM3u8 = isM3u8,
            status = DownloadStatus.QUEUED
        )

        scope.launch {
            repository?.addDownload(item)
            executeDownload(item)
        }

        return id
    }

    fun resumeDownload(item: DownloadItem) {
        if (activeJobs.containsKey(item.id)) return
        scope.launch {
            repository?.updateStatus(item.id, DownloadStatus.DOWNLOADING)
            executeDownload(item)
        }
    }

    fun pauseDownload(id: String) {
        val job = activeJobs.remove(id)
        job?.cancel()
        scope.launch {
            repository?.updateStatus(id, DownloadStatus.PAUSED)
            checkAllJobsDone()
        }
    }

    fun cancelDownload(id: String) {
        val job = activeJobs.remove(id)
        job?.cancel()
        scope.launch {
            repository?.updateStatus(id, DownloadStatus.CANCELLED)
            checkAllJobsDone()
        }
    }

    private fun executeDownload(item: DownloadItem) {
        DownloadForegroundService.startService(context, item.id)

        val job = scope.launch {
            if (item.isM3u8) {
                hlsDownloader.download(
                    id = item.id,
                    url = item.url,
                    suggestedFileName = item.fileName,
                    onProgress = { downloaded, total, speed, status ->
                        repository?.updateProgress(item.id, downloaded, total, speed, status)
                        DownloadForegroundService.updateProgress(context, item.fileName, downloaded, total, speed, status)
                    },
                    onCompleted = { savedPath ->
                        activeJobs.remove(item.id)
                        repository?.markCompleted(item.id, savedPath)
                        checkAllJobsDone()
                    },
                    onError = { errorMsg ->
                        activeJobs.remove(item.id)
                        repository?.updateStatus(item.id, DownloadStatus.FAILED, errorMsg)
                        checkAllJobsDone()
                    }
                )
            } else {
                httpDownloader.download(
                    id = item.id,
                    url = item.url,
                    suggestedFileName = item.fileName,
                    mimeType = item.mimeType,
                    onProgress = { downloaded, total, speed, status ->
                        repository?.updateProgress(item.id, downloaded, total, speed, status)
                        DownloadForegroundService.updateProgress(context, item.fileName, downloaded, total, speed, status)
                    },
                    onCompleted = { savedPath ->
                        activeJobs.remove(item.id)
                        repository?.markCompleted(item.id, savedPath)
                        checkAllJobsDone()
                    },
                    onError = { errorMsg ->
                        activeJobs.remove(item.id)
                        repository?.updateStatus(item.id, DownloadStatus.FAILED, errorMsg)
                        checkAllJobsDone()
                    }
                )
            }
        }

        activeJobs[item.id] = job
    }

    private fun checkAllJobsDone() {
        if (activeJobs.isEmpty()) {
            DownloadForegroundService.stopService(context)
        }
    }

    private fun isM3u8Url(url: String, mimeType: String?): Boolean {
        val clean = url.substringBefore('?').lowercase(Locale.ROOT)
        val mime = (mimeType ?: "").lowercase(Locale.ROOT)
        return clean.endsWith(".m3u8") ||
                mime.contains("mpegurl") ||
                mime.contains("application/x-mpegurl") ||
                mime.contains("application/vnd.apple.mpegurl")
    }

    private fun guessDirectName(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val lastPart = clean.substringAfterLast('/', "")
        return if (lastPart.isNotBlank() && lastPart.contains('.')) {
            StorageHelper.sanitizeFileName(lastPart)
        } else {
            "download_${System.currentTimeMillis()}.bin"
        }
    }

    private fun guessM3u8Name(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#')
        val lastPart = clean.substringAfterLast('/', "")
        val rawName = if (lastPart.isNotBlank()) lastPart.substringBefore(".m3u8") else "video"
        return "${StorageHelper.sanitizeFileName(rawName, "mp4")}"
    }

    companion object {
        @Volatile
        private var INSTANCE: DownloadEngine? = null

        fun getInstance(context: Context): DownloadEngine {
            return INSTANCE ?: synchronized(this) {
                val instance = DownloadEngine(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
