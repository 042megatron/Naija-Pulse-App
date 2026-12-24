package com.example.ai

import android.util.Log
import com.example.data.local.ArticleEntity
import com.example.data.remote.FxRatesSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "NewsAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

class NewsAiService {

    private val assistantInstruction = content {
        text(
            """
            You are NaijaPulse AI, the built-in news analyst and guide inside the NaijaPulse Android app.
            NaijaPulse tracks real-time Nigerian, African, and global news, trending topics, custom push alerts,
            live USD/NGN/GBP and major global currency exchange rates, and offline reading mode.
            Rules:
            - Be sharp, accurate, neutral, and concise (prefer short paragraphs or crisp bullets).
            - Ground answers in the live headlines and FX rates provided in context whenever relevant, and clearly state if a detail is outside the current cached headlines.
            - Help users understand Nigerian news, African news, world affairs, FX rates, or how to use app features (offline downloads, alerts, keyword watch, reading display).
            - Never invent fake quotes, statistics, or breaking events.
            """.trimIndent()
        )
    }

    private val summaryInstruction = content {
        text(
            """
            You are NaijaPulse's editorial brief writer.
            Given a news article, write a quick, crisp executive summary in 3 short bullet points starting with "• " (no intro, no title, no markdown headers).
            Focus strictly on: what happened, key facts/numbers, and why it matters (especially for Nigerian/African or global readers when relevant).
            Keep the entire summary under 75 words.
            """.trimIndent()
        )
    }

    private fun createAssistantModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = assistantInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createSummaryModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = summaryInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAssistantModel by lazy {
        createAssistantModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackAssistantModel by lazy {
        createAssistantModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val primarySummaryModel by lazy {
        createSummaryModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackSummaryModel by lazy {
        createSummaryModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamArticleSummary(
        article: ArticleEntity,
        onChunk: (String) -> Unit
    ): String {
        val bodyExcerpt = (article.fullContent?.takeIf { it.isNotBlank() } ?: article.summary).take(3200)
        val prompt = """
            Headline: ${article.title}
            Source: ${article.sourceName} (${article.region})
            Category: ${article.category}
            Content:
            $bodyExcerpt
        """.trimIndent()

        return runWithFallback(primarySummaryModel, fallbackSummaryModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun streamArticleFollowUp(
        article: ArticleEntity,
        history: List<AiChatMessage>,
        question: String,
        onChunk: (String) -> Unit
    ): String {
        val bodyExcerpt = (article.fullContent?.takeIf { it.isNotBlank() } ?: article.summary).take(3200)
        val seedUser = content("user") {
            text(
                """
                Context for our discussion — respond strictly about this news story and closely related Nigerian, African, or global context:
                Headline: ${article.title}
                Source: ${article.sourceName} (${article.region}, ${article.category})
                Text:
                $bodyExcerpt
                """.trimIndent()
            )
        }
        val seedModel = content("model") {
            text(
                article.aiSummary?.takeIf { it.isNotBlank() }
                    ?: "I've read this report from ${article.sourceName}. What would you like to know?"
            )
        }

        val chatHistory = buildList {
            add(seedUser)
            add(seedModel)
            history.filter { !it.isError && it.text.isNotBlank() }.takeLast(8).forEach { msg ->
                add(
                    content(if (msg.isUser) "user" else "model") {
                        text(msg.text)
                    }
                )
            }
        }

        return runWithFallback(primaryAssistantModel, fallbackAssistantModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(question).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    suspend fun streamGlobalAssistant(
        recentArticles: List<ArticleEntity>,
        fxSnapshot: FxRatesSnapshot?,
        history: List<AiChatMessage>,
        question: String,
        onChunk: (String) -> Unit
    ): String {
        val contextPrompt = buildAppContextBlock(recentArticles, fxSnapshot)
        val chatHistory: List<Content> = buildList {
            add(content("user") { text(contextPrompt) })
            add(
                content("model") {
                    text("Got it. I have the latest NaijaPulse headlines and live FX rates ready.")
                }
            )
            history.filter { !it.isError && it.text.isNotBlank() }.takeLast(10).forEach { msg ->
                add(
                    content(if (msg.isUser) "user" else "model") {
                        text(msg.text)
                    }
                )
            }
        }

        return runWithFallback(primaryAssistantModel, fallbackAssistantModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(question).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }

    private fun buildAppContextBlock(
        recentArticles: List<ArticleEntity>,
        fxSnapshot: FxRatesSnapshot?
    ): String {
        val nigeriaHeadlines = recentArticles
            .filter { it.region == "NIGERIA" }
            .take(10)
            .joinToString("\n") { "- [${it.sourceName}] ${it.title}" }
        val globalHeadlines = recentArticles
            .filter { it.region == "GLOBAL" }
            .take(10)
            .joinToString("\n") { "- [${it.sourceName}] ${it.title}" }
        val fxSummary = fxSnapshot?.rates
            ?.take(8)
            ?.joinToString(", ") { "1 USD = ${String.format(java.util.Locale.US, "%.2f", it.unitsPerUsd)} ${it.code}" }
            ?: "Not loaded yet"

        return """
            Live NaijaPulse snapshot:
            FX Rates (USD base): $fxSummary
            Latest Nigeria Headlines:
            ${nigeriaHeadlines.ifBlank { "None cached yet" }}
            Latest Africa & Global Headlines:
            ${globalHeadlines.ifBlank { "None cached yet" }}
            App Features: Feed (Nigeria Focus / Global / All, categories, search), Trends (live topic momentum + 1-tap watch alerts), Offline Shelf (full article download + storage cleanup + search), Alerts (Nigeria/Global/Keyword push notifications, sync interval, Wi-Fi only downloads).
        """.trimIndent()
    }
}
