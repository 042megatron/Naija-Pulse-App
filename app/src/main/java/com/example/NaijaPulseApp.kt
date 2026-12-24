package com.example

import android.app.Application
import com.example.ai.NewsAiService
import com.example.data.NetworkMonitor
import com.example.data.NewsRepository
import com.example.data.cloud.CloudSyncRepository
import com.example.data.local.NewsDatabase
import com.example.data.prefs.ReaderPreferencesStore
import com.example.data.remote.ExchangeRateClient
import com.example.data.remote.NewsFeedClient
import com.example.notifications.NewsNotificationHelper
import com.example.notifications.NewsSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val database = NewsDatabase.getInstance(application)
    private val feedClient = NewsFeedClient()
    private val exchangeRateClient = ExchangeRateClient(feedClient.httpClient)
    val aiService = NewsAiService()
    val cloudSyncRepository = CloudSyncRepository(application)
    val preferencesStore = ReaderPreferencesStore(application)
    val networkMonitor = NetworkMonitor(application)
    val repository = NewsRepository(
        context = application,
        newsDao = database.newsDao(),
        alertLogDao = database.alertLogDao(),
        feedClient = feedClient,
        exchangeRateClient = exchangeRateClient,
        preferencesStore = preferencesStore,
        networkMonitor = networkMonitor,
        cloudSyncRepository = cloudSyncRepository
    )
}

class NaijaPulseApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NewsNotificationHelper.createChannels(this)
        appScope.launch {
            val prefs = container.preferencesStore.current()
            NewsSyncWorker.schedule(
                context = this@NaijaPulseApp,
                intervalMinutes = prefs.syncIntervalMinutes,
                wifiOnly = prefs.wifiOnlyDownload
            )
        }
    }
}
