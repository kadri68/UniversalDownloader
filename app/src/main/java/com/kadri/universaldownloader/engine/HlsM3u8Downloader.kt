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
import java.util.Locale
import java.util.concurrent.TimeUnit

class HlsM3u8Downloader(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    private val parser = M3u8Parser(client)

    suspend fun download(
        id: String,
        url: String,
        suggestedFileName: String,
        onProgress: suspend (downloaded: Long, total: Long, speed: Long, status: DownloadStatus) -> Unit,
        onCompleted: suspend (savedPath: String) -> Unit,
        onError: suspend (message: String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val hlsWorkDir = File(context.cacheDir, "hls_$id").apply { mkdirs() }
        val segmentsDir = File(hlsWorkDir, "segments").apply { mkdirs() }

        try {
            onProgress(0L, 0L, 0L, DownloadStatus.DOWNLOADING)

            // Step 1: Parse M3U8 playlist
            val playlist = parser.parse(url)
            val segmentUrls = playlist.segments
            val totalSegments = segmentUrls.size

            if (totalSegments == 0) {
                onError("لم يتم العثور على أي مقاطع فيديو في البث")
                return@withContext
            }

            // Estimate total bytes based on segments count or track downloaded
            val segmentFiles = mutableListOf<File>()
            var downloadedBytes = 0L
            var lastReportTime = System.currentTimeMillis()
            var bytesSinceReport = 0L

            for (i in segmentUrls.indices) {
                if (!coroutineContext.isActive) {
                    onProgress(i.toLong(), totalSegments.toLong(), 0L, DownloadStatus.PAUSED)
                    return@withContext
                }

                val segIndexFormatted = String.format(Locale.US, "%05d", i)
                val segFile = File(segmentsDir, "seg_$segIndexFormatted.ts")
                segmentFiles.add(segFile)

                // Skip if already downloaded (supports pause & resume across segments)
                if (segFile.exists() && segFile.length() > 0L) {
                    downloadedBytes += segFile.length()
                    continue
                }

                val segUrl = segmentUrls[i]
                val request = Request.Builder().url(segUrl).build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("فشل تحميل المقطع رقم $i: كود ${response.code}")
                    }

                    val body = response.body ?: throw IllegalStateException("مقطع فارغ رقم $i")
                    val tempSeg = File(segmentsDir, "seg_$segIndexFormatted.tmp")

                    FileOutputStream(tempSeg).use { fos ->
                        val buffer = ByteArray(32 * 1024)
                        var read: Int
                        val inputStream = body.byteStream()
                        while (inputStream.read(buffer).also { read = it } != -1) {
                            if (!coroutineContext.isActive) {
                                tempSeg.delete()
                                onProgress(i.toLong(), totalSegments.toLong(), 0L, DownloadStatus.PAUSED)
                                return@withContext
                            }
                            fos.write(buffer, 0, read)
                            downloadedBytes += read
                            bytesSinceReport += read

                            val now = System.currentTimeMillis()
                            val delta = now - lastReportTime
                            if (delta >= 500) {
                                val speed = (bytesSinceReport * 1000L) / delta
                                bytesSinceReport = 0L
                                lastReportTime = now
                                onProgress((i + 1).toLong(), totalSegments.toLong(), speed, DownloadStatus.DOWNLOADING)
                            }
                        }
                    }
                    tempSeg.renameTo(segFile)
                }

                onProgress((i + 1).toLong(), totalSegments.toLong(), 0L, DownloadStatus.DOWNLOADING)
            }

            // Step 2: Combine segments and mux to MP4
            onProgress(totalSegments.toLong(), totalSegments.toLong(), 0L, DownloadStatus.MUXING)

            val combinedTsFile = File(hlsWorkDir, "combined.ts")
            TsMediaMuxer.concatenateSegments(segmentFiles, combinedTsFile)

            var baseName = suggestedFileName.substringBefore('?').substringBefore('#')
            if (baseName.endsWith(".m3u8", ignoreCase = true)) {
                baseName = baseName.substring(0, baseName.length - 5)
            }
            if (baseName.isBlank()) {
                baseName = "video_${System.currentTimeMillis()}"
            }

            val targetMp4Name = "$baseName.mp4"
            val muxedMp4File = File(hlsWorkDir, targetMp4Name)

            val muxSuccess = TsMediaMuxer.remuxTsToMp4(combinedTsFile, muxedMp4File)
            val finalSourceFile: File
            val finalMime: String
            val finalName: String

            if (muxSuccess && muxedMp4File.exists() && muxedMp4File.length() > 0L) {
                finalSourceFile = muxedMp4File
                finalMime = "video/mp4"
                finalName = targetMp4Name
            } else {
                // If remuxing fails or produces zero tracks, preserve video as TS file
                finalSourceFile = combinedTsFile
                finalMime = "video/mp2t"
                finalName = "$baseName.ts"
            }

            val savedUriOrPath = StorageHelper.saveFileToPublicDownloads(
                context = context,
                sourceFile = finalSourceFile,
                targetFileName = StorageHelper.sanitizeFileName(finalName, "mp4"),
                mimeType = finalMime
            )

            // Step 3: Cleanup temporary HLS files
            hlsWorkDir.deleteRecursively()

            onProgress(totalSegments.toLong(), totalSegments.toLong(), 0L, DownloadStatus.COMPLETED)
            onCompleted(savedUriOrPath)

        } catch (e: CancellationException) {
            onProgress(0L, 0L, 0L, DownloadStatus.PAUSED)
        } catch (e: Exception) {
            onError(e.message ?: "حدث خطأ أثناء تحميل بث HLS")
        }
    }
}
