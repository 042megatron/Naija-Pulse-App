package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiChatMessage
import com.example.data.local.ArticleEntity
import com.example.data.model.NewsCategory
import com.example.data.model.NewsRegion
import com.example.data.remote.FxRatesSnapshot
import com.example.ui.FeedFilterState
import com.example.ui.components.AiAssistantBottomSheet
import com.example.ui.components.CompactStoryRow
import com.example.ui.components.FxRatesBottomSheet
import com.example.ui.components.HeroStoryCard
import com.example.ui.components.LiveFxTickerBar
import com.example.ui.components.LivePulsePill
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.LocalEditorialColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    articles: List<ArticleEntity>,
    breakingArticles: List<ArticleEntity>,
    filterState: FeedFilterState,
    fxSnapshot: FxRatesSnapshot?,
    isRefreshingFx: Boolean,
    isOnline: Boolean,
    isRefreshing: Boolean,
    isDarkTheme: Boolean,
    lastSyncTimestamp: Long,
    lastSucceededSources: Int,
    assistantMessages: List<AiChatMessage>,
    assistantStreamingText: String?,
    isAssistantLoading: Boolean,
    onRefresh: () -> Unit,
    onRefreshFx: () -> Unit,
    onSendAssistantQuestion: (String) -> Unit,
    onClearAssistantChat: () -> Unit,
    onSelectRegion: (NewsRegion) -> Unit,
    onSelectCategory: (NewsCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearTrendFilter: () -> Unit,
    onToggleTheme: () -> Unit,
    onArticleClick: (ArticleEntity) -> Unit,
    onToggleBookmark: (ArticleEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalEditorialColors.current
    var searchExpanded by remember { mutableStateOf(false) }
    var showFxSheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    val todayLabel = remember {
        SimpleDateFormat("EEE, MMM d", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Editorial Masthead (Logo & Actions on top)
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 820.dp)
                            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.brand_masthead),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1
                                )
                                if (isOnline) {
                                    LivePulsePill()
                                }
                            }
                            Text(
                                text = "$todayLabel · ${stringResource(R.string.brand_tagline)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    searchExpanded = !searchExpanded
                                    if (!searchExpanded) onSearchQueryChange("")
                                },
                                modifier = Modifier.testTag("feed_search_toggle")
                            ) {
                                Icon(
                                    imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = stringResource(R.string.action_search),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("feed_refresh_button")
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.action_refresh),
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("feed_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = stringResource(R.string.action_theme_toggle),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = searchExpanded) {
                        OutlinedTextField(
                            value = filterState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text(stringResource(R.string.search_news_hint)) },
                            singleLine = true,
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (filterState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSearchQueryChange("") },
                                        modifier = Modifier.testTag("feed_clear_search")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.action_clear_search)
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, end = 8.dp, bottom = 4.dp)
                                .testTag("feed_search_input")
                        )
                    }
                }
                }
            }

            // Live Global FX Exchange Rate Ticker directly underneath the app logo
            HorizontalDivider(color = extended.hairline, thickness = 0.75.dp)
            LiveFxTickerBar(
                snapshot = fxSnapshot,
                isRefreshing = isRefreshingFx,
                onOpenSheet = { showFxSheet = true }
            )

            AnimatedVisibility(visible = !isOnline) {
                OfflineModeBanner()
            }

        // Region Selector + Category Tabs
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 820.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NewsRegion.entries.forEach { region ->
                    val selected = filterState.region == region
                    val bg = when {
                        selected && region == NewsRegion.NIGERIA -> extended.nigeriaAccent
                        selected && region == NewsRegion.GLOBAL -> extended.globalAccent
                        selected -> MaterialTheme.colorScheme.onBackground
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val fg = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectRegion(region) }
                            .testTag("region_tab_${region.name.lowercase()}"),
                        color = bg,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (region) {
                                    NewsRegion.NIGERIA -> "Nigeria Focus"
                                    NewsRegion.GLOBAL -> "Global"
                                    NewsRegion.ALL -> "All News"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(NewsCategory.entries) { category ->
                    val selected = filterState.category == category
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(category) },
                        label = {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = null,
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                    )
                }
            }

            // Active Trend Filter Pill
            AnimatedVisibility(visible = !filterState.activeTrendKeyword.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onClearTrendFilter)
                            .testTag("clear_trend_filter_chip")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Trend: ${filterState.activeTrendKeyword ?: ""}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear trend filter",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = extended.hairline, thickness = 0.75.dp)
        }

        // Pull-to-refresh Broadsheet Feed
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            if (articles.isEmpty()) {
                if (isRefreshing) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.syncing_banner),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    EmptyFeedPlaceholder(
                        hasActiveFilter = filterState.searchQuery.isNotBlank() ||
                            !filterState.activeTrendKeyword.isNullOrBlank() ||
                            filterState.category != NewsCategory.TOP,
                        onRetry = {
                            if (filterState.activeTrendKeyword != null) {
                                onClearTrendFilter()
                            } else if (filterState.searchQuery.isNotBlank()) {
                                onSearchQueryChange("")
                            } else if (filterState.category != NewsCategory.TOP) {
                                onSelectCategory(NewsCategory.TOP)
                            } else {
                                onRefresh()
                            }
                        }
                    )
                }
            } else {
                val heroArticle = articles.first()
                val restArticles = articles.drop(1)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 820.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    // Lead Broadsheet Hero
                    item(key = "hero_${heroArticle.id}") {
                        HeroStoryCard(
                            article = heroArticle,
                            onClick = { onArticleClick(heroArticle) },
                            onToggleBookmark = { onToggleBookmark(heroArticle) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }

                    // Breaking Dispatches Ticker Strip
                    if (breakingArticles.isNotEmpty() && filterState.searchQuery.isBlank() && filterState.activeTrendKeyword == null) {
                        item(key = "breaking_strip") {
                            Column(
                                modifier = Modifier.padding(bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(extended.breakingBadgeBg)
                                    )
                                    Text(
                                        text = "BREAKING DISPATCHES",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extended.breakingBadgeBg,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(breakingArticles, key = { "brk_${it.id}" }) { item ->
                                        Surface(
                                            modifier = Modifier
                                                .width(248.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onArticleClick(item) }
                                                .testTag("breaking_card_${item.id}"),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "${item.sourceName} · ${formatRelativeTime(item.publishedAt)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = extended.breakingBadgeBg,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                color = extended.hairline,
                                thickness = 0.75.dp,
                                modifier = Modifier.padding(top = 6.dp, start = 16.dp, end = 16.dp)
                            )
                        }
                    }

                    // Section Header
                    item(key = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    !filterState.activeTrendKeyword.isNullOrBlank() -> "Matching \"${filterState.activeTrendKeyword}\""
                                    filterState.region == NewsRegion.NIGERIA -> "Nigeria Edition"
                                    filterState.region == NewsRegion.GLOBAL -> "Global Desk"
                                    else -> "Latest Headlines"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${articles.size} stories",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(restArticles, key = { it.id }) { article ->
                        CompactStoryRow(
                            article = article,
                            onClick = { onArticleClick(article) },
                            onToggleBookmark = { onToggleBookmark(article) }
                        )
                    }

                    // Footer metadata
                    item(key = "footer") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp)
                                .padding(bottom = 64.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (lastSyncTimestamp > 0L) {
                                    "Synced ${formatRelativeTime(lastSyncTimestamp)} · $lastSucceededSources active sources"
                                } else {
                                    "Reading from local offline edition"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        }

        // Floating Ask AI button on Home Page
        ExtendedFloatingActionButton(
            onClick = { showAiSheet = true },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Ask NaijaPulse AI"
                )
            },
            text = { Text("Ask AI") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("home_ask_ai_button")
        )
    }

    if (showFxSheet) {
        FxRatesBottomSheet(
            snapshot = fxSnapshot,
            isRefreshing = isRefreshingFx,
            onRefresh = onRefreshFx,
            onDismiss = { showFxSheet = false }
        )
    }

    if (showAiSheet) {
        AiAssistantBottomSheet(
            messages = assistantMessages,
            streamingText = assistantStreamingText,
            isLoading = isAssistantLoading,
            onSendQuestion = onSendAssistantQuestion,
            onClearChat = onClearAssistantChat,
            onDismiss = { showAiSheet = false }
        )
    }
}

@Composable
private fun EmptyFeedPlaceholder(
    hasActiveFilter: Boolean,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Newspaper,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = if (hasActiveFilter) "No stories match this filter" else stringResource(R.string.empty_feed_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (hasActiveFilter) {
                "Try clearing your search or switching back to Top stories."
            } else {
                stringResource(R.string.empty_feed_subtitle)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier.testTag("empty_feed_action_button")
        ) {
            Text(if (hasActiveFilter) "Show All Stories" else stringResource(R.string.action_retry))
        }
    }
}
