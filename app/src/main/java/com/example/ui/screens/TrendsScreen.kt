package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.NewsRegion
import com.example.data.model.TrendTopic
import com.example.ui.theme.LocalEditorialColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(
    trends: List<TrendTopic>,
    selectedRegion: NewsRegion,
    watchedKeywords: Set<String>,
    isRefreshing: Boolean,
    onSelectRegion: (NewsRegion) -> Unit,
    onRefresh: () -> Unit,
    onTrendClick: (TrendTopic) -> Unit,
    onToggleWatchKeyword: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalEditorialColors.current
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_hero_global) else null

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Editorial Pulse Banner
            item(key = "trends_banner") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = Color(0xFF0D1613),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 7.2f)
                    ) {
                        AsyncImage(
                            model = R.drawable.img_hero_global,
                            contentDescription = "Live trend radar across Nigeria and the world",
                            placeholder = previewPainter,
                            error = painterResource(R.drawable.img_hero_global),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color(0xFF08100D).copy(alpha = 0.92f),
                                            0.65f to Color(0xFF08100D).copy(alpha = 0.60f),
                                            1.0f to Color.Transparent
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TrendingUp,
                                        contentDescription = null,
                                        tint = extended.goldAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "LIVE TREND RADAR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extended.goldAccent
                                    )
                                }
                                Text(
                                    text = "What Nigeria & the world are talking about",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 2
                                )
                            }
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("trends_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.action_refresh),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Region Filter Row
            item(key = "trends_region_tabs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NewsRegion.entries.forEach { region ->
                        val selected = selectedRegion == region
                        val bg = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                        val fg = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectRegion(region) }
                                .testTag("trends_region_${region.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = bg
                        ) {
                            Box(
                                modifier = Modifier.height(48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = region.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }

            if (trends.isEmpty()) {
                item(key = "trends_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = stringResource(R.string.empty_trends_title),
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.empty_trends_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                itemsIndexed(trends, key = { _, item -> item.id }) { index, topic ->
                    val isWatching = watchedKeywords.any { it.equals(topic.displayKeyword, ignoreCase = true) }
                    TrendTopicCard(
                        rank = index + 1,
                        topic = topic,
                        isWatching = isWatching,
                        onClick = { onTrendClick(topic) },
                        onToggleWatch = { onToggleWatchKeyword(topic.displayKeyword) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendTopicCard(
    rank: Int,
    topic: TrendTopic,
    isWatching: Boolean,
    onClick: () -> Unit,
    onToggleWatch: () -> Unit
) {
    val extended = LocalEditorialColors.current
    val accentColor = when {
        topic.isHot -> extended.breakingBadgeBg
        topic.region == NewsRegion.NIGERIA -> extended.nigeriaAccent
        else -> extended.globalAccent
    }
    val progress = (topic.momentumScore / 100f).coerceIn(0.14f, 1f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("trend_card_${topic.id}"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = String.format("%02d", rank),
                    style = MaterialTheme.typography.headlineMedium,
                    color = accentColor.copy(alpha = 0.85f),
                    modifier = Modifier.width(34.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = topic.displayKeyword,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (topic.isHot) {
                            Icon(
                                imageVector = Icons.Rounded.Whatshot,
                                contentDescription = "Surging topic",
                                tint = extended.breakingBadgeBg,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "${topic.region.label} · ${topic.sourceCount} ${if (topic.sourceCount == 1) "source" else "sources"} · ${topic.mentionCount} headlines",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onToggleWatch,
                    modifier = Modifier.testTag("trend_watch_${topic.id}")
                ) {
                    Icon(
                        imageVector = if (isWatching) Icons.Rounded.Check else Icons.Rounded.AddAlert,
                        contentDescription = if (isWatching) "Watching topic" else "Watch topic for push alerts",
                        tint = if (isWatching) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Custom Canvas Momentum Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                ) {
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = CornerRadius(6f, 6f),
                        size = size
                    )
                    drawRoundRect(
                        color = accentColor,
                        cornerRadius = CornerRadius(6f, 6f),
                        size = Size(width = size.width * progress, height = size.height)
                    )
                }
                Text(
                    text = "${topic.momentumScore}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            Text(
                text = topic.sampleHeadline,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
