package com.example.data.cloud

import androidx.annotation.Keep
import com.example.data.local.ArticleEntity
import com.example.data.model.NewsCategory
import com.example.data.model.NewsRegion
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val watchKeywords: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSavedArticle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val url: String = "",
    val imageUrl: String? = null,
    val sourceId: String = "",
    val sourceName: String = "",
    val author: String? = null,
    val region: String = NewsRegion.NIGERIA.name,
    val category: String = NewsCategory.TOP.name,
    val publishedAtMs: Long = 0L,
    val readingMinutes: Int = 2,
    val aiSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toArticleEntity(): ArticleEntity {
        val safeRegion = if (region == NewsRegion.NIGERIA.name) NewsRegion.NIGERIA.name else NewsRegion.GLOBAL.name
        val safeCategory = NewsCategory.entries.firstOrNull { it.name == category }?.name ?: NewsCategory.TOP.name
        return ArticleEntity(
            id = id,
            title = title,
            summary = summary,
            fullContent = null,
            url = url,
            imageUrl = imageUrl,
            sourceId = sourceId,
            sourceName = sourceName,
            author = author,
            region = safeRegion,
            category = safeCategory,
            publishedAt = if (publishedAtMs > 0L) publishedAtMs else System.currentTimeMillis(),
            fetchedAt = System.currentTimeMillis(),
            isBreaking = false,
            isBookmarked = true,
            isOfflineReady = false,
            isRead = false,
            readingMinutes = readingMinutes.coerceIn(1, 120),
            savedSizeBytes = 0L,
            aiSummary = aiSummary
        )
    }
}
