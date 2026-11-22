package com.kadri.universaldownloader.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kadri.universaldownloader.data.model.DownloadItem
import com.kadri.universaldownloader.data.model.SniffedMedia
import com.kadri.universaldownloader.data.repository.DownloadRepository
import com.kadri.universaldownloader.engine.DownloadEngine
import com.kadri.universaldownloader.engine.StorageHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: DownloadRepository,
    private val downloadEngine: DownloadEngine
) : ViewModel() {

    init {
        downloadEngine.setRepository(repository)
    }

    val activeDownloads: StateFlow<List<DownloadItem>> = repository.activeDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val completedDownloads: StateFlow<List<DownloadItem>> = repository.completedDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _sniffedMediaList = MutableStateFlow<List<SniffedMedia>>(emptyList())
    val sniffedMediaList: StateFlow<List<SniffedMedia>> = _sniffedMediaList.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _selectedTabIndex = MutableStateFlow(0)
    val selectedTabIndex: StateFlow<Int> = _selectedTabIndex.asStateFlow()

    fun toggleTheme() {
        _isDarkTheme.update { !it }
    }

    fun selectTab(index: Int) {
        _selectedTabIndex.value = index
    }

    fun startDownload(url: String, customFileName: String? = null, mimeType: String? = null): String {
        return downloadEngine.startDownload(url, customFileName, mimeType)
    }

    fun pauseDownload(id: String) {
        downloadEngine.pauseDownload(id)
    }

    fun resumeDownload(item: DownloadItem) {
        downloadEngine.resumeDownload(item)
    }

    fun cancelDownload(id: String) {
        downloadEngine.cancelDownload(id)
    }

    fun deleteDownload(item: DownloadItem, deletePhysicalFile: Boolean, context: Context) {
        viewModelScope.launch {
            if (deletePhysicalFile && item.filePath.isNotBlank()) {
                StorageHelper.deletePhysicalFile(context, item.filePath)
            }
            repository.deleteDownload(item.id)
        }
    }

    fun addSniffedMedia(media: SniffedMedia) {
        _sniffedMediaList.update { current ->
            // Avoid duplicates by comparing cleaned URLs
            val cleanUrl = media.url.substringBefore('?')
            if (current.any { it.url.substringBefore('?') == cleanUrl }) {
                current
            } else {
                listOf(media) + current
            }
        }
    }

    fun clearSniffedMedia() {
        _sniffedMediaList.value = emptyList()
    }

    class Factory(
        private val repository: DownloadRepository,
        private val downloadEngine: DownloadEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, downloadEngine) as T
        }
    }
}
