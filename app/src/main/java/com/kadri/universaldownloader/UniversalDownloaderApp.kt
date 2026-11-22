package com.kadri.universaldownloader

import android.app.Application
import com.kadri.universaldownloader.data.local.AppDatabase
import com.kadri.universaldownloader.data.repository.DownloadRepository
import com.kadri.universaldownloader.engine.DownloadEngine

class UniversalDownloaderApp : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var repository: DownloadRepository
        private set

    lateinit var downloadEngine: DownloadEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = DownloadRepository(database.downloadDao())
        downloadEngine = DownloadEngine.getInstance(this).apply {
            setRepository(repository)
        }
    }
}
