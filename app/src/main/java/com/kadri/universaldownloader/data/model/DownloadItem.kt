package com.kadri.universaldownloader.data.model

data class DownloadItem(
    val id: String,
    val url: String,
    val fileName: String,
    val filePath: String = "",
    val mimeType: String = "*/*",
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val isM3u8: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val errorMessage: String? = null
) {
    val progress: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val percentage: Int
        get() = (progress * 100).toInt()

    val mediaType: MediaType
        get() = MediaType.fromMimeOrUrl(mimeType, fileName)
}
