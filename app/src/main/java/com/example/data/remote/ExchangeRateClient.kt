package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class FxRateEntry(
    val code: String,
    val name: String,
    val symbol: String,
    val flagEmoji: String,
    val unitsPerUsd: Double,
    val isNigeriaFocus: Boolean = false
) {
    val usdPerUnit: Double
        get() = if (unitsPerUsd > 0.0) 1.0 / unitsPerUsd else 0.0
}

data class FxRatesSnapshot(
    val baseCurrency: String = "USD",
    val rates: List<FxRateEntry> = emptyList(),
    val updatedAtMs: Long = 0L,
    val sourceLabel: String = "ExchangeRate-API",
    val isCachedOffline: Boolean = false
)

class ExchangeRateClient(private val httpClient: OkHttpClient) {

    private data class CurrencyMeta(
        val code: String,
        val name: String,
        val symbol: String,
        val flag: String,
        val isNigeriaFocus: Boolean = false
    )

    private val trackedCurrencies = listOf(
        CurrencyMeta("NGN", "Nigerian Naira", "₦", "🇳🇬", isNigeriaFocus = true),
        CurrencyMeta("GBP", "British Pound", "£", "🇬🇧"),
        CurrencyMeta("EUR", "Euro", "€", "🇪🇺"),
        CurrencyMeta("CAD", "Canadian Dollar", "C$", "🇨🇦"),
        CurrencyMeta("JPY", "Japanese Yen", "¥", "🇯🇵"),
        CurrencyMeta("CNY", "Chinese Yuan", "¥", "🇨🇳"),
        CurrencyMeta("GHS", "Ghanaian Cedi", "GH₵", "🇬🇭"),
        CurrencyMeta("KES", "Kenyan Shilling", "KSh", "🇰🇪"),
        CurrencyMeta("ZAR", "South African Rand", "R", "🇿🇦"),
        CurrencyMeta("AED", "UAE Dirham", "د.إ", "🇦🇪"),
        CurrencyMeta("CHF", "Swiss Franc", "CHF ", "🇨🇭"),
        CurrencyMeta("AUD", "Australian Dollar", "A$", "🇦🇺"),
        CurrencyMeta("INR", "Indian Rupee", "₹", "🇮🇳")
    )

    suspend fun fetchLatestRates(): FxRatesSnapshot? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://open.er-api.com/v6/latest/USD")
                .header("User-Agent", "NaijaPulse/1.0 (+Android FX Ticker)")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                parseErApiJson(body, fetchedAtMs = System.currentTimeMillis(), isCached = false)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun serializeSnapshot(snapshot: FxRatesSnapshot): String {
        val obj = JSONObject()
        val ratesObj = JSONObject()
        snapshot.rates.forEach { ratesObj.put(it.code, it.unitsPerUsd) }
        obj.put("rates", ratesObj)
        obj.put("updatedAtMs", snapshot.updatedAtMs)
        obj.put("sourceLabel", snapshot.sourceLabel)
        return obj.toString()
    }

    fun parseCachedSnapshot(json: String): FxRatesSnapshot? {
        if (json.isBlank()) return null
        return try {
            val obj = JSONObject(json)
            val ratesObj = obj.getJSONObject("rates")
            val updatedAt = obj.optLong("updatedAtMs", 0L)
            val source = obj.optString("sourceLabel", "Cached FX")
            val list = trackedCurrencies.mapNotNull { meta ->
                if (!ratesObj.has(meta.code)) return@mapNotNull null
                val rate = ratesObj.optDouble(meta.code, 0.0)
                if (rate <= 0.0) return@mapNotNull null
                FxRateEntry(
                    code = meta.code,
                    name = meta.name,
                    symbol = meta.symbol,
                    flagEmoji = meta.flag,
                    unitsPerUsd = rate,
                    isNigeriaFocus = meta.isNigeriaFocus
                )
            }
            if (list.isEmpty()) null else FxRatesSnapshot(
                baseCurrency = "USD",
                rates = list,
                updatedAtMs = updatedAt,
                sourceLabel = source,
                isCachedOffline = true
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseErApiJson(raw: String, fetchedAtMs: Long, isCached: Boolean): FxRatesSnapshot? {
        return try {
            val json = JSONObject(raw)
            if (json.optString("result") != "success") return null
            val ratesObj = json.getJSONObject("rates")
            val apiUnixSec = json.optLong("time_last_update_unix", 0L)
            val updatedMs = if (apiUnixSec > 0L) apiUnixSec * 1000L else fetchedAtMs
            val entries = trackedCurrencies.mapNotNull { meta ->
                if (!ratesObj.has(meta.code)) return@mapNotNull null
                val rate = ratesObj.optDouble(meta.code, 0.0)
                if (rate <= 0.0) return@mapNotNull null
                FxRateEntry(
                    code = meta.code,
                    name = meta.name,
                    symbol = meta.symbol,
                    flagEmoji = meta.flag,
                    unitsPerUsd = rate,
                    isNigeriaFocus = meta.isNigeriaFocus
                )
            }
            if (entries.isEmpty()) null else FxRatesSnapshot(
                baseCurrency = "USD",
                rates = entries,
                updatedAtMs = updatedMs,
                sourceLabel = "ExchangeRate-API",
                isCachedOffline = isCached
            )
        } catch (_: Exception) {
            null
        }
    }
}
