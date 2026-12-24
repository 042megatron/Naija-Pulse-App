package com.example.data.model

enum class NewsRegion(val label: String) {
    ALL("All"),
    NIGERIA("Nigeria"),
    GLOBAL("Global")
}

enum class NewsCategory(val label: String) {
    TOP("Top"),
    POLITICS("Politics"),
    ECONOMY("Economy"),
    TECH("Tech"),
    SPORTS("Sports"),
    CULTURE("Culture"),
    WORLD("World")
}

data class NewsSource(
    val id: String,
    val name: String,
    val shortName: String,
    val feedUrl: String,
    val region: NewsRegion,
    val defaultCategory: NewsCategory,
    val priority: Int = 1
)

object NewsSourcesCatalog {
    val allSources: List<NewsSource> = listOf(
        // Nigerian News Sources (prioritized)
        NewsSource(
            id = "channels_tv",
            name = "Channels TV",
            shortName = "Channels",
            feedUrl = "https://www.channelstv.com/feed/",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.TOP,
            priority = 3
        ),
        NewsSource(
            id = "premium_times",
            name = "Premium Times",
            shortName = "P. Times",
            feedUrl = "https://www.premiumtimesng.com/feed",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.POLITICS,
            priority = 3
        ),
        NewsSource(
            id = "punch_ng",
            name = "Punch Nigeria",
            shortName = "Punch",
            feedUrl = "https://punchng.com/feed/",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.TOP,
            priority = 3
        ),
        NewsSource(
            id = "vanguard_ng",
            name = "Vanguard News",
            shortName = "Vanguard",
            feedUrl = "https://www.vanguardngr.com/feed/",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.TOP,
            priority = 2
        ),
        NewsSource(
            id = "guardian_ng",
            name = "The Guardian NG",
            shortName = "Guardian NG",
            feedUrl = "https://guardian.ng/feed/",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.CULTURE,
            priority = 2
        ),
        NewsSource(
            id = "daily_trust",
            name = "Daily Trust",
            shortName = "Daily Trust",
            feedUrl = "https://dailytrust.com/feed/",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.POLITICS,
            priority = 2
        ),
        NewsSource(
            id = "nairametrics",
            name = "Nairametrics",
            shortName = "Nairametrics",
            feedUrl = "https://nairametrics.com/feed/",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.ECONOMY,
            priority = 3
        ),
        NewsSource(
            id = "techcabal",
            name = "TechCabal",
            shortName = "TechCabal",
            feedUrl = "https://techcabal.com/feed/",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.TECH,
            priority = 3
        ),
        NewsSource(
            id = "gnews_nigeria",
            name = "Nigeria Pulse Wire",
            shortName = "NG Wire",
            feedUrl = "https://news.google.com/rss?hl=en-NG&gl=NG&ceid=NG:en",
            region = NewsRegion.NIGERIA,
            defaultCategory = NewsCategory.TOP,
            priority = 3
        ),
        // Global & Africa Sources
        NewsSource(
            id = "bbc_africa",
            name = "BBC Africa",
            shortName = "BBC Africa",
            feedUrl = "https://feeds.bbci.co.uk/news/world/africa/rss.xml",
            region = NewsRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            priority = 3
        ),
        NewsSource(
            id = "bbc_world",
            name = "BBC World",
            shortName = "BBC World",
            feedUrl = "https://feeds.bbci.co.uk/news/world/rss.xml",
            region = NewsRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            priority = 3
        ),
        NewsSource(
            id = "aljazeera",
            name = "Al Jazeera",
            shortName = "Al Jazeera",
            feedUrl = "https://www.aljazeera.com/xml/rss/all.xml",
            region = NewsRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            priority = 2
        ),
        NewsSource(
            id = "npr_world",
            name = "NPR World",
            shortName = "NPR",
            feedUrl = "https://feeds.npr.org/1004/rss.xml",
            region = NewsRegion.GLOBAL,
            defaultCategory = NewsCategory.WORLD,
            priority = 2
        ),
        NewsSource(
            id = "bbc_tech",
            name = "BBC Tech",
            shortName = "BBC Tech",
            feedUrl = "https://feeds.bbci.co.uk/news/technology/rss.xml",
            region = NewsRegion.GLOBAL,
            defaultCategory = NewsCategory.TECH,
            priority = 2
        ),
        NewsSource(
            id = "bbc_business",
            name = "BBC Business",
            shortName = "BBC Biz",
            feedUrl = "https://feeds.bbci.co.uk/news/business/rss.xml",
            region = NewsRegion.GLOBAL,
            defaultCategory = NewsCategory.ECONOMY,
            priority = 2
        )
    )
}

data class TrendTopic(
    val id: String,
    val label: String,
    val displayKeyword: String,
    val region: NewsRegion,
    val mentionCount: Int,
    val sourceCount: Int,
    val momentumScore: Int,
    val isHot: Boolean,
    val sampleHeadline: String,
    val sampleArticleId: String
)
