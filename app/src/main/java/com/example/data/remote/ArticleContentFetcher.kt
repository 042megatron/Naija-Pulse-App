package com.example.data.remote

import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

class ArticleContentFetcher(private val client: OkHttpClient) {

    private val stripBlocksRegex = Regex(
        "<(script|style|noscript|nav|header|footer|aside|form|svg|iframe)[^>]*>[\\s\\S]*?</\\1>",
        RegexOption.IGNORE_CASE
    )
    private val paragraphRegex = Regex("<p[^>]*>([\\s\\S]*?)</p>", RegexOption.IGNORE_CASE)
    private val multiSpaceRegex = Regex("\\s+")

    suspend fun fetchReadableArticle(url: String): String? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null
        try {
            val request = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                )
                .header("Accept", "text/html,application/xhtml+xml")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body ?: return@withContext null
                val rawBytes = body.byteStream().use { stream ->
                    val maxBytes = 600_000
                    val buffer = ByteArray(8192)
                    var total = 0
                    val out = java.io.ByteArrayOutputStream()
                    while (total < maxBytes) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        total += read
                    }
                    out.toString(Charsets.UTF_8.name())
                }

                val cleanedHtml = rawBytes.replace(stripBlocksRegex, " ")
                val paragraphs = paragraphRegex.findAll(cleanedHtml)
                    .map { match ->
                        Html.fromHtml(match.groupValues[1], Html.FROM_HTML_MODE_LEGACY)
                            .toString()
                            .replace(multiSpaceRegex, " ")
                            .trim()
                    }
                    .filter { p ->
                        p.length >= 45 && !isBoilerplate(p)
                    }
                    .distinct()
                    .take(40)
                    .toList()

                if (paragraphs.size < 2) null else paragraphs.joinToString("\n\n")
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isBoilerplate(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return listOf(
            "cookie", "subscribe", "newsletter", "all rights reserved",
            "sign up for", "privacy policy", "terms of service",
            "follow us on", "download our app", "copyright ©",
            "advertisement", "click here to join", "join our whatsapp",
            "appeared first on"
        ).any { lower.contains(it) }
    }
}
