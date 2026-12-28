package com.example.core.network

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class MarketPriceSnapshot(
    val xemUsdPrice: Double,
    val change24hPercent: Double,
    val source: String,
    val usdFxRates: Map<String, Double>,
    val fetchedAtMs: Long,
) {
    fun priceInCurrency(currencyCode: String): Double {
        if (xemUsdPrice <= 0.0) return 0.0
        val upper = currencyCode.uppercase()
        if (upper == "USD") return xemUsdPrice
        val rate = usdFxRates[upper] ?: return 0.0
        return xemUsdPrice * rate
    }
}

/**
 * Fetches live 1 XEM spot price (CoinGecko with Gate.io / Poloniex USDT fallback)
 * and 160+ world fiat FX rates (open.er-api.com).
 */
class MarketPriceClient {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5_000, TimeUnit.MILLISECONDS)
        .readTimeout(7_000, TimeUnit.MILLISECONDS)
        .build()

    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )
    private val listAdapter = moshi.adapter<List<Map<String, Any?>>>(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        )
    )

    suspend fun fetchLivePrices(): Result<MarketPriceSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val (priceUsd, change24h, source) = fetchXemUsdPrice()
                ?: throw IllegalStateException("Gagal memuat harga live XEM dari CoinGecko, Gate.io, maupun Poloniex")

            val fxRates = fetchWorldFxRates().toMutableMap()
            fxRates["USD"] = 1.0

            MarketPriceSnapshot(
                xemUsdPrice = priceUsd,
                change24hPercent = change24h,
                source = source,
                usdFxRates = fxRates,
                fetchedAtMs = System.currentTimeMillis(),
            )
        }
    }

    fun serializeFxRates(rates: Map<String, Double>): String =
        runCatching { mapAdapter.toJson(rates) }.getOrDefault("")

    fun parseFxRates(json: String): Map<String, Double> {
        if (json.isBlank()) return mapOf("USD" to 1.0)
        return runCatching {
            val raw = mapAdapter.fromJson(json).orEmpty()
            buildMap {
                put("USD", 1.0)
                raw.forEach { (k, v) ->
                    val d = (v as? Number)?.toDouble()
                    if (d != null && d > 0.0) put(k.uppercase(), d)
                }
            }
        }.getOrDefault(mapOf("USD" to 1.0))
    }

    private fun fetchXemUsdPrice(): Triple<Double, Double, String>? {
        // 1. CoinGecko
        runCatching {
            val req = Request.Builder()
                .url("https://api.coingecko.com/api/v3/simple/price?ids=nem&vs_currencies=usd&include_24hr_change=true")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                val root = mapAdapter.fromJson(body) ?: return@runCatching null
                @Suppress("UNCHECKED_CAST")
                val nem = root["nem"] as? Map<String, Any?> ?: return@runCatching null
                val usd = (nem["usd"] as? Number)?.toDouble() ?: return@runCatching null
                val chg = (nem["usd_24h_change"] as? Number)?.toDouble() ?: 0.0
                if (usd > 0.0) return Triple(usd, chg, "CoinGecko")
            }
        }

        // 2. Fallback: Gate.io XEM_USDT
        runCatching {
            val req = Request.Builder()
                .url("https://api.gateio.ws/api/v4/spot/tickers?currency_pair=XEM_USDT")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val list = listAdapter.fromJson(resp.body?.string().orEmpty()).orEmpty()
                val item = list.firstOrNull() ?: return@runCatching null
                val last = (item["last"] as? String)?.toDoubleOrNull() ?: return@runCatching null
                val chg = (item["change_percentage"] as? String)?.toDoubleOrNull() ?: 0.0
                if (last > 0.0) return Triple(last, chg, "Gate.io")
            }
        }

        // 3. Fallback: Poloniex XEM_USDT
        runCatching {
            val req = Request.Builder()
                .url("https://api.poloniex.com/markets/XEM_USDT/ticker24h")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val obj = mapAdapter.fromJson(resp.body?.string().orEmpty()) ?: return@runCatching null
                val close = (obj["close"] as? String)?.toDoubleOrNull() ?: return@runCatching null
                val open = (obj["open"] as? String)?.toDoubleOrNull() ?: close
                val chg = if (open > 0.0) ((close - open) / open) * 100.0 else 0.0
                if (close > 0.0) return Triple(close, chg, "Poloniex")
            }
        }

        return null
    }

    private fun fetchWorldFxRates(): Map<String, Double> {
        return runCatching {
            val req = Request.Builder()
                .url("https://open.er-api.com/v6/latest/USD")
                .header("Accept", "application/json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyMap()
                val root = mapAdapter.fromJson(resp.body?.string().orEmpty()) ?: return@use emptyMap()
                @Suppress("UNCHECKED_CAST")
                val ratesObj = root["rates"] as? Map<String, Any?> ?: return@use emptyMap()
                buildMap {
                    ratesObj.forEach { (code, value) ->
                        val d = (value as? Number)?.toDouble()
                        if (d != null && d > 0.0) put(code.uppercase(), d)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }
}
