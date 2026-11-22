package com.kadri.universaldownloader.data.repository

import com.kadri.universaldownloader.data.local.DownloadDao
import com.kadri.universaldownloader.data.local.DownloadEntity
import com.kadri.universaldownloader.data.model.DownloadItem
import com.kadri.universaldownloader.data.model.DownloadStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DownloadRepository(private val downloadDao: DownloadDao) {

    val allDownloads: Flow<List<DownloadItem>> = downloadDao.getAllDownloads().map { list ->
        list.map { it.toDomain() }
    }

    val activeDownloads: Flow<List<DownloadItem>> = downloadDao.getActiveDownloads().map { list ->
        list.map { it.toDomain() }
    }

    val completedDownloads: Flow<List<DownloadItem>> = downloadDao.getCompletedDownloads().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun getDownload(id: String): DownloadItem? {
        return downloadDao.getDownloadById(id)?.toDomain()
    }

    suspend fun addDownload(item: DownloadItem) {
        downloadDao.insertDownload(DownloadEntity.fromDomain(item))
    }

    suspend fun updateDownload(item: DownloadItem) {
        downloadDao.updateDownload(DownloadEntity.fromDomain(item))
    }

    suspend fun updateProgress(id: String, downloaded: Long, total: Long, speed: Long, status: DownloadStatus) {
        downloadDao.updateProgress(id, downloaded, total, speed, status.name)
    }

    suspend fun updateStatus(id: String, status: DownloadStatus, error: String? = null) {
        downloadDao.updateStatus(id, status.name, error)
    }

    suspend fun markCompleted(id: String, filePath: String) {
        downloadDao.markCompleted(id, filePath)
    }

    suspend fun deleteDownload(id: String) {
        downloadDao.deleteById(id)
    }
}
