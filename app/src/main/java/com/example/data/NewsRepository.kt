package com.example.data

import android.content.Context
import com.example.data.cloud.CloudSavedArticle
import com.example.data.cloud.CloudSyncRepository
import com.example.data.local.AlertLogDao
import com.example.data.local.AlertLogEntity
import com.example.data.local.ArticleEntity
import com.example.data.local.NewsDao
import com.example.data.model.NewsRegion
import com.example.data.model.NewsSourcesCatalog
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.data.model.TrendTopic
import com.example.data.prefs.ReaderPreferences
import com.example.data.prefs.ReaderPreferencesStore
import com.example.data.remote.ExchangeRateClient
import com.example.data.remote.FxRatesSnapshot
import com.example.data.remote.NewsFeedClient
import com.example.data.trends.TrendAnalyzer
import com.example.notifications.NewsNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import java.util.Locale

data class SyncOutcome(
    val succeededSources: Int,
    val failedSources: Int,
    val newArticleCount: Int,
    val alertsTriggered: Int,
    val errorMessage: String? = null
)

class NewsRepository(
    private val context: Context,
    private val newsDao: NewsDao,
    private val alertLogDao: AlertLogDao,
    private val feedClient: NewsFeedClient,
    private val exchangeRateClient: ExchangeRateClient,
    val preferencesStore: ReaderPreferencesStore,
    val networkMonitor: NetworkMonitor,
    val cloudSyncRepository: CloudSyncRepository
) {
    val allArticles: Flow<List<ArticleEntity>> = newsDao.observeAllArticles()
    val offlineArticles: Flow<List<ArticleEntity>> = newsDao.observeOfflineArticles()
    val totalCachedCount: Flow<Int> = newsDao.observeTotalCachedCount()
    val offlineSavedCount: Flow<Int> = newsDao.observeOfflineSavedCount()
    val totalSavedBytes: Flow<Long> = newsDao.observeTotalSavedBytes()
    val alertLogs: Flow<List<AlertLogEntity>> = alertLogDao.observeAlertLogs()
    val unreadAlertCount: Flow<Int> = alertLogDao.observeUnreadCount()
    val preferences: Flow<ReaderPreferences> = preferencesStore.preferences

    val trends: Flow<List<TrendTopic>> = allArticles.map { list ->
        TrendAnalyzer.computeTrends(list)
    }

    fun observeArticle(id: String): Flow<ArticleEntity?> = newsDao.observeArticleById(id)

    suspend fun getArticle(id: String): ArticleEntity? = newsDao.getArticleById(id)

    suspend fun saveAiSummary(articleId: String, summary: String) = withContext(Dispatchers.IO) {
        if (summary.isNotBlank()) {
            newsDao.saveAiSummary(articleId, summary)
            if (Firebase.auth.currentUser != null) {
                val article = newsDao.getArticleById(articleId)
                if (article != null && article.isBookmarked) {
                    cloudSyncRepository.saveArticle(article.copy(aiSummary = summary))
                }
            }
        }
    }

    suspend fun getLocalBookmarks(): List<ArticleEntity> = withContext(Dispatchers.IO) {
        newsDao.getBookmarkedArticles()
    }

    suspend fun mergeCloudSavedArticles(
        cloudArticles: List<CloudSavedArticle>,
        pushLocalOnlyBookmarks: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (pushLocalOnlyBookmarks) {
            val cloudIds = cloudArticles.map { it.id }.toSet()
            val localOnly = newsDao.getBookmarkedArticles().filter { it.id !in cloudIds }
            for (local in localOnly) {
                cloudSyncRepository.saveArticle(local)
            }
        }
        if (cloudArticles.isNotEmpty()) {
            val entities = cloudArticles.map { it.toArticleEntity() }
            newsDao.insertNewArticles(entities)
            for (cloud in cloudArticles) {
                newsDao.markBookmarkedFromCloud(cloud.id, cloud.aiSummary)
            }
        }
        Result.success(cloudArticles.size)
    }

    suspend fun clearLocalBookmarks() = withContext(Dispatchers.IO) {
        newsDao.clearAllBookmarks()
    }

    suspend fun syncKeywordsToCloud(keywords: Set<String>) = withContext(Dispatchers.IO) {
        if (Firebase.auth.currentUser != null) {
            cloudSyncRepository.syncWatchKeywords(keywords)
        }
    }

    suspend fun loadCachedFxRates(): FxRatesSnapshot? = withContext(Dispatchers.IO) {
        val cachedJson = preferencesStore.readCachedFxJson()
        exchangeRateClient.parseCachedSnapshot(cachedJson)
    }

    suspend fun refreshFxRates(): FxRatesSnapshot? = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnline.value) {
            return@withContext loadCachedFxRates()
        }
        val fresh = exchangeRateClient.fetchLatestRates()
        if (fresh != null) {
            preferencesStore.saveCachedFxJson(exchangeRateClient.serializeSnapshot(fresh))
            fresh
        } else {
            loadCachedFxRates()
        }
    }

    suspend fun refreshNews(
        allowNotifications: Boolean = true,
        isBackgroundWorker: Boolean = false
    ): SyncOutcome = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnline.value) {
            return@withContext SyncOutcome(
                succeededSources = 0,
                failedSources = 0,
                newArticleCount = 0,
                alertsTriggered = 0,
                errorMessage = "You're offline. Showing cached edition."
            )
        }

        val prefs = preferencesStore.current()
        val hadExistingArticles = newsDao.getAllArticleIds().isNotEmpty()
        val fetchResult = feedClient.fetchAllFeeds(NewsSourcesCatalog.allSources)

        if (fetchResult.articles.isEmpty()) {
            return@withContext SyncOutcome(
                succeededSources = fetchResult.succeededSources,
                failedSources = fetchResult.failedSources,
                newArticleCount = 0,
                alertsTriggered = 0,
                errorMessage = "Could not reach live feeds right now."
            )
        }

        val rowIds = newsDao.insertNewArticles(fetchResult.articles)
        val newlyInserted = mutableListOf<ArticleEntity>()

        fetchResult.articles.forEachIndexed { idx, article ->
            if (rowIds[idx] != -1L) {
                newlyInserted.add(article)
            } else {
                newsDao.enrichExistingArticle(
                    id = article.id,
                    imageUrl = article.imageUrl,
                    summary = article.summary,
                    isBreaking = article.isBreaking
                )
            }
        }

        preferencesStore.updateLastSync(fetchResult.fetchedAt, fetchResult.succeededSources)

        // Automatically cache full text of top fresh stories when enabled
        val canAutoCache = prefs.autoCacheOffline && (!prefs.wifiOnlyDownload || networkMonitor.isOnWifi())
        if (canAutoCache && !isBackgroundWorker) {
            val candidates = newlyInserted.take(6)
            if (candidates.isNotEmpty()) {
                prefetchArticleBodies(candidates)
            }
        }

        // Prune very old unbookmarked articles (older than 5 days)
        val fiveDaysAgo = System.currentTimeMillis() - (5L * 24 * 60 * 60 * 1000)
        newsDao.pruneOldArticles(fiveDaysAgo)

        var alertsFired = 0
        // Avoid spamming alerts on the very first cold start seed
        if (allowNotifications && hadExistingArticles && newlyInserted.isNotEmpty()) {
            alertsFired = evaluateAndDispatchAlerts(newlyInserted, prefs)
        }

        SyncOutcome(
            succeededSources = fetchResult.succeededSources,
            failedSources = fetchResult.failedSources,
            newArticleCount = newlyInserted.size,
            alertsTriggered = alertsFired
        )
    }

    private suspend fun evaluateAndDispatchAlerts(
        newArticles: List<ArticleEntity>,
        prefs: ReaderPreferences
    ): Int {
        var fired = 0
        val maxPerSync = 2
        val keywords = prefs.watchKeywords.map { it.lowercase(Locale.ROOT) }.filter { it.length >= 2 }

        for (article in newArticles.sortedByDescending {
            (if (it.isBreaking) 2 else 0) + (if (it.region == NewsRegion.NIGERIA.name) 1 else 0)
        }) {
            if (fired >= maxPerSync) break
            val haystack = "${article.title} ${article.summary}".lowercase(Locale.ROOT)
            val matchedKeyword = keywords.firstOrNull { kw ->
                Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(haystack)
            }

            val reason = when {
                matchedKeyword != null && prefs.trendAlertsEnabled ->
                    "Watch: ${prefs.watchKeywords.first { it.equals(matchedKeyword, ignoreCase = true) }}"
                article.isBreaking && article.region == NewsRegion.NIGERIA.name && prefs.nigeriaAlertsEnabled ->
                    "Nigeria Breaking"
                article.isBreaking && article.region == NewsRegion.GLOBAL.name && prefs.globalAlertsEnabled ->
                    "Global Flash"
                else -> null
            } ?: continue

            alertLogDao.insertAlert(
                AlertLogEntity(
                    articleId = article.id,
                    title = article.title,
                    sourceName = article.sourceName,
                    reason = reason,
                    region = article.region,
                    triggeredAt = System.currentTimeMillis()
                )
            )
            NewsNotificationHelper.showArticleNotification(context, article, reason)
            fired++
        }
        return fired
    }

    suspend fun toggleBookmark(article: ArticleEntity) = withContext(Dispatchers.IO) {
        val next = !article.isBookmarked
        newsDao.setBookmarked(article.id, next)
        if (next && !article.isOfflineReady && networkMonitor.isOnline.value) {
            cacheSingleArticleBody(article)
        }
        if (Firebase.auth.currentUser != null) {
            if (next) {
                val fresh = newsDao.getArticleById(article.id) ?: article.copy(isBookmarked = true)
                cloudSyncRepository.saveArticle(fresh)
            } else {
                cloudSyncRepository.removeSavedArticle(article.id)
            }
        }
    }

    suspend fun markRead(articleId: String) = withContext(Dispatchers.IO) {
        newsDao.markRead(articleId)
    }

    suspend fun ensureFullContent(articleId: String): Boolean = withContext(Dispatchers.IO) {
        val article = newsDao.getArticleById(articleId) ?: return@withContext false
        if (article.isOfflineReady && !article.fullContent.isNullOrBlank()) return@withContext true
        if (!networkMonitor.isOnline.value) return@withContext false
        cacheSingleArticleBody(article)
    }

    private suspend fun cacheSingleArticleBody(article: ArticleEntity): Boolean {
        val body = feedClient.contentFetcher.fetchReadableArticle(article.url) ?: return false
        val sizeBytes = (body.toByteArray().size + article.summary.toByteArray().size + article.title.toByteArray().size).toLong()
        newsDao.saveFullContent(article.id, body, sizeBytes)
        return true
    }

    private suspend fun prefetchArticleBodies(articles: List<ArticleEntity>): Int = supervisorScope {
        articles.map { article ->
            async {
                if (cacheSingleArticleBody(article)) 1 else 0
            }
        }.awaitAll().sum()
    }

    suspend fun downloadOfflineEdition(limit: Int = 18): Int = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnline.value) return@withContext 0
        val pending = newsDao.getArticlesNeedingOfflineBody(limit)
        if (pending.isEmpty()) return@withContext 0
        // Fetch in small parallel batches to stay gentle on bandwidth
        var total = 0
        pending.chunked(6).forEach { batch ->
            total += prefetchArticleBodies(batch)
        }
        total
    }

    suspend fun clearUnsavedCache() = withContext(Dispatchers.IO) {
        newsDao.clearUnsavedFullContent()
        newsDao.clearUnsavedCache()
    }

    suspend fun markAllAlertsRead() = withContext(Dispatchers.IO) {
        alertLogDao.markAllRead()
    }

    suspend fun clearAlertLogs() = withContext(Dispatchers.IO) {
        alertLogDao.clearAll()
    }

    suspend fun sendTestAlert(): Boolean = withContext(Dispatchers.IO) {
        val latest = newsDao.getRecentArticles().firstOrNull { it.region == NewsRegion.NIGERIA.name }
            ?: newsDao.getRecentArticles().firstOrNull()
        val shown = NewsNotificationHelper.showTestNotification(context, latest)
        if (shown) {
            alertLogDao.insertAlert(
                AlertLogEntity(
                    articleId = latest?.id ?: "",
                    title = latest?.title ?: "Live push notifications are active for Nigerian & global news.",
                    sourceName = latest?.sourceName ?: "NaijaPulse Alert Engine",
                    reason = "Test Alert",
                    region = latest?.region ?: NewsRegion.NIGERIA.name,
                    triggeredAt = System.currentTimeMillis()
                )
            )
        }
        shown
    }
}
