package com.kadri.universaldownloader.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.kadri.universaldownloader.data.model.DownloadItem
import com.kadri.universaldownloader.data.model.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey
    val id: String,
    val url: String,
    val fileName: String,
    val filePath: String,
    val mimeType: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val speedBytesPerSec: Long,
    val status: String,
    val isM3u8: Boolean,
    val createdAt: Long,
    val errorMessage: String?
) {
    fun toDomain(): DownloadItem {
        val parsedStatus = try {
            DownloadStatus.valueOf(status)
        } catch (_: Exception) {
            DownloadStatus.FAILED
        }
        return DownloadItem(
            id = id,
            url = url,
            fileName = fileName,
            filePath = filePath,
            mimeType = mimeType,
            totalBytes = totalBytes,
            downloadedBytes = downloadedBytes,
            speedBytesPerSec = speedBytesPerSec,
            status = parsedStatus,
            isM3u8 = isM3u8,
            createdAt = createdAt,
            errorMessage = errorMessage
        )
    }

    companion object {
        fun fromDomain(item: DownloadItem): DownloadEntity {
            return DownloadEntity(
                id = item.id,
                url = item.url,
                fileName = item.fileName,
                filePath = item.filePath,
                mimeType = item.mimeType,
                totalBytes = item.totalBytes,
                downloadedBytes = item.downloadedBytes,
                speedBytesPerSec = item.speedBytesPerSec,
                status = item.status.name,
                isM3u8 = item.isM3u8,
                createdAt = item.createdAt,
                errorMessage = item.errorMessage
            )
        }
    }
}
