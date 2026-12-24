package com.example

import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.notifications.NewsNotificationHelper
import com.example.ui.ArticleAiSummaryState
import com.example.ui.MainViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.components.QuickTourOverlay
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.ArticleReaderScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.OfflineScreen
import com.example.ui.screens.TrendsScreen
import com.example.ui.theme.NaijaPulseTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow

private object Routes {
    const val FEED = "feed"
    const val TRENDS = "trends"
    const val OFFLINE = "offline"
    const val ALERTS = "alerts"
    const val READER = "reader/{articleId}"

    fun reader(articleId: String): String = "reader/$articleId"
}

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    private val pendingArticleId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before setContent, ViewModel access, or any Firebase operation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        extractDeepLinkArticle(intent)

        setContent {
            val auth = remember { Firebase.auth }
            var currentUser by remember { mutableStateOf(auth.currentUser) }
            var showQuickTour by remember { mutableStateOf(false) }
            val deepLinkArticleId by pendingArticleId.collectAsStateWithLifecycle()

            DisposableEffect(auth) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }

            val user = currentUser
            if (user == null) {
                val systemDark = isSystemInDarkTheme()
                NaijaPulseTheme(darkThemeOverride = systemDark) {
                    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                        AuthScreen(
                            onAuthSuccess = { isNewUser, fromSignUp ->
                                // Show quick tour strictly after Create Account (not Login).
                                showQuickTour = fromSignUp || isNewUser
                                currentUser = auth.currentUser
                            },
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            } else {
                val uid = user.uid
                key(uid) {
                    val scopedViewModel: MainViewModel = viewModel(
                        key = uid,
                        factory = MainViewModel.factory(application, uid)
                    )
                    val preferences by scopedViewModel.preferences.collectAsStateWithLifecycle()
                    val systemDark = isSystemInDarkTheme()
                    val effectiveDark = preferences.darkThemeOverride ?: systemDark

                    NaijaPulseTheme(darkThemeOverride = effectiveDark) {
                        NaijaPulseRoot(
                            viewModel = scopedViewModel,
                            userDisplayName = user.displayName.orEmpty(),
                            userEmail = user.email,
                            isDarkTheme = effectiveDark,
                            showQuickTour = showQuickTour,
                            onDismissQuickTour = {
                                showQuickTour = false
                                scopedViewModel.markTourCompleted()
                            },
                            onReplayQuickTour = {
                                showQuickTour = true
                            },
                            deepLinkArticleId = deepLinkArticleId,
                            onConsumeDeepLink = { pendingArticleId.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLinkArticle(intent)
    }

    private fun extractDeepLinkArticle(intent: Intent?) {
        val id = intent?.getStringExtra(NewsNotificationHelper.EXTRA_ARTICLE_ID)
        if (!id.isNullOrBlank()) {
            pendingArticleId.value = id
            intent.removeExtra(NewsNotificationHelper.EXTRA_ARTICLE_ID)
        }
    }
}

@Composable
private fun NaijaPulseRoot(
    viewModel: MainViewModel,
    userDisplayName: String,
    userEmail: String?,
    isDarkTheme: Boolean,
    showQuickTour: Boolean,
    onDismissQuickTour: () -> Unit,
    onReplayQuickTour: () -> Unit,
    deepLinkArticleId: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val unreadAlertCount by viewModel.unreadAlertCount.collectAsStateWithLifecycle()

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    LaunchedEffect(deepLinkArticleId) {
        val target = deepLinkArticleId
        if (!target.isNullOrBlank()) {
            navController.navigate(Routes.reader(target))
            onConsumeDeepLink()
        }
    }

    val tabs = remember {
        listOf(
            BottomNavTab(
                route = Routes.FEED,
                labelRes = R.string.nav_feed,
                selectedIcon = Icons.Filled.Newspaper,
                unselectedIcon = Icons.Outlined.Newspaper,
                testTag = "nav_tab_feed"
            ),
            BottomNavTab(
                route = Routes.TRENDS,
                labelRes = R.string.nav_trends,
                selectedIcon = Icons.Filled.TrendingUp,
                unselectedIcon = Icons.Outlined.TrendingUp,
                testTag = "nav_tab_trends"
            ),
            BottomNavTab(
                route = Routes.OFFLINE,
                labelRes = R.string.nav_offline,
                selectedIcon = Icons.Filled.Bookmark,
                unselectedIcon = Icons.Outlined.BookmarkBorder,
                testTag = "nav_tab_offline"
            ),
            BottomNavTab(
                route = Routes.ALERTS,
                labelRes = R.string.nav_alerts,
                selectedIcon = Icons.Filled.Notifications,
                unselectedIcon = Icons.Outlined.Notifications,
                testTag = "nav_tab_alerts"
            )
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isReaderScreen = currentDestination?.route?.startsWith("reader/") == true

    LaunchedEffect(currentDestination?.route) {
        if (currentDestination?.route == Routes.ALERTS && unreadAlertCount > 0) {
            viewModel.markAllAlertsRead()
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isReaderScreen && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 0.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab.route == Routes.ALERTS && unreadAlertCount > 0) {
                                                Badge { Text(unreadAlertCount.coerceAtMost(9).toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (!isReaderScreen && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.windowInsetsPadding(WindowInsets(0))
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab.route == Routes.ALERTS && unreadAlertCount > 0) {
                                                Badge { Text(unreadAlertCount.coerceAtMost(9).toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.FEED
                    ) {
                        composable(Routes.FEED) {
                            val articles by viewModel.filteredFeedArticles.collectAsStateWithLifecycle()
                            val breaking by viewModel.breakingArticles.collectAsStateWithLifecycle()
                            val filter by viewModel.feedFilter.collectAsStateWithLifecycle()
                            val fxSnapshot by viewModel.fxSnapshot.collectAsStateWithLifecycle()
                            val isRefreshingFx by viewModel.isRefreshingFx.collectAsStateWithLifecycle()
                            val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
                            val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
                            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
                            val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
                            val assistantStreaming by viewModel.assistantStreamingText.collectAsStateWithLifecycle()
                            val isAssistantLoading by viewModel.isAssistantLoading.collectAsStateWithLifecycle()

                            FeedScreen(
                                articles = articles,
                                breakingArticles = breaking,
                                filterState = filter,
                                fxSnapshot = fxSnapshot,
                                isRefreshingFx = isRefreshingFx,
                                isOnline = isOnline,
                                isRefreshing = isRefreshing,
                                isDarkTheme = isDarkTheme,
                                lastSyncTimestamp = prefs.lastSyncTimestamp,
                                lastSucceededSources = prefs.lastSucceededSources,
                                assistantMessages = assistantMessages,
                                assistantStreamingText = assistantStreaming,
                                isAssistantLoading = isAssistantLoading,
                                onRefresh = { viewModel.refreshNow(isUserInitiated = true) },
                                onRefreshFx = { viewModel.refreshFxRates(showToast = true) },
                                onSendAssistantQuestion = viewModel::sendAssistantQuestion,
                                onClearAssistantChat = viewModel::clearAssistantChat,
                                onSelectRegion = viewModel::setRegion,
                                onSelectCategory = viewModel::setCategory,
                                onSearchQueryChange = viewModel::setSearchQuery,
                                onClearTrendFilter = { viewModel.filterByTrend(null) },
                                onToggleTheme = { viewModel.toggleTheme(isDarkTheme) },
                                onArticleClick = { article -> navController.navigate(Routes.reader(article.id)) },
                                onToggleBookmark = viewModel::toggleBookmark
                            )
                        }

                        composable(Routes.TRENDS) {
                            val trends by viewModel.trends.collectAsStateWithLifecycle()
                            val region by viewModel.trendsRegion.collectAsStateWithLifecycle()
                            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
                            val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

                            TrendsScreen(
                                trends = trends,
                                selectedRegion = region,
                                watchedKeywords = prefs.watchKeywords,
                                isRefreshing = isRefreshing,
                                onSelectRegion = viewModel::setTrendsRegion,
                                onRefresh = { viewModel.refreshNow(isUserInitiated = true) },
                                onTrendClick = { topic ->
                                    viewModel.filterByTrend(topic.displayKeyword)
                                    navigateToTab(Routes.FEED)
                                },
                                onToggleWatchKeyword = { kw ->
                                    if (prefs.watchKeywords.any { it.equals(kw, ignoreCase = true) }) {
                                        val exact = prefs.watchKeywords.first { it.equals(kw, ignoreCase = true) }
                                        viewModel.removeWatchKeyword(exact)
                                    } else {
                                        viewModel.addWatchKeyword(kw)
                                    }
                                }
                            )
                        }

                        composable(Routes.OFFLINE) {
                            val offlineArticles by viewModel.offlineArticles.collectAsStateWithLifecycle()
                            val stats by viewModel.storageStats.collectAsStateWithLifecycle()
                            val query by viewModel.offlineSearchQuery.collectAsStateWithLifecycle()
                            val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
                            val isDownloading by viewModel.isDownloadingEdition.collectAsStateWithLifecycle()

                            OfflineScreen(
                                offlineArticles = offlineArticles,
                                storageStats = stats,
                                searchQuery = query,
                                isOnline = isOnline,
                                isDownloadingEdition = isDownloading,
                                onSearchQueryChange = viewModel::setOfflineSearchQuery,
                                onDownloadEdition = viewModel::downloadOfflineEdition,
                                onClearUnsavedCache = viewModel::clearUnsavedCache,
                                onArticleClick = { article -> navController.navigate(Routes.reader(article.id)) },
                                onToggleBookmark = viewModel::toggleBookmark
                            )
                        }

                        composable(Routes.ALERTS) {
                            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
                            val logs by viewModel.alertLogs.collectAsStateWithLifecycle()
                            val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
                            val isAccountBusy by viewModel.isAccountBusy.collectAsStateWithLifecycle()
                            val accountActionError by viewModel.accountActionError.collectAsStateWithLifecycle()

                            AlertsScreen(
                                preferences = prefs,
                                alertLogs = logs,
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                cloudSyncState = cloudSyncState,
                                isAccountBusy = isAccountBusy,
                                accountActionError = accountActionError,
                                onClearAccountError = viewModel::clearAccountActionError,
                                onSignOut = { viewModel.signOut(credentialManager) },
                                onDeleteAccount = { viewModel.deleteAccountAndData(credentialManager) },
                                onToggleNigeriaAlerts = viewModel::setNigeriaAlerts,
                                onToggleGlobalAlerts = viewModel::setGlobalAlerts,
                                onToggleTrendAlerts = viewModel::setTrendAlerts,
                                onToggleAutoCache = viewModel::setAutoCacheOffline,
                                onToggleWifiOnly = viewModel::setWifiOnlyDownload,
                                onSelectInterval = viewModel::setSyncInterval,
                                onAddKeyword = viewModel::addWatchKeyword,
                                onRemoveKeyword = viewModel::removeWatchKeyword,
                                onSendTestAlert = viewModel::sendTestAlert,
                                onClearAlertLogs = viewModel::clearAlertLogs,
                                onAlertArticleClick = { articleId ->
                                    navController.navigate(Routes.reader(articleId))
                                },
                                onReplayQuickTour = {
                                    navigateToTab(Routes.FEED)
                                    onReplayQuickTour()
                                }
                            )
                        }

                        composable(
                            route = Routes.READER,
                            arguments = listOf(navArgument("articleId") { type = NavType.StringType })
                        ) { entry ->
                            val articleId = entry.arguments?.getString("articleId") ?: ""
                            val articleFlow = remember(articleId) { viewModel.observeArticle(articleId) }
                            val article by articleFlow.collectAsStateWithLifecycle(initialValue = null)
                            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
                            val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
                            val isFetchingBody by viewModel.isFetchingArticleBody.collectAsStateWithLifecycle()
                            val summaryMap by viewModel.articleSummaryStates.collectAsStateWithLifecycle()
                            val followUpMap by viewModel.articleFollowUpMessages.collectAsStateWithLifecycle()
                            val streamingMap by viewModel.articleFollowUpStreaming.collectAsStateWithLifecycle()
                            val loadingSet by viewModel.articleFollowUpLoading.collectAsStateWithLifecycle()

                            ArticleReaderScreen(
                                article = article,
                                preferences = prefs,
                                isOnline = isOnline,
                                isFetchingBody = isFetchingBody,
                                aiSummaryState = summaryMap[articleId] ?: ArticleAiSummaryState.Idle,
                                followUpMessages = followUpMap[articleId].orEmpty(),
                                streamingFollowUp = streamingMap[articleId],
                                isFollowUpLoading = articleId in loadingSet,
                                onOpen = { viewModel.onOpenArticle(articleId) },
                                onEnsureAiSummary = { target, force -> viewModel.ensureArticleAiSummary(target, force) },
                                onAskFollowUp = { target, q -> viewModel.askArticleFollowUp(target, q) },
                                onBack = { navController.popBackStack() },
                                onToggleBookmark = viewModel::toggleBookmark,
                                onDownloadFullOffline = viewModel::saveFullArticleOffline,
                                onAdjustFontScale = viewModel::adjustFontScale,
                                onSetUseSerifBody = viewModel::setUseSerifBody
                            )
                        }
                    }
                }
            }
        }

        if (showQuickTour) {
            QuickTourOverlay(onFinish = onDismissQuickTour)
        }
    }
}
