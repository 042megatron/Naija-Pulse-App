package com.example.ui

import android.app.Application
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.NaijaPulseApp
import com.example.ai.AiChatMessage
import com.example.data.local.AlertLogEntity
import com.example.data.local.ArticleEntity
import com.example.data.model.NewsCategory
import com.example.data.model.NewsRegion
import com.example.data.model.TrendTopic
import com.example.data.prefs.ReaderPreferences
import com.example.data.remote.FxRatesSnapshot
import com.example.notifications.NewsSyncWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class FeedFilterState(
    val region: NewsRegion = NewsRegion.ALL,
    val category: NewsCategory = NewsCategory.TOP,
    val searchQuery: String = "",
    val activeTrendKeyword: String? = null
)

data class OfflineStorageStats(
    val totalCachedCount: Int = 0,
    val offlineSavedCount: Int = 0,
    val totalSavedBytes: Long = 0L
)

sealed interface ArticleAiSummaryState {
    data object Idle : ArticleAiSummaryState
    data object Loading : ArticleAiSummaryState
    data class Streaming(val text: String) : ArticleAiSummaryState
    data class Success(val text: String) : ArticleAiSummaryState
    data class Error(val message: String) : ArticleAiSummaryState
}

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Synced(val savedCount: Int) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

class MainViewModel(
    application: Application,
    private val activeUserId: String
) : AndroidViewModel(application) {
    private val app = application as NaijaPulseApp
    private val repository = app.container.repository
    private val cloudSyncRepository = app.container.cloudSyncRepository
    private val prefsStore = app.container.preferencesStore
    private val aiService = app.container.aiService

    private var cloudSyncJobs: MutableList<Job> = mutableListOf()

    private val _cloudSyncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    private val _isAccountBusy = MutableStateFlow(false)
    val isAccountBusy: StateFlow<Boolean> = _isAccountBusy.asStateFlow()

    private val _accountActionError = MutableStateFlow<String?>(null)
    val accountActionError: StateFlow<String?> = _accountActionError.asStateFlow()

    val isOnline: StateFlow<Boolean> = app.container.networkMonitor.isOnline

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isDownloadingEdition = MutableStateFlow(false)
    val isDownloadingEdition: StateFlow<Boolean> = _isDownloadingEdition.asStateFlow()

    private val _isFetchingArticleBody = MutableStateFlow(false)
    val isFetchingArticleBody: StateFlow<Boolean> = _isFetchingArticleBody.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Live FX Rates State
    private val _fxSnapshot = MutableStateFlow<FxRatesSnapshot?>(null)
    val fxSnapshot: StateFlow<FxRatesSnapshot?> = _fxSnapshot.asStateFlow()

    private val _isRefreshingFx = MutableStateFlow(false)
    val isRefreshingFx: StateFlow<Boolean> = _isRefreshingFx.asStateFlow()

    // Global Home AI Assistant State
    private val _assistantMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val assistantMessages: StateFlow<List<AiChatMessage>> = _assistantMessages.asStateFlow()

    private val _assistantStreamingText = MutableStateFlow<String?>(null)
    val assistantStreamingText: StateFlow<String?> = _assistantStreamingText.asStateFlow()

    private val _isAssistantLoading = MutableStateFlow(false)
    val isAssistantLoading: StateFlow<Boolean> = _isAssistantLoading.asStateFlow()

    // Per-Article AI Summary & Follow-up State
    private val _articleSummaryStates = MutableStateFlow<Map<String, ArticleAiSummaryState>>(emptyMap())
    val articleSummaryStates: StateFlow<Map<String, ArticleAiSummaryState>> = _articleSummaryStates.asStateFlow()

    private val _articleFollowUpMessages = MutableStateFlow<Map<String, List<AiChatMessage>>>(emptyMap())
    val articleFollowUpMessages: StateFlow<Map<String, List<AiChatMessage>>> = _articleFollowUpMessages.asStateFlow()

    private val _articleFollowUpStreaming = MutableStateFlow<Map<String, String>>(emptyMap())
    val articleFollowUpStreaming: StateFlow<Map<String, String>> = _articleFollowUpStreaming.asStateFlow()

    private val _articleFollowUpLoading = MutableStateFlow<Set<String>>(emptySet())
    val articleFollowUpLoading: StateFlow<Set<String>> = _articleFollowUpLoading.asStateFlow()

    private val _feedFilter = MutableStateFlow(FeedFilterState())
    val feedFilter: StateFlow<FeedFilterState> = _feedFilter.asStateFlow()

    private val _offlineSearchQuery = MutableStateFlow("")
    val offlineSearchQuery: StateFlow<String> = _offlineSearchQuery.asStateFlow()

    private val _trendsRegion = MutableStateFlow(NewsRegion.ALL)
    val trendsRegion: StateFlow<NewsRegion> = _trendsRegion.asStateFlow()

    val preferences: StateFlow<ReaderPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReaderPreferences())

    val allArticles: StateFlow<List<ArticleEntity>> = repository.allArticles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredFeedArticles: StateFlow<List<ArticleEntity>> = combine(
        allArticles,
        _feedFilter
    ) { articles, filter ->
        val query = filter.searchQuery.trim().lowercase()
        val trend = filter.activeTrendKeyword?.trim()?.lowercase()
        articles.filter { article ->
            val regionMatch = filter.region == NewsRegion.ALL || article.region == filter.region.name
            val categoryMatch = filter.category == NewsCategory.TOP || article.category == filter.category.name
            val queryMatch = query.isEmpty() ||
                article.title.lowercase().contains(query) ||
                article.summary.lowercase().contains(query) ||
                article.sourceName.lowercase().contains(query)
            val trendMatch = trend.isNullOrEmpty() ||
                article.title.lowercase().contains(trend) ||
                article.summary.lowercase().contains(trend)
            regionMatch && categoryMatch && queryMatch && trendMatch
        }.sortedWith(
            // Favor fresh Nigerian headlines gently when viewing ALL + TOP
            if (filter.region == NewsRegion.ALL && filter.category == NewsCategory.TOP && query.isEmpty() && trend == null) {
                compareByDescending<ArticleEntity> {
                    val recencyBucket = it.publishedAt / (2L * 3_600_000L) // 2-hour freshness buckets
                    recencyBucket * 10 + (if (it.region == NewsRegion.NIGERIA.name) 3 else 0) + (if (it.isBreaking) 4 else 0)
                }.thenByDescending { it.publishedAt }
            } else {
                compareByDescending { it.publishedAt }
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val breakingArticles: StateFlow<List<ArticleEntity>> = allArticles
        .combine(_feedFilter) { articles, filter ->
            articles.filter {
                it.isBreaking && (filter.region == NewsRegion.ALL || it.region == filter.region.name)
            }.take(8)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trends: StateFlow<List<TrendTopic>> = combine(
        repository.trends,
        _trendsRegion
    ) { allTrends, region ->
        when (region) {
            NewsRegion.ALL -> allTrends
            else -> allTrends.filter { it.region == region }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineArticles: StateFlow<List<ArticleEntity>> = combine(
        repository.offlineArticles,
        _offlineSearchQuery
    ) { list, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) list else list.filter {
            it.title.lowercase().contains(q) ||
                it.summary.lowercase().contains(q) ||
                it.sourceName.lowercase().contains(q)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storageStats: StateFlow<OfflineStorageStats> = combine(
        repository.totalCachedCount,
        repository.offlineSavedCount,
        repository.totalSavedBytes
    ) { total, saved, bytes ->
        OfflineStorageStats(total, saved, bytes)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OfflineStorageStats())

    val alertLogs: StateFlow<List<AlertLogEntity>> = repository.alertLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadAlertCount: StateFlow<Int> = repository.unreadAlertCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch {
            val cached = repository.loadCachedFxRates()
            if (cached != null) _fxSnapshot.value = cached
            refreshFxRates()
        }
        refreshNow(isUserInitiated = false)
        startCloudSync()
    }

    private fun startCloudSync() {
        val uid = activeUserId
        if (uid.isBlank()) return
        cancelCloudSync()
        _cloudSyncState.value = CloudSyncState.Syncing

        val profileSetupJob = viewModelScope.launch {
            val defaultKeywords = prefsStore.current().watchKeywords
            cloudSyncRepository.ensureUserProfile(defaultKeywords)
                .onFailure { err ->
                    Log.w("MainViewModel", "Profile ensure failed: ${err.message}")
                }

            var hasSyncedSavedOnce = false
            val savedJob = viewModelScope.launch {
                try {
                    cloudSyncRepository.observeSavedArticles(uid).collect { cloudSaved ->
                        repository.mergeCloudSavedArticles(
                            cloudArticles = cloudSaved,
                            pushLocalOnlyBookmarks = !hasSyncedSavedOnce
                        )
                        hasSyncedSavedOnce = true
                        _cloudSyncState.value = CloudSyncState.Synced(cloudSaved.size)
                    }
                } catch (e: Throwable) {
                    val firestoreError = generateSequence(e) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && e is CancellationException) throw e
                    _cloudSyncState.value = CloudSyncState.Error(
                        firestoreError?.localizedMessage ?: e.localizedMessage ?: "Cloud sync paused"
                    )
                }
            }
            cloudSyncJobs.add(savedJob)

            var restoredKeywordsOnce = false
            val profileJob = viewModelScope.launch {
                try {
                    cloudSyncRepository.observeUserProfile(uid).collect { profile ->
                        if (profile != null && !restoredKeywordsOnce && profile.watchKeywords.isNotEmpty()) {
                            restoredKeywordsOnce = true
                            prefsStore.replaceWatchKeywords(profile.watchKeywords.toSet())
                        }
                    }
                } catch (e: Throwable) {
                    val firestoreError = generateSequence(e) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && e is CancellationException) throw e
                    Log.w("MainViewModel", "Profile listener failed: ${e.message}")
                }
            }
            cloudSyncJobs.add(profileJob)
        }
        cloudSyncJobs.add(profileSetupJob)
    }

    private fun cancelCloudSync() {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs.clear()
    }

    fun clearAccountActionError() {
        _accountActionError.value = null
    }

    fun signOut(credentialManager: CredentialManager) {
        if (_isAccountBusy.value) return
        _isAccountBusy.value = true
        _accountActionError.value = null
        cancelCloudSync()
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    repository.clearLocalBookmarks()
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (e: Exception) {
                        Log.w("MainViewModel", "Clear credential state warning: ${e.message}")
                    }
                } finally {
                    Firebase.auth.signOut()
                    _isAccountBusy.value = false
                }
            }
        }
    }

    fun deleteAccountAndData(credentialManager: CredentialManager) {
        if (_isAccountBusy.value) return
        _isAccountBusy.value = true
        _accountActionError.value = null
        cancelCloudSync()
        viewModelScope.launch {
            try {
                val user = Firebase.auth.currentUser
                if (user == null) {
                    _accountActionError.value = "No active account found."
                    return@launch
                }
                // Step 1: Delete Firestore profile & saved articles while auth token is still valid.
                val deleteDataResult = cloudSyncRepository.deleteAllUserData()
                if (deleteDataResult.isFailure) {
                    _accountActionError.value = deleteDataResult.exceptionOrNull()?.localizedMessage
                        ?: "Could not remove saved cloud data. Please check your connection and try again."
                    startCloudSync()
                    return@launch
                }
                // Step 2: Delete Firebase Auth account (may require recent login).
                user.delete().await()
                // Step 3: Clear local bookmarks and credential state.
                withContext(NonCancellable) {
                    repository.clearLocalBookmarks()
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (e: Exception) {
                        Log.w("MainViewModel", "Clear credential state warning: ${e.message}")
                    }
                    Firebase.auth.signOut()
                }
            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                _accountActionError.value = "For your security, please sign out and sign back in with Google before deleting your account."
                startCloudSync()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _accountActionError.value = e.localizedMessage ?: "Account deletion failed. Please try again."
                startCloudSync()
            } finally {
                _isAccountBusy.value = false
            }
        }
    }

    override fun onCleared() {
        cancelCloudSync()
        super.onCleared()
    }

    fun observeArticle(id: String) = repository.observeArticle(id)

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun refreshFxRates(showToast: Boolean = false) {
        if (_isRefreshingFx.value) return
        viewModelScope.launch {
            _isRefreshingFx.value = true
            val result = repository.refreshFxRates()
            if (result != null) {
                _fxSnapshot.value = result
                if (showToast) {
                    _statusMessage.value = if (result.isCachedOffline) {
                        "Showing cached FX rates"
                    } else {
                        "Exchange rates updated"
                    }
                }
            } else if (showToast) {
                _statusMessage.value = "Could not refresh FX rates right now"
            }
            _isRefreshingFx.value = false
        }
    }

    fun refreshNow(isUserInitiated: Boolean = true) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            launch {
                val fx = repository.refreshFxRates()
                if (fx != null) _fxSnapshot.value = fx
            }
            val result = repository.refreshNews(allowNotifications = isUserInitiated)
            _isRefreshing.value = false
            if (isUserInitiated) {
                _statusMessage.value = when {
                    result.errorMessage != null -> result.errorMessage
                    result.newArticleCount > 0 -> "Updated · ${result.newArticleCount} new stories from ${result.succeededSources} sources"
                    else -> "All caught up · ${result.succeededSources} sources checked"
                }
            } else if (result.errorMessage != null && allArticles.value.isEmpty()) {
                _statusMessage.value = result.errorMessage
            }
        }
    }

    fun setRegion(region: NewsRegion) {
        _feedFilter.value = _feedFilter.value.copy(region = region)
    }

    fun setCategory(category: NewsCategory) {
        _feedFilter.value = _feedFilter.value.copy(category = category)
    }

    fun setSearchQuery(query: String) {
        _feedFilter.value = _feedFilter.value.copy(searchQuery = query)
    }

    fun filterByTrend(keyword: String?) {
        _feedFilter.value = _feedFilter.value.copy(
            activeTrendKeyword = keyword,
            region = NewsRegion.ALL,
            category = NewsCategory.TOP
        )
    }

    fun setTrendsRegion(region: NewsRegion) {
        _trendsRegion.value = region
    }

    fun setOfflineSearchQuery(query: String) {
        _offlineSearchQuery.value = query
    }

    fun toggleBookmark(article: ArticleEntity) {
        viewModelScope.launch {
            repository.toggleBookmark(article)
            _statusMessage.value = if (!article.isBookmarked) {
                "Saved for offline reading"
            } else {
                "Removed from saved shelf"
            }
        }
    }

    fun onOpenArticle(articleId: String) {
        viewModelScope.launch {
            repository.markRead(articleId)
            _isFetchingArticleBody.value = true
            repository.ensureFullContent(articleId)
            _isFetchingArticleBody.value = false
        }
    }

    fun saveFullArticleOffline(articleId: String) {
        viewModelScope.launch {
            _isFetchingArticleBody.value = true
            val ok = repository.ensureFullContent(articleId)
            _isFetchingArticleBody.value = false
            _statusMessage.value = if (ok) {
                "Full story cached for offline reading"
            } else {
                "Could not fetch full text — summary stays saved offline"
            }
        }
    }

    fun downloadOfflineEdition() {
        if (_isDownloadingEdition.value) return
        viewModelScope.launch {
            if (!isOnline.value) {
                _statusMessage.value = "Connect to Wi-Fi or mobile data to download full edition"
                return@launch
            }
            _isDownloadingEdition.value = true
            val savedCount = repository.downloadOfflineEdition(limit = 20)
            _isDownloadingEdition.value = false
            _statusMessage.value = if (savedCount > 0) {
                "Downloaded $savedCount full stories for offline reading"
            } else {
                "Latest stories are already cached offline"
            }
        }
    }

    fun clearUnsavedCache() {
        viewModelScope.launch {
            repository.clearUnsavedCache()
            _statusMessage.value = "Cleared unsaved cache · Bookmarks kept safe"
        }
    }

    fun toggleTheme(currentlyDark: Boolean) {
        viewModelScope.launch {
            prefsStore.setDarkThemeOverride(!currentlyDark)
        }
    }

    fun setUseSerifBody(useSerif: Boolean) {
        viewModelScope.launch { prefsStore.setUseSerifBody(useSerif) }
    }

    fun adjustFontScale(delta: Float) {
        viewModelScope.launch {
            val next = (preferences.value.readerFontScale + delta).coerceIn(0.85f, 1.45f)
            prefsStore.setFontScale(next)
        }
    }

    fun setNigeriaAlerts(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setNigeriaAlerts(enabled) }
    }

    fun setGlobalAlerts(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setGlobalAlerts(enabled) }
    }

    fun setTrendAlerts(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setTrendAlerts(enabled) }
    }

    fun setAutoCacheOffline(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setAutoCacheOffline(enabled) }
    }

    fun setWifiOnlyDownload(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setWifiOnlyDownload(enabled)
            NewsSyncWorker.schedule(app, preferences.value.syncIntervalMinutes, enabled)
        }
    }

    fun setSyncInterval(minutes: Int) {
        viewModelScope.launch {
            prefsStore.setSyncIntervalMinutes(minutes)
            NewsSyncWorker.schedule(app, minutes, preferences.value.wifiOnlyDownload)
            _statusMessage.value = "Background check set to every ${formatInterval(minutes)}"
        }
    }

    fun addWatchKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.length < 2) return
        viewModelScope.launch {
            prefsStore.addWatchKeyword(trimmed)
            val updated = prefsStore.current().watchKeywords
            repository.syncKeywordsToCloud(updated)
            _statusMessage.value = "Watching \"$trimmed\" for push alerts"
        }
    }

    fun removeWatchKeyword(keyword: String) {
        viewModelScope.launch {
            prefsStore.removeWatchKeyword(keyword)
            val updated = prefsStore.current().watchKeywords
            repository.syncKeywordsToCloud(updated)
        }
    }

    fun markTourCompleted() {
        viewModelScope.launch {
            prefsStore.setHasCompletedTour(true)
        }
    }

    fun sendTestAlert() {
        viewModelScope.launch {
            val sent = repository.sendTestAlert()
            _statusMessage.value = if (sent) {
                "Test push notification sent"
            } else {
                "Allow notifications to receive breaking alerts"
            }
        }
    }

    fun markAllAlertsRead() {
        viewModelScope.launch { repository.markAllAlertsRead() }
    }

    fun clearAlertLogs() {
        viewModelScope.launch { repository.clearAlertLogs() }
    }

    // ---- AI Assistant (Home Page Global & African News + App Help) ----
    fun sendAssistantQuestion(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty() || _isAssistantLoading.value) return

        val priorHistory = _assistantMessages.value
        _assistantMessages.value = priorHistory + AiChatMessage(isUser = true, text = question)
        _isAssistantLoading.value = true
        _assistantStreamingText.value = null

        viewModelScope.launch {
            try {
                val reply = aiService.streamGlobalAssistant(
                    recentArticles = allArticles.value,
                    fxSnapshot = _fxSnapshot.value,
                    history = priorHistory,
                    question = question,
                    onChunk = { partial ->
                        _assistantStreamingText.value = partial
                    }
                )
                if (reply.isNotBlank()) {
                    _assistantMessages.value = _assistantMessages.value + AiChatMessage(isUser = false, text = reply)
                } else {
                    _assistantMessages.value = _assistantMessages.value + AiChatMessage(
                        isUser = false,
                        text = "I didn't receive a response. Please try asking again.",
                        isError = true
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("MainViewModel", "Assistant chat timed out", e)
                _assistantMessages.value = _assistantMessages.value + AiChatMessage(
                    isUser = false,
                    text = "Request timed out. Please check your connection and try again.",
                    isError = true
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MainViewModel", "Assistant chat failed", e)
                _assistantMessages.value = _assistantMessages.value + AiChatMessage(
                    isUser = false,
                    text = e.localizedMessage ?: "Unable to reach AI assistant right now.",
                    isError = true
                )
            } finally {
                _assistantStreamingText.value = null
                _isAssistantLoading.value = false
            }
        }
    }

    fun clearAssistantChat() {
        _assistantMessages.value = emptyList()
        _assistantStreamingText.value = null
    }

    // ---- Per-Article AI Quick Brief & Follow-up Q&A ----
    fun ensureArticleAiSummary(article: ArticleEntity, forceRegenerate: Boolean = false) {
        val currentState = _articleSummaryStates.value[article.id]
        if (!forceRegenerate && currentState is ArticleAiSummaryState.Success) return
        if (currentState is ArticleAiSummaryState.Loading || currentState is ArticleAiSummaryState.Streaming) return

        val cachedSummary = article.aiSummary
        if (!forceRegenerate && !cachedSummary.isNullOrBlank()) {
            _articleSummaryStates.value = _articleSummaryStates.value + (article.id to ArticleAiSummaryState.Success(cachedSummary))
            return
        }

        if (!isOnline.value) {
            _articleSummaryStates.value = _articleSummaryStates.value + (
                article.id to ArticleAiSummaryState.Error("Offline mode — connect briefly to generate an AI brief.")
            )
            return
        }

        _articleSummaryStates.value = _articleSummaryStates.value + (article.id to ArticleAiSummaryState.Loading)

        viewModelScope.launch {
            try {
                val summary = aiService.streamArticleSummary(
                    article = article,
                    onChunk = { partial ->
                        if (partial.isNotBlank()) {
                            _articleSummaryStates.value = _articleSummaryStates.value + (
                                article.id to ArticleAiSummaryState.Streaming(partial)
                            )
                        }
                    }
                )
                if (summary.isNotBlank()) {
                    _articleSummaryStates.value = _articleSummaryStates.value + (
                        article.id to ArticleAiSummaryState.Success(summary)
                    )
                    repository.saveAiSummary(article.id, summary)
                } else {
                    _articleSummaryStates.value = _articleSummaryStates.value + (
                        article.id to ArticleAiSummaryState.Error("AI returned an empty summary.")
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("MainViewModel", "Article summary timed out", e)
                _articleSummaryStates.value = _articleSummaryStates.value + (
                    article.id to ArticleAiSummaryState.Error("Summary timed out. Tap retry to try again.")
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MainViewModel", "Article summary failed", e)
                _articleSummaryStates.value = _articleSummaryStates.value + (
                    article.id to ArticleAiSummaryState.Error(
                        e.localizedMessage ?: "Could not generate AI summary right now."
                    )
                )
            }
        }
    }

    fun askArticleFollowUp(article: ArticleEntity, rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty() || article.id in _articleFollowUpLoading.value) return

        val prior = _articleFollowUpMessages.value[article.id].orEmpty()
        _articleFollowUpMessages.value = _articleFollowUpMessages.value + (
            article.id to (prior + AiChatMessage(isUser = true, text = question))
        )
        _articleFollowUpLoading.value = _articleFollowUpLoading.value + article.id

        viewModelScope.launch {
            try {
                val reply = aiService.streamArticleFollowUp(
                    article = article,
                    history = prior,
                    question = question,
                    onChunk = { partial ->
                        _articleFollowUpStreaming.value = _articleFollowUpStreaming.value + (article.id to partial)
                    }
                )
                val updated = _articleFollowUpMessages.value[article.id].orEmpty() + if (reply.isNotBlank()) {
                    AiChatMessage(isUser = false, text = reply)
                } else {
                    AiChatMessage(isUser = false, text = "No response received. Please retry.", isError = true)
                }
                _articleFollowUpMessages.value = _articleFollowUpMessages.value + (article.id to updated)
            } catch (e: TimeoutCancellationException) {
                Log.e("MainViewModel", "Article follow-up timed out", e)
                val updated = _articleFollowUpMessages.value[article.id].orEmpty() + AiChatMessage(
                    isUser = false,
                    text = "Request timed out. Please try again.",
                    isError = true
                )
                _articleFollowUpMessages.value = _articleFollowUpMessages.value + (article.id to updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MainViewModel", "Article follow-up failed", e)
                val updated = _articleFollowUpMessages.value[article.id].orEmpty() + AiChatMessage(
                    isUser = false,
                    text = e.localizedMessage ?: "Unable to answer right now.",
                    isError = true
                )
                _articleFollowUpMessages.value = _articleFollowUpMessages.value + (article.id to updated)
            } finally {
                _articleFollowUpStreaming.value = _articleFollowUpStreaming.value - article.id
                _articleFollowUpLoading.value = _articleFollowUpLoading.value - article.id
            }
        }
    }

    private fun formatInterval(minutes: Int): String {
        return if (minutes >= 60) "${minutes / 60} hr" else "$minutes min"
    }

    companion object {
        fun factory(application: Application, userId: String): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(application, userId) as T
                }
            }
        }
    }
}
