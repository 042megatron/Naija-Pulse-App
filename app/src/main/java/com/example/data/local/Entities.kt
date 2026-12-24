package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "articles",
    indices = [
        Index(value = ["publishedAt"]),
        Index(value = ["region", "publishedAt"]),
        Index(value = ["isBookmarked"]),
        Index(value = ["isOfflineReady"])
    ]
)
data class ArticleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val summary: String,
    val fullContent: String? = null,
    val url: String,
    val imageUrl: String? = null,
    val sourceId: String,
    val sourceName: String,
    val author: String? = null,
    val region: String, // "NIGERIA" or "GLOBAL"
    val category: String, // NewsCategory name
    val publishedAt: Long,
    val fetchedAt: Long,
    val isBreaking: Boolean = false,
    val isBookmarked: Boolean = false,
    val isOfflineReady: Boolean = false,
    val isRead: Boolean = false,
    val readingMinutes: Int = 2,
    val savedSizeBytes: Long = 0L,
    val aiSummary: String? = null
)

@Entity(
    tableName = "alert_logs",
    indices = [Index(value = ["triggeredAt"])]
)
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val articleId: String,
    val title: String,
    val sourceName: String,
    val reason: String,
    val region: String,
    val triggeredAt: Long,
    val isRead: Boolean = false
)
