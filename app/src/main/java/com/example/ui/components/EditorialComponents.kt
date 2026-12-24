package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ArticleEntity
import com.example.data.model.NewsRegion
import com.example.ui.theme.LocalEditorialColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatRelativeTime(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diff = (nowMs - timestampMs).coerceAtLeast(0L)
    val mins = diff / 60_000L
    return when {
        mins < 2 -> "Just now"
        mins < 60 -> "${mins}m ago"
        mins < 24 * 60 -> "${mins / 60}h ago"
        mins < 48 * 60 -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.ENGLISH).format(Date(timestampMs))
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

fun shareArticle(context: Context, article: ArticleEntity) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, article.title)
        putExtra(
            Intent.EXTRA_TEXT,
            "${article.title}\n(${article.sourceName})\n${article.url}"
        )
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share story"))
}

fun safeOpenArticleUrl(context: Context, url: String) {
    if (!url.startsWith("https://") && !url.startsWith("http://")) return
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (_: Exception) {
        // Ignore if no browser available
    }
}

@Composable
fun LivePulsePill(modifier: Modifier = Modifier) {
    val extended = LocalEditorialColors.current
    val infinite = rememberInfiniteTransition(label = "live_pulse")
    val dotAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = extended.breakingBadgeBg.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(extended.breakingBadgeBg)
            )
            Text(
                text = stringResource(R.string.live_indicator),
                style = MaterialTheme.typography.labelSmall,
                color = extended.breakingBadgeBg
            )
        }
    }
}

@Composable
fun OfflineModeBanner(modifier: Modifier = Modifier) {
    val extended = LocalEditorialColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_mode_banner"),
        color = extended.offlineBadgeBg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = extended.offlineBadgeText,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.offline_banner),
                style = MaterialTheme.typography.labelMedium,
                color = extended.offlineBadgeText
            )
        }
    }
}

@Composable
fun RegionTagPill(
    region: String,
    isBreaking: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = LocalEditorialColors.current
    val isNigeria = region == NewsRegion.NIGERIA.name
    val bgColor = when {
        isBreaking -> extended.breakingBadgeBg
        isNigeria -> extended.nigeriaAccent.copy(alpha = 0.14f)
        else -> extended.globalAccent.copy(alpha = 0.14f)
    }
    val textColor = when {
        isBreaking -> extended.breakingBadgeText
        isNigeria -> extended.nigeriaAccent
        else -> extended.globalAccent
    }
    val label = when {
        isBreaking -> if (isNigeria) "BREAKING · NG" else "BREAKING"
        isNigeria -> "NIGERIA"
        else -> "GLOBAL"
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = bgColor
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ArticleThumbnail(
    imageUrl: String?,
    region: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val fallbackRes = if (region == NewsRegion.NIGERIA.name) {
        R.drawable.img_hero_lagos
    } else {
        R.drawable.img_hero_global
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    AsyncImage(
        model = imageUrl ?: fallbackRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = painterResource(fallbackRes),
        fallback = painterResource(fallbackRes),
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

@Composable
fun HeroStoryCard(
    article: ArticleEntity,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalEditorialColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("hero_story_card"),
        shape = MaterialTheme.shapes.large,
        color = Color(0xFF0E1311),
        tonalElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10.5f)
        ) {
            ArticleThumbnail(
                imageUrl = article.imageUrl,
                region = article.region,
                contentDescription = article.title,
                modifier = Modifier.fillMaxSize()
            )
            // Deep editorial scrim for crisp serif headline legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.25f),
                                0.35f to Color.Transparent,
                                0.6f to Color.Black.copy(alpha = 0.6f),
                                1.0f to Color(0xFF0A0F0D).copy(alpha = 0.94f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RegionTagPill(region = article.region, isBreaking = article.isBreaking)
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.42f))
                        .testTag("hero_bookmark_button")
                ) {
                    Icon(
                        imageVector = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = stringResource(
                            if (article.isBookmarked) R.string.action_remove_bookmark else R.string.action_bookmark
                        ),
                        tint = if (article.isBookmarked) extended.goldAccent else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = article.sourceName,
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.goldAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "·",
                        color = Color.White.copy(alpha = 0.65f)
                    )
                    Text(
                        text = formatRelativeTime(article.publishedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    if (article.isOfflineReady) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = "Available offline",
                            tint = Color(0xFF7BE6B3),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CompactStoryRow(
    article: ArticleEntity,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val extended = LocalEditorialColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("story_row_${article.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RegionTagPill(region = article.region, isBreaking = article.isBreaking)
                    Text(
                        text = article.sourceName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (article.isRead) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.66f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${formatRelativeTime(article.publishedAt)} · ${article.readingMinutes} min",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (article.isOfflineReady) {
                            Icon(
                                imageVector = Icons.Rounded.CloudDone,
                                contentDescription = "Cached offline",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("bookmark_button_${article.id}")
                    ) {
                        Icon(
                            imageVector = if (article.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = stringResource(
                                if (article.isBookmarked) R.string.action_remove_bookmark else R.string.action_bookmark
                            ),
                            tint = if (article.isBookmarked) extended.goldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(2.dp))
            ArticleThumbnail(
                imageUrl = article.imageUrl,
                region = article.region,
                contentDescription = article.title,
                modifier = Modifier
                    .width(104.dp)
                    .height(88.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        if (showDivider) {
            HorizontalDivider(
                color = extended.hairline,
                thickness = 0.75.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}
