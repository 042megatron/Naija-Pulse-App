package com.example.data.remote

import com.example.data.local.ArticleEntity
import com.example.data.model.NewsSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class NewsFeedClient {

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val contentFetcher = ArticleContentFetcher(httpClient)

    suspend fun fetchAllFeeds(sources: List<NewsSource>): FetchResult = withContext(Dispatchers.IO) {
        val fetchedAt = System.currentTimeMillis()
        var succeededSources = 0
        var failedSources = 0

        val lists = supervisorScope {
            sources.map { source ->
                async {
                    val parsed = fetchSingleFeed(source, fetchedAt)
                    if (parsed.isNotEmpty()) {
                        source to parsed
                    } else {
                        null
                    }
                }
            }.awaitAll()
        }

        val combined = mutableListOf<ArticleEntity>()
        for (entry in lists) {
            if (entry != null) {
                succeededSources++
                combined.addAll(entry.second)
            } else {
                failedSources++
            }
        }

        // Deduplicate by normalized title prefix within same batch
        val deduped = combined
            .sortedByDescending { it.publishedAt }
            .distinctBy { it.title.lowercase().replace(Regex("[^a-z0-9]"), "").take(48) }

        FetchResult(
            articles = deduped,
            succeededSources = succeededSources,
            failedSources = failedSources,
            fetchedAt = fetchedAt
        )
    }

    private fun fetchSingleFeed(source: NewsSource, fetchedAt: Long): List<ArticleEntity> {
        return try {
            val request = Request.Builder()
                .url(source.feedUrl)
                .header(
                    "User-Agent",
                    "NaijaPulse/1.0 (+Android RSS Reader)"
                )
                .header("Accept", "application/rss+xml, application/xml, text/xml, application/atom+xml")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val xml = response.body?.string() ?: return emptyList()
                RssFeedParser.parse(xml, source, fetchedAt)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

data class FetchResult(
    val articles: List<ArticleEntity>,
    val succeededSources: Int,
    val failedSources: Int,
    val fetchedAt: Long
)
