package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ai.AiChatMessage
import com.example.data.local.ArticleEntity
import com.example.data.prefs.ReaderPreferences
import com.example.ui.ArticleAiSummaryState
import com.example.ui.components.ArticleAiBriefCard
import com.example.ui.components.ArticleThumbnail
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.RegionTagPill
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.safeOpenArticleUrl
import com.example.ui.components.shareArticle
import com.example.ui.theme.LocalEditorialColors
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.PlusJakartaSansFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleReaderScreen(
    article: ArticleEntity?,
    preferences: ReaderPreferences,
    isOnline: Boolean,
    isFetchingBody: Boolean,
    aiSummaryState: ArticleAiSummaryState,
    followUpMessages: List<AiChatMessage>,
    streamingFollowUp: String?,
    isFollowUpLoading: Boolean,
    onOpen: () -> Unit,
    onEnsureAiSummary: (ArticleEntity, Boolean) -> Unit,
    onAskFollowUp: (ArticleEntity, String) -> Unit,
    onBack: () -> Unit,
    onToggleBookmark: (ArticleEntity) -> Unit,
    onDownloadFullOffline: (String) -> Unit,
    onAdjustFontScale: (Float) -> Unit,
    onSetUseSerifBody: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val extended = LocalEditorialColors.current
    var showDisplaySheet by remember { mutableStateOf(false) }

    LaunchedEffect(article?.id) {
        if (article != null) {
            onOpen()
            onEnsureAiSummary(article, false)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("reader_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    if (article != null && article.isOfflineReady) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Offline Ready",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showDisplaySheet = true },
                        modifier = Modifier.testTag("reader_font_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TextFields,
                            contentDescription = "Reading display settings"
                        )
                    }
                    if (article != null) {
                        IconButton(
                            onClick = { onToggleBookmark(article) },
                            modifier = Modifier.testTag("reader_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(
                                    if (article.isBookmarked) R.string.action_remove_bookmark else R.string.action_bookmark
                                ),
                                tint = if (article.isBookmarked) extended.goldAccent else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(
                            onClick = { shareArticle(context, article) },
                            modifier = Modifier.testTag("reader_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.action_share)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (article == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Article not found in cache.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            if (!isOnline) {
                OfflineModeBanner()
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 720.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RegionTagPill(region = article.region, isBreaking = article.isBreaking)
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = article.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = article.title,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = (26f * preferences.readerFontScale).sp,
                        lineHeight = (33f * preferences.readerFontScale).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (!article.author.isNullOrBlank()) {
                                "${article.sourceName} · By ${article.author}"
                            } else {
                                article.sourceName
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${formatRelativeTime(article.publishedAt)} · ${article.readingMinutes} min read",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ArticleThumbnail(
                    imageUrl = article.imageUrl,
                    region = article.region,
                    contentDescription = article.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.large)
                )

                // Automatic AI Quick Brief + Follow-up Q&A right at the top of the article
                ArticleAiBriefCard(
                    summaryState = aiSummaryState,
                    followUpMessages = followUpMessages,
                    streamingFollowUp = streamingFollowUp,
                    isFollowUpLoading = isFollowUpLoading,
                    onRetrySummary = { onEnsureAiSummary(article, true) },
                    onAskFollowUp = { q -> onAskFollowUp(article, q) }
                )

                HorizontalDivider(color = extended.hairline, thickness = 0.75.dp)

                // Body Typography
                val bodyFamily = if (preferences.useSerifBody) PlayfairDisplayFamily else PlusJakartaSansFamily
                val bodySize = (17f * preferences.readerFontScale).sp
                val bodyLineHeight = (28f * preferences.readerFontScale).sp
                val paragraphs = remember(article.fullContent, article.summary) {
                    val sourceText = article.fullContent?.takeIf { it.isNotBlank() } ?: article.summary
                    sourceText.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
                }

                paragraphs.forEach { paragraph ->
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = bodyFamily,
                            fontSize = bodySize,
                            lineHeight = bodyLineHeight
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (isFetchingBody && article.fullContent.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Fetching full article text for offline reading…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Offline Save & Source Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!article.isOfflineReady && isOnline) {
                        Button(
                            onClick = { onDownloadFullOffline(article.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reader_download_offline_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cache Offline", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = { safeOpenArticleUrl(context, article.url) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reader_open_browser_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Original Source", maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDisplaySheet) {
        ModalBottomSheet(onDismissRequest = { showDisplaySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(PaddingValues(start = 24.dp, end = 24.dp, bottom = 36.dp, top = 8.dp)),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Reading Display",
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Text Size", style = MaterialTheme.typography.titleMedium)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onAdjustFontScale(-0.1f) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("font_decrease_button")
                        ) {
                            Text("A-")
                        }
                        Text(
                            text = "${(preferences.readerFontScale * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge
                        )
                        OutlinedButton(
                            onClick = { onAdjustFontScale(0.1f) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("font_increase_button")
                        ) {
                            Text("A+")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = preferences.useSerifBody,
                        onClick = { onSetUseSerifBody(true) },
                        label = { Text("Editorial Serif") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("font_serif_chip")
                    )
                    FilterChip(
                        selected = !preferences.useSerifBody,
                        onClick = { onSetUseSerifBody(false) },
                        label = { Text("Modern Sans") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("font_sans_chip")
                    )
                }
            }
        }
    }
}
