package com.example.data.remote

import android.text.Html
import android.util.Xml
import com.example.data.local.ArticleEntity
import com.example.data.model.NewsCategory
import com.example.data.model.NewsSource
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

object RssFeedParser {

    private val imgRegex = Regex("<img[^>]+src=[\"']([^\"'>]+)[\"']", RegexOption.IGNORE_CASE)
    private val htmlTagRegex = Regex("<[^>]+>")
    private val multiSpaceRegex = Regex("\\s+")
    private val dateFormats = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss zzz",
        "EEE, dd MMM yyyy HH:mm:ss",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd HH:mm:ss"
    )

    private val breakingKeywords = listOf(
        "breaking", "just in", "urgent", "alert:", "developing", "live updates",
        "tinubu", "cbn", "naira", "strike", "explosion", "crash", "election",
        "earthquake", "ceasefire", "summit", "war", "emergency"
    )

    fun parse(xmlText: String, source: NewsSource, fetchedAt: Long = System.currentTimeMillis()): List<ArticleEntity> {
        if (xmlText.isBlank()) return emptyList()
        val results = mutableListOf<ArticleEntity>()

        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xmlText))

            var eventType = parser.eventType
            var insideEntry = false
            var title = ""
            var link = ""
            var description = ""
            var contentEncoded = ""
            var pubDate = ""
            var author = ""
            var imageUrl: String? = null
            var categoryText = ""

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase(Locale.ROOT) ?: ""
                        if (tag == "item" || tag == "entry") {
                            insideEntry = true
                            title = ""
                            link = ""
                            description = ""
                            contentEncoded = ""
                            pubDate = ""
                            author = ""
                            imageUrl = null
                            categoryText = ""
                        } else if (insideEntry) {
                            when (tag) {
                                "title" -> title = safeNextText(parser)
                                "link" -> {
                                    val href = parser.getAttributeValue(null, "href")
                                    val text = safeNextText(parser)
                                    val candidate = if (!href.isNullOrBlank()) href else text
                                    if (link.isBlank() && candidate.startsWith("http")) {
                                        link = candidate.trim()
                                    }
                                }
                                "description", "summary" -> {
                                    val raw = safeNextText(parser)
                                    if (raw.isNotBlank()) description = raw
                                    if (imageUrl == null) imageUrl = extractFirstImage(raw)
                                }
                                "content:encoded", "content" -> {
                                    val raw = safeNextText(parser)
                                    if (raw.isNotBlank()) contentEncoded = raw
                                    if (imageUrl == null) imageUrl = extractFirstImage(raw)
                                }
                                "pubdate", "published", "updated", "dc:date" -> {
                                    val raw = safeNextText(parser)
                                    if (pubDate.isBlank() && raw.isNotBlank()) pubDate = raw
                                }
                                "author", "dc:creator" -> {
                                    val raw = safeNextText(parser)
                                    if (author.isBlank() && raw.isNotBlank()) author = raw
                                }
                                "category" -> {
                                    val raw = safeNextText(parser)
                                    if (raw.isNotBlank()) categoryText = "$categoryText $raw"
                                }
                                "media:content", "media:thumbnail" -> {
                                    val url = parser.getAttributeValue(null, "url")
                                    if (imageUrl == null && isValidImageUrl(url)) {
                                        imageUrl = url?.trim()
                                    }
                                }
                                "enclosure" -> {
                                    val url = parser.getAttributeValue(null, "url")
                                    val type = parser.getAttributeValue(null, "type") ?: ""
                                    if (imageUrl == null && type.startsWith("image/") && isValidImageUrl(url)) {
                                        imageUrl = url?.trim()
                                    }
                                }
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val tag = parser.name?.lowercase(Locale.ROOT) ?: ""
                        if ((tag == "item" || tag == "entry") && insideEntry) {
                            insideEntry = false
                            val cleanTitle = cleanHtml(title).trim()
                            val cleanLink = link.trim()
                            if (cleanTitle.length >= 12 && (cleanLink.startsWith("https://") || cleanLink.startsWith("http://"))) {
                                val normalizedTitle = stripTrailingSource(cleanTitle, source.name)
                                val richBodyHtml = if (contentEncoded.length > description.length) contentEncoded else description
                                val cleanSummary = cleanHtml(description.ifBlank { contentEncoded })
                                    .take(360)
                                    .trim()
                                val cleanFullFromFeed = extractParagraphsFromHtml(richBodyHtml)
                                val parsedTime = parseDate(pubDate) ?: fetchedAt
                                // Clamp future timestamps caused by clock skew
                                val safeTime = if (parsedTime > fetchedAt + 3_600_000L) fetchedAt else parsedTime
                                val inferredCategory = classifyCategory(
                                    title = normalizedTitle,
                                    summary = cleanSummary,
                                    rawCategory = categoryText,
                                    fallback = source.defaultCategory
                                )
                                val lower = "$normalizedTitle $cleanSummary".lowercase(Locale.ROOT)
                                val isRecent = (fetchedAt - safeTime) <= 3 * 3_600_000L
                                val isBreaking = isRecent && breakingKeywords.any { lower.contains(it) }
                                val id = sha256("${source.id}|${normalizedTitle.lowercase(Locale.ROOT).take(72)}")
                                val fullContent = cleanFullFromFeed.takeIf { it.length > cleanSummary.length + 140 }
                                val words = (fullContent ?: cleanSummary).split(multiSpaceRegex).size
                                val readMins = max(1, (words / 180).coerceAtLeast(if (fullContent != null) 2 else 1))
                                val savedBytes = ((fullContent?.toByteArray()?.size ?: 0) +
                                    cleanSummary.toByteArray().size +
                                    normalizedTitle.toByteArray().size).toLong()

                                results.add(
                                    ArticleEntity(
                                        id = id,
                                        title = normalizedTitle,
                                        summary = cleanSummary.ifBlank { "Tap to read full report from ${source.name}." },
                                        fullContent = fullContent,
                                        url = cleanLink,
                                        imageUrl = imageUrl,
                                        sourceId = source.id,
                                        sourceName = source.name,
                                        author = cleanHtml(author).takeIf { it.isNotBlank() && it.length < 60 },
                                        region = source.region.name,
                                        category = inferredCategory.name,
                                        publishedAt = safeTime,
                                        fetchedAt = fetchedAt,
                                        isBreaking = isBreaking,
                                        isBookmarked = false,
                                        isOfflineReady = fullContent != null,
                                        isRead = false,
                                        readingMinutes = readMins,
                                        savedSizeBytes = if (fullContent != null) savedBytes else 0L
                                    )
                                )
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) {
            // Return whatever valid items were parsed before malformed tag
        }

        return results.take(28)
    }

    private fun safeNextText(parser: XmlPullParser): String {
        return try {
            if (parser.next() == XmlPullParser.TEXT) {
                parser.text ?: ""
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractFirstImage(html: String): String? {
        val match = imgRegex.find(html)?.groupValues?.getOrNull(1) ?: return null
        return if (isValidImageUrl(match)) match.trim() else null
    }

    private fun isValidImageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase(Locale.ROOT)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        if (lower.contains("1x1") || lower.contains("pixel") || lower.contains("gravatar") || lower.endsWith(".svg")) {
            return false
        }
        return true
    }

    fun cleanHtml(input: String): String {
        if (input.isBlank()) return ""
        val decoded = Html.fromHtml(input, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded
            .replace(htmlTagRegex, " ")
            .replace("The post", "")
            .replace(Regex("appeared first on.*$", RegexOption.IGNORE_CASE), "")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    private fun extractParagraphsFromHtml(html: String): String {
        if (html.isBlank()) return ""
        val normalized = html
            .replace(Regex("</(p|div|li|h[1-6])>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE), " ")
        val plain = Html.fromHtml(normalized, Html.FROM_HTML_MODE_LEGACY).toString()
        return plain
            .lines()
            .map { it.replace(multiSpaceRegex, " ").trim() }
            .filter {
                it.length >= 35 &&
                    !it.lowercase(Locale.ROOT).startsWith("read more") &&
                    !it.lowercase(Locale.ROOT).contains("appeared first on") &&
                    !it.lowercase(Locale.ROOT).contains("share this")
            }
            .distinct()
            .joinToString("\n\n")
    }

    private fun stripTrailingSource(title: String, sourceName: String): String {
        val dashIdx = title.lastIndexOf(" - ")
        if (dashIdx > 25 && title.length - dashIdx < 40) {
            return title.substring(0, dashIdx).trim()
        }
        if (title.endsWith(" | $sourceName", ignoreCase = true)) {
            return title.substringBeforeLast(" | ").trim()
        }
        return title
    }

    private fun parseDate(raw: String): Long? {
        if (raw.isBlank()) return null
        val cleaned = raw.trim()
        for (pattern in dateFormats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }

    fun classifyCategory(
        title: String,
        summary: String,
        rawCategory: String,
        fallback: NewsCategory
    ): NewsCategory {
        val text = "$title $summary $rawCategory".lowercase(Locale.ROOT)
        return when {
            listOf("super eagles", "afcon", "football", "premier league", "osimhen", "fifa", "nba", "tennis", "athletics", "sports", "match", "coach").any { text.contains(it) } -> NewsCategory.SPORTS
            listOf("naira", "cbn", "inflation", "gdp", "stock", "market", "ngx", "bank", "oil", "dangote", "tariff", "economy", "finance", "budget", "revenue", "forex", "crypto", "dollar").any { text.contains(it) } -> NewsCategory.ECONOMY
            listOf("startup", "fintech", "ai ", "artificial intelligence", "software", "tech", "apple", "google", "meta", "microsoft", "cyber", "satellite", "telecom", "5g").any { text.contains(it) } -> NewsCategory.TECH
            listOf("senate", "tinubu", "president", "governor", "minister", "parliament", "election", "inec", "apc", "pdp", "labour party", "congress", "policy", "bill", "court", "lawmaker").any { text.contains(it) } -> NewsCategory.POLITICS
            listOf("afrobeats", "nollywood", "burna", "wizkid", "davido", "grammy", "festival", "music", "film", "cinema", "fashion", "art", "culture", "lifestyle").any { text.contains(it) } -> NewsCategory.CULTURE
            fallback == NewsCategory.WORLD -> NewsCategory.WORLD
            else -> fallback
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
