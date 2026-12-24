package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(name = "naijapulse_prefs")

data class ReaderPreferences(
    val darkThemeOverride: Boolean? = null, // null = follow system
    val useSerifBody: Boolean = true,
    val readerFontScale: Float = 1.0f,
    val nigeriaAlertsEnabled: Boolean = true,
    val globalAlertsEnabled: Boolean = true,
    val trendAlertsEnabled: Boolean = true,
    val autoCacheOffline: Boolean = true,
    val wifiOnlyDownload: Boolean = false,
    val syncIntervalMinutes: Int = 30,
    val watchKeywords: Set<String> = setOf("CBN", "Naira", "Lagos", "Super Eagles", "Dangote", "AI"),
    val lastSyncTimestamp: Long = 0L,
    val lastSucceededSources: Int = 0,
    val hasCompletedTour: Boolean = false
)

class ReaderPreferencesStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = intPreferencesKey("theme_mode") // 0 system, 1 light, 2 dark
        val USE_SERIF_BODY = booleanPreferencesKey("use_serif_body")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val ALERTS_NIGERIA = booleanPreferencesKey("alerts_nigeria")
        val ALERTS_GLOBAL = booleanPreferencesKey("alerts_global")
        val ALERTS_TRENDS = booleanPreferencesKey("alerts_trends")
        val AUTO_CACHE_OFFLINE = booleanPreferencesKey("auto_cache_offline")
        val WIFI_ONLY_DOWNLOAD = booleanPreferencesKey("wifi_only_download")
        val SYNC_INTERVAL_MIN = intPreferencesKey("sync_interval_min")
        val WATCH_KEYWORDS = stringSetPreferencesKey("watch_keywords")
        val LAST_SYNC_TS = longPreferencesKey("last_sync_ts")
        val LAST_SYNC_SOURCES = intPreferencesKey("last_sync_sources")
        val FX_RATES_JSON = stringPreferencesKey("fx_rates_json")
        val HAS_COMPLETED_TOUR = booleanPreferencesKey("has_completed_tour")
    }

    private val defaultKeywords = setOf("CBN", "Naira", "Lagos", "Super Eagles", "Dangote", "AI")

    val preferences: Flow<ReaderPreferences> = context.readerDataStore.data.map { prefs ->
        val themeMode = prefs[Keys.THEME_MODE] ?: 0
        ReaderPreferences(
            darkThemeOverride = when (themeMode) {
                1 -> false
                2 -> true
                else -> null
            },
            useSerifBody = prefs[Keys.USE_SERIF_BODY] ?: true,
            readerFontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            nigeriaAlertsEnabled = prefs[Keys.ALERTS_NIGERIA] ?: true,
            globalAlertsEnabled = prefs[Keys.ALERTS_GLOBAL] ?: true,
            trendAlertsEnabled = prefs[Keys.ALERTS_TRENDS] ?: true,
            autoCacheOffline = prefs[Keys.AUTO_CACHE_OFFLINE] ?: true,
            wifiOnlyDownload = prefs[Keys.WIFI_ONLY_DOWNLOAD] ?: false,
            syncIntervalMinutes = prefs[Keys.SYNC_INTERVAL_MIN] ?: 30,
            watchKeywords = prefs[Keys.WATCH_KEYWORDS] ?: defaultKeywords,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TS] ?: 0L,
            lastSucceededSources = prefs[Keys.LAST_SYNC_SOURCES] ?: 0,
            hasCompletedTour = prefs[Keys.HAS_COMPLETED_TOUR] ?: false
        )
    }

    suspend fun current(): ReaderPreferences = preferences.first()

    suspend fun setDarkThemeOverride(dark: Boolean?) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = when (dark) {
                false -> 1
                true -> 2
                null -> 0
            }
        }
    }

    suspend fun setUseSerifBody(serif: Boolean) {
        context.readerDataStore.edit { it[Keys.USE_SERIF_BODY] = serif }
    }

    suspend fun setFontScale(scale: Float) {
        context.readerDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.45f) }
    }

    suspend fun setNigeriaAlerts(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.ALERTS_NIGERIA] = enabled }
    }

    suspend fun setGlobalAlerts(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.ALERTS_GLOBAL] = enabled }
    }

    suspend fun setTrendAlerts(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.ALERTS_TRENDS] = enabled }
    }

    suspend fun setAutoCacheOffline(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.AUTO_CACHE_OFFLINE] = enabled }
    }

    suspend fun setWifiOnlyDownload(enabled: Boolean) {
        context.readerDataStore.edit { it[Keys.WIFI_ONLY_DOWNLOAD] = enabled }
    }

    suspend fun setSyncIntervalMinutes(minutes: Int) {
        context.readerDataStore.edit { it[Keys.SYNC_INTERVAL_MIN] = minutes.coerceIn(15, 180) }
    }

    suspend fun addWatchKeyword(keyword: String) {
        val cleaned = keyword.trim().take(28)
        if (cleaned.length < 2) return
        context.readerDataStore.edit { prefs ->
            val current = prefs[Keys.WATCH_KEYWORDS] ?: defaultKeywords
            prefs[Keys.WATCH_KEYWORDS] = (current + cleaned).take(20).toSet()
        }
    }

    suspend fun removeWatchKeyword(keyword: String) {
        context.readerDataStore.edit { prefs ->
            val current = prefs[Keys.WATCH_KEYWORDS] ?: defaultKeywords
            prefs[Keys.WATCH_KEYWORDS] = current - keyword
        }
    }

    suspend fun replaceWatchKeywords(keywords: Set<String>) {
        val bounded = keywords.map { it.trim().take(28) }.filter { it.length >= 2 }.take(20).toSet()
        context.readerDataStore.edit { prefs ->
            prefs[Keys.WATCH_KEYWORDS] = bounded
        }
    }

    suspend fun updateLastSync(timestamp: Long, succeededSources: Int) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TS] = timestamp
            prefs[Keys.LAST_SYNC_SOURCES] = succeededSources
        }
    }

    suspend fun saveCachedFxJson(json: String) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.FX_RATES_JSON] = json
        }
    }

    suspend fun readCachedFxJson(): String {
        return context.readerDataStore.data.map { it[Keys.FX_RATES_JSON] ?: "" }.first()
    }

    suspend fun setHasCompletedTour(completed: Boolean) {
        context.readerDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_TOUR] = completed
        }
    }
}
