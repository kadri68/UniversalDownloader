package com.kadri.universaldownloader.engine

import android.content.Context
import com.kadri.universaldownloader.data.model.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

class HttpDownloader(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {

    suspend fun download(
        id: String,
        url: String,
        suggestedFileName: String,
        mimeType: String,
        onProgress: suspend (downloaded: Long, total: Long, speed: Long, status: DownloadStatus) -> Unit,
        onCompleted: suspend (savedPath: String) -> Unit,
        onError: suspend (message: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val partsDir = File(context.cacheDir, "download_parts").apply { mkdirs() }
        val partFile = File(partsDir, "$id.part")

        var downloadedBytes = if (partFile.exists()) partFile.length() else 0L

        try {
            // First send a request with Range header
            val requestBuilder = Request.Builder().url(url)
            if (downloadedBytes > 0L) {
                requestBuilder.addHeader("Range", "bytes=$downloadedBytes-")
            }

            val call = client.newCall(requestBuilder.build())
            val response = call.execute()

            if (!response.isSuccessful && response.code != 206) {
                onError("خطأ في الخادم: كود الاستجابة ${response.code}")
                return@withContext
            }

            val responseBody = response.body
            if (responseBody == null) {
                onError("استجابة الخادم فارغة")
                return@withContext
            }

            val isPartial = (response.code == 206)
            if (!isPartial && downloadedBytes > 0L) {
                // Server does not support resume, restart from beginning
                partFile.delete()
                downloadedBytes = 0L
            }

            val contentLength = responseBody.contentLength()
            val totalBytes = if (isPartial) {
                downloadedBytes + contentLength
            } else {
                if (contentLength > 0L) contentLength else -1L
            }

            val output = if (isPartial && downloadedBytes > 0L) {
                RandomAccessFile(partFile, "rw").apply { seek(downloadedBytes) }
            } else {
                RandomAccessFile(partFile, "rw").apply { setLength(0) }
            }

            val inputStream = responseBody.byteStream()
            val buffer = ByteArray(64 * 1024)
            var bytesRead: Int

            var lastReportTime = System.currentTimeMillis()
            var bytesSinceLastReport = 0L
            var currentSpeed = 0L

            onProgress(downloadedBytes, totalBytes, 0L, DownloadStatus.DOWNLOADING)

            try {
                while (coroutineContext.isActive && inputStream.read(buffer).also { bytesRead = it } != -1) {
                    output.write(buffer, 0, bytesRead)
                    downloadedBytes += bytesRead
                    bytesSinceLastReport += bytesRead

                    val now = System.currentTimeMillis()
                    val timeDelta = now - lastReportTime
                    if (timeDelta >= 500) {
                        currentSpeed = (bytesSinceLastReport * 1000L) / timeDelta
                        bytesSinceLastReport = 0L
                        lastReportTime = now
                        onProgress(downloadedBytes, totalBytes, currentSpeed, DownloadStatus.DOWNLOADING)
                    }
                }
            } finally {
                output.close()
                inputStream.close()
                response.close()
            }

            if (!coroutineContext.isActive) {
                onProgress(downloadedBytes, totalBytes, 0L, DownloadStatus.PAUSED)
                return@withContext
            }

            // Download completed successfully, move to public downloads
            val cleanName = StorageHelper.sanitizeFileName(suggestedFileName)
            val effectiveMime = if (mimeType.isBlank() || mimeType == "*/*") {
                StorageHelper.getMimeType(cleanName)
            } else {
                mimeType
            }

            val savedUriOrPath = StorageHelper.saveFileToPublicDownloads(
                context = context,
                sourceFile = partFile,
                targetFileName = cleanName,
                mimeType = effectiveMime
            )

            // Clean up cache part file
            partFile.delete()

            onProgress(totalBytes.coerceAtLeast(downloadedBytes), totalBytes.coerceAtLeast(downloadedBytes), 0L, DownloadStatus.COMPLETED)
            onCompleted(savedUriOrPath)

        } catch (e: CancellationException) {
            onProgress(downloadedBytes, -1L, 0L, DownloadStatus.PAUSED)
        } catch (e: Exception) {
            onError(e.message ?: "حدث خطأ غير متوقع أثناء التحميل")
        }
    }
}
