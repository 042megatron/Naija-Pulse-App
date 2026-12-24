package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NewsDao {
    @Query("SELECT * FROM articles ORDER BY publishedAt DESC LIMIT 250")
    fun observeAllArticles(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles WHERE id = :id LIMIT 1")
    fun observeArticleById(id: String): Flow<ArticleEntity?>

    @Query("SELECT * FROM articles WHERE id = :id LIMIT 1")
    suspend fun getArticleById(id: String): ArticleEntity?

    @Query("SELECT * FROM articles ORDER BY publishedAt DESC LIMIT 180")
    suspend fun getRecentArticles(): List<ArticleEntity>

    @Query("SELECT id FROM articles")
    suspend fun getAllArticleIds(): List<String>

    @Query("SELECT * FROM articles WHERE isBookmarked = 1 OR isOfflineReady = 1 ORDER BY fetchedAt DESC, publishedAt DESC")
    fun observeOfflineArticles(): Flow<List<ArticleEntity>>

    @Query("SELECT COUNT(*) FROM articles")
    fun observeTotalCachedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM articles WHERE isBookmarked = 1 OR isOfflineReady = 1")
    fun observeOfflineSavedCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(savedSizeBytes), 0) FROM articles")
    fun observeTotalSavedBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNewArticles(articles: List<ArticleEntity>): List<Long>

    @Query(
        """
        UPDATE articles
        SET imageUrl = COALESCE(imageUrl, :imageUrl),
            summary = CASE WHEN length(:summary) > length(summary) THEN :summary ELSE summary END,
            isBreaking = CASE WHEN :isBreaking = 1 THEN 1 ELSE isBreaking END
        WHERE id = :id
        """
    )
    suspend fun enrichExistingArticle(
        id: String,
        imageUrl: String?,
        summary: String,
        isBreaking: Boolean
    )

    @Query("UPDATE articles SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun setBookmarked(id: String, bookmarked: Boolean)

    @Query(
        """
        UPDATE articles
        SET fullContent = :fullContent,
            isOfflineReady = 1,
            savedSizeBytes = :sizeBytes
        WHERE id = :id
        """
    )
    suspend fun saveFullContent(id: String, fullContent: String, sizeBytes: Long)

    @Query("UPDATE articles SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE articles SET aiSummary = :summary WHERE id = :id")
    suspend fun saveAiSummary(id: String, summary: String)

    @Query("SELECT * FROM articles WHERE isOfflineReady = 0 ORDER BY publishedAt DESC LIMIT :limit")
    suspend fun getArticlesNeedingOfflineBody(limit: Int): List<ArticleEntity>

    @Query("SELECT * FROM articles WHERE isBookmarked = 1 ORDER BY publishedAt DESC")
    suspend fun getBookmarkedArticles(): List<ArticleEntity>

    @Query(
        """
        UPDATE articles
        SET isBookmarked = 1,
            aiSummary = CASE
                WHEN (aiSummary IS NULL OR aiSummary = '') AND :aiSummary IS NOT NULL AND :aiSummary != ''
                THEN :aiSummary
                ELSE aiSummary
            END
        WHERE id = :id
        """
    )
    suspend fun markBookmarkedFromCloud(id: String, aiSummary: String?)

    @Query("UPDATE articles SET isBookmarked = 0 WHERE isBookmarked = 1")
    suspend fun clearAllBookmarks(): Int

    @Query("DELETE FROM articles WHERE isBookmarked = 0 AND isOfflineReady = 0 AND publishedAt < :olderThan")
    suspend fun pruneOldArticles(olderThan: Long): Int

    @Query("DELETE FROM articles WHERE isBookmarked = 0")
    suspend fun clearUnsavedCache(): Int

    @Query("UPDATE articles SET isOfflineReady = 0, fullContent = NULL, savedSizeBytes = 0 WHERE isBookmarked = 0")
    suspend fun clearUnsavedFullContent(): Int
}

@Dao
interface AlertLogDao {
    @Query("SELECT * FROM alert_logs ORDER BY triggeredAt DESC LIMIT 50")
    fun observeAlertLogs(): Flow<List<AlertLogEntity>>

    @Insert
    suspend fun insertAlert(alert: AlertLogEntity)

    @Query("UPDATE alert_logs SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM alert_logs")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM alert_logs WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>
}
