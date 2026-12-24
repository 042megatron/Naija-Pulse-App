package com.example.data.trends

import com.example.data.local.ArticleEntity
import com.example.data.model.NewsRegion
import com.example.data.model.TrendTopic
import java.util.Locale

object TrendAnalyzer {

    private val stopWords = setOf(
        "the", "and", "for", "that", "with", "this", "from", "are", "was", "were",
        "will", "have", "has", "had", "been", "not", "but", "about", "into", "over",
        "after", "amid", "says", "said", "say", "new", "news", "how", "why", "what",
        "who", "when", "where", "more", "than", "also", "just", "now", "out", "all",
        "can", "may", "our", "your", "their", "they", "them", "his", "her", "its",
        "she", "him", "you", "one", "two", "three", "first", "last", "year", "years",
        "day", "days", "week", "month", "time", "today", "set", "gets", "get", "back",
        "make", "makes", "made", "take", "takes", "plan", "plans", "call", "calls",
        "urges", "warns", "reveals", "announces", "reports", "report", "update",
        "updates", "live", "video", "photos", "read", "here", "could", "would",
        "should", "against", "under", "between", "during", "within", "still", "like",
        "some", "most", "many", "such", "only", "much", "even", "being", "since",
        "through", "before", "while", "other", "state", "states", "says", "nigeria",
        "nigerian", "nigerians", "world", "global", "africa", "breaking", "latest",
        "tells", "raises", "slams", "backs", "hits", "faces", "leads", "seeks", "wins",
        "loses", "dies", "kills", "killed", "found", "high", "rise", "drop", "deal",
        "talks", "move", "moves", "ahead", "next", "former", "chief", "says", "agency"
    )

    private val priorityTerms = setOf(
        "tinubu", "lagos", "abuja", "naira", "cbn", "dangote", "efcc", "inec",
        "senate", "nnpcl", "petrol", "fuel", "subsidy", "kano", "rivers", "fubara",
        "wike", "obi", "atiku", "super", "eagles", "osimhen", "afcon", "afrobeats",
        "nollywood", "burna", "wizkid", "davido", "fintech", "ngx", "inflation",
        "opay", "moniepoint", "flutterwave", "paystack", "mtn", "airtel", "grid",
        "trump", "ukraine", "gaza", "china", "iran", "israel", "russia", "europe",
        "climate", "opec", "imf", "fed", "bitcoin", "nvidia", "openai", "apple",
        "google", "meta", "microsoft", "election", "tariff", "tariffs", "oil", "gas",
        "dollar", "euro", "uk", "london", "us", "un", "au", "ecowas", "brics", "ghana",
        "kenya", "south", "sa", "sudan", "congo", "sahel"
    )

    private val tokenRegex = Regex("[A-Za-z][A-Za-z0-9'-]{2,}")

    fun computeTrends(
        articles: List<ArticleEntity>,
        nowMs: Long = System.currentTimeMillis(),
        maxItems: Int = 18
    ): List<TrendTopic> {
        if (articles.isEmpty()) return emptyList()

        data class Bucket(
            val key: String,
            var display: String,
            val articles: MutableList<ArticleEntity> = mutableListOf(),
            val sources: MutableSet<String> = mutableSetOf(),
            var nigeriaHits: Int = 0,
            var globalHits: Int = 0,
            var recencyScore: Double = 0.0
        )

        val buckets = mutableMapOf<String, Bucket>()

        for (article in articles.take(180)) {
            val ageHours = ((nowMs - article.publishedAt).coerceAtLeast(0L)) / 3_600_000.0
            val freshnessWeight = when {
                ageHours <= 2 -> 2.4
                ageHours <= 6 -> 1.8
                ageHours <= 12 -> 1.3
                ageHours <= 24 -> 1.0
                else -> 0.55
            }

            val seenInArticle = mutableSetOf<String>()
            val matches = tokenRegex.findAll(article.title).map { it.value }.toList()
            for (raw in matches) {
                val cleaned = raw.trim('\'', '-').replace("'s", "")
                val key = cleaned.lowercase(Locale.ROOT)
                if (key.length < 3 || key in stopWords) continue
                if (key.all { it.isDigit() }) continue
                if (!seenInArticle.add(key)) continue

                val isProperNoun = cleaned.first().isUpperCase()
                val isPriority = key in priorityTerms
                if (!isProperNoun && !isPriority && cleaned.length < 5) continue

                val bucket = buckets.getOrPut(key) {
                    Bucket(key = key, display = cleaned)
                }
                bucket.articles.add(article)
                bucket.sources.add(article.sourceId)
                if (article.region == NewsRegion.NIGERIA.name) {
                    bucket.nigeriaHits++
                } else {
                    bucket.globalHits++
                }
                bucket.recencyScore += freshnessWeight * (if (isPriority) 1.35 else 1.0)
            }
        }

        val ranked = buckets.values
            .filter { it.articles.size >= 2 || (it.key in priorityTerms && it.articles.isNotEmpty()) }
            .map { b ->
                val region = if (b.nigeriaHits >= b.globalHits) NewsRegion.NIGERIA else NewsRegion.GLOBAL
                val sourceBonus = b.sources.size * 14.0
                val mentionBonus = b.articles.size * 8.0
                val rawScore = (b.recencyScore * 18.0 + sourceBonus + mentionBonus).toInt()
                    .coerceIn(12, 99)
                val representative = b.articles.maxByOrNull {
                    (if (it.isBreaking) 100L else 0L) + it.publishedAt / 1_000_000L
                } ?: b.articles.first()

                TrendTopic(
                    id = b.key,
                    label = b.key,
                    displayKeyword = formatDisplay(b.display),
                    region = region,
                    mentionCount = b.articles.size,
                    sourceCount = b.sources.size,
                    momentumScore = rawScore,
                    isHot = b.sources.size >= 2 && rawScore >= 65,
                    sampleHeadline = representative.title,
                    sampleArticleId = representative.id
                )
            }
            .sortedWith(
                compareByDescending<TrendTopic> { it.momentumScore }
                    .thenByDescending { it.sourceCount }
                    .thenByDescending { it.mentionCount }
            )

        // Ensure balanced representation favoring Nigerian trends while showcasing global spikes
        val nigeriaTop = ranked.filter { it.region == NewsRegion.NIGERIA }.take(maxItems * 2 / 3)
        val globalTop = ranked.filter { it.region == NewsRegion.GLOBAL }.take(maxItems / 2)
        return (nigeriaTop + globalTop)
            .distinctBy { it.id }
            .sortedByDescending { it.momentumScore }
            .take(maxItems)
    }

    private fun formatDisplay(raw: String): String {
        val upperAcronyms = setOf("cbn", "efcc", "inec", "nnpcl", "ngx", "imf", "opec", "ecowas", "brics", "mtn", "uk", "us", "un", "au", "ai", "gdp", "afcon", "ap")
        val lower = raw.lowercase(Locale.ROOT)
        if (lower in upperAcronyms) return lower.uppercase(Locale.ROOT)
        return lower.replaceFirstChar { it.titlecase(Locale.ROOT) }
    }
}
