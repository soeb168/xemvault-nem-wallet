package com.example.core.network

import com.example.core.security.NemAddressValidator
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Base64
import java.util.Locale
import java.util.TreeMap
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

enum class ExchangeId(val label: String, val baseUrl: String) {
    POLONIEX("Poloniex", "https://api.poloniex.com"),
    GATE_IO("Gate.io", "https://api.gateio.ws"),
}

data class ExchangeCredentials(
    val apiKey: String,
    val apiSecret: String,
)

data class ExchangeTicker(
    val exchange: ExchangeId,
    val symbol: String,
    val lastPrice: String,
    val high24h: String,
    val low24h: String,
    val changePercent24h: String,
    val quoteVolume24h: String,
)

data class OrderBookEntry(
    val price: String,
    val quantity: String,
)

data class ExchangeOrderBook(
    val asks: List<OrderBookEntry>,
    val bids: List<OrderBookEntry>,
)

data class ExchangeBalance(
    val currency: String,
    val available: String,
    val locked: String,
)

data class ExchangeOrder(
    val orderId: String,
    val symbol: String,
    val side: String,
    val type: String,
    val price: String,
    val quantity: String,
    val status: String,
)

data class ExchangeCandle(
    val timestampSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
)

data class ExchangeRecentTrade(
    val id: String,
    val price: String,
    val quantity: String,
    val side: String, // "BUY" or "SELL"
    val timestampMs: Long,
)

/**
 * Live REST API trading client for Poloniex (v3 HMAC-SHA256) and Gate.io (v4 HMAC-SHA512).
 * Security controls:
 * - Strict HTTPS host allowlist (`api.poloniex.com`, `api.gateio.ws`)
 * - No request/header logging to avoid leaking API secrets or signatures
 * - Credentials exist in memory only while signing a user-initiated request
 */
class ExchangeTradingClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    // Prefer IPv4 so outbound connections to Poloniex/Gate.io match the IPv4 shown by ipify
    // on dual-stack mobile/Wi-Fi networks (falls back to IPv6 on IPv6-only networks).
    private val ipv4PreferredDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = Dns.SYSTEM.lookup(hostname)
            val v4 = all.filterIsInstance<Inet4Address>()
            return v4.ifEmpty { all }
        }
    }

    private val ipv6OnlyDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val all = Dns.SYSTEM.lookup(hostname)
            val v6 = all.filterIsInstance<Inet6Address>()
            if (v6.isEmpty()) throw UnknownHostException("Tidak ada alamat IPv6 untuk $hostname")
            return v6
        }
    }

    private val httpClient = OkHttpClient.Builder()
        .dns(ipv4PreferredDns)
        .connectTimeout(4_500, TimeUnit.MILLISECONDS)
        .readTimeout(6_500, TimeUnit.MILLISECONDS)
        .writeTimeout(6_500, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val ipv6ProbeClient = httpClient.newBuilder()
        .dns(ipv6OnlyDns)
        .connectTimeout(3_000, TimeUnit.MILLISECONDS)
        .readTimeout(4_000, TimeUnit.MILLISECONDS)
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
    private val nestedListAdapter = moshi.adapter<List<List<Any?>>>(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(List::class.java, Any::class.java)
        )
    )

    companion object {
        private val PUBLIC_IP_ENDPOINTS = listOf(
            "https://api.ipify.org?format=json",
            "https://checkip.amazonaws.com",
            "https://api64.ipify.org?format=json",
        )
        private const val PUBLIC_IPV6_ENDPOINT = "https://api6.ipify.org?format=json"
        private val IPV4_REGEX = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
        private val IPV6_CHAR_REGEX = Regex("^[0-9a-fA-F:]{2,45}$")

        fun isIpWhitelistError(rawMessage: String?): Boolean {
            if (rawMessage.isNullOrBlank()) return false
            val lower = rawMessage.lowercase(Locale.US)
            return lower.contains("illegal") ||
                lower.contains("whitelist") ||
                lower.contains("400006") ||
                lower.contains("ip not") ||
                lower.contains("invalid ip") ||
                lower.contains("ip address") ||
                (lower.contains("401") && Regex("\\bip\\b").containsMatchIn(lower))
        }

        fun parseAndValidatePublicIp(rawBody: String): String? {
            val trimmed = rawBody.trim()
            if (trimmed.isEmpty() || trimmed.length > 128) return null
            val candidate = if (trimmed.startsWith("{")) {
                Regex("\"ip\"\\s*:\\s*\"([^\"]{2,45})\"").find(trimmed)?.groupValues?.get(1)?.trim()
            } else {
                trimmed.lineSequence().firstOrNull()?.trim()
            } ?: return null

            val v4Match = IPV4_REGEX.matchEntire(candidate)
            if (v4Match != null) {
                val valid = v4Match.groupValues.drop(1).all { seg ->
                    val n = seg.toIntOrNull()
                    n != null && n in 0..255 && (seg == "0" || !seg.startsWith("0"))
                }
                return candidate.takeIf { valid }
            }
            if (candidate.contains(':') && IPV6_CHAR_REGEX.matches(candidate)) {
                return candidate
            }
            return null
        }

        fun signPoloniexV3(
            method: String,
            path: String,
            queryParams: Map<String, String> = emptyMap(),
            bodyJson: String? = null,
            timestampMs: String,
            secret: String,
        ): String {
            val sorted = TreeMap<String, String>()
            sorted.putAll(queryParams)
            if (!bodyJson.isNullOrEmpty()) {
                sorted["requestBody"] = bodyJson
            }
            sorted["signTimestamp"] = timestampMs
            val paramString = sorted.entries.joinToString("&") { "${it.key}=${it.value}" }
            val payload = "${method.uppercase(Locale.US)}\n$path\n$paramString"
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
            val sigBytes = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
            return Base64.getEncoder().encodeToString(sigBytes)
        }

        fun signGateIoV4(
            method: String,
            path: String,
            queryString: String,
            bodyJson: String,
            timestampSec: String,
            secret: String,
        ): String {
            val bodyHash = sha512Hex(bodyJson)
            val payload = "${method.uppercase(Locale.US)}\n$path\n$queryString\n$bodyHash\n$timestampSec"
            val mac = Mac.getInstance("HmacSHA512")
            mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA512"))
            val sigBytes = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
            return sigBytes.joinToString("") { String.format(Locale.US, "%02x", it) }
        }

        fun sha512Hex(input: String): String {
            val md = MessageDigest.getInstance("SHA-512")
            val digest = md.digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { String.format(Locale.US, "%02x", it) }
        }

        private fun anyToDouble(value: Any?): Double? = when (value) {
            is Number -> value.toDouble().takeIf { it.isFinite() }
            is String -> value.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
            else -> null
        }

        private fun anyToLong(value: Any?): Long? = when (value) {
            is Number -> value.toLong()
            is String -> value.trim().toLongOrNull() ?: value.trim().toDoubleOrNull()?.toLong()
            else -> null
        }

        /**
         * Poloniex v3 candles format:
         * [low, high, open, close, amount, quantity, buyTakerAmount, buyTakerQuantity, tradeCount, ts, weightedAverage, interval, startTime, closeTime]
         */
        fun parsePoloniexCandles(rows: List<List<Any?>>): List<ExchangeCandle> =
            rows.mapNotNull { r ->
                if (r.size < 10) return@mapNotNull null
                val low = anyToDouble(r[0]) ?: return@mapNotNull null
                val high = anyToDouble(r[1]) ?: return@mapNotNull null
                val open = anyToDouble(r[2]) ?: return@mapNotNull null
                val close = anyToDouble(r[3]) ?: return@mapNotNull null
                val vol = anyToDouble(r[5]) ?: anyToDouble(r[4]) ?: 0.0
                val rawTs = anyToLong(r[9]) ?: anyToLong(r.getOrNull(12)) ?: 0L
                val tsSec = if (rawTs > 10_000_000_000L) rawTs / 1000L else rawTs
                ExchangeCandle(
                    timestampSec = tsSec,
                    open = open,
                    high = maxOf(high, open, close, low),
                    low = minOf(low, open, close, high),
                    close = close,
                    volume = vol.coerceAtLeast(0.0),
                )
            }.sortedBy { it.timestampSec }

        /**
         * Gate.io v4 candlesticks format:
         * [timestampSec, quoteVolume, close, high, low, open, baseVolume, closed]
         */
        fun parseGateIoCandles(rows: List<List<Any?>>): List<ExchangeCandle> =
            rows.mapNotNull { r ->
                if (r.size < 6) return@mapNotNull null
                val rawTs = anyToLong(r[0]) ?: 0L
                val tsSec = if (rawTs > 10_000_000_000L) rawTs / 1000L else rawTs
                val quoteVol = anyToDouble(r[1]) ?: 0.0
                val close = anyToDouble(r[2]) ?: return@mapNotNull null
                val high = anyToDouble(r[3]) ?: return@mapNotNull null
                val low = anyToDouble(r[4]) ?: return@mapNotNull null
                val open = anyToDouble(r[5]) ?: return@mapNotNull null
                val baseVol = anyToDouble(r.getOrNull(6)) ?: quoteVol
                ExchangeCandle(
                    timestampSec = tsSec,
                    open = open,
                    high = maxOf(high, open, close, low),
                    low = minOf(low, open, close, high),
                    close = close,
                    volume = baseVol.coerceAtLeast(0.0),
                )
            }.sortedBy { it.timestampSec }

        fun parsePoloniexTrades(rows: List<Map<String, Any?>>): List<ExchangeRecentTrade> =
            rows.mapNotNull { t ->
                val price = t["price"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val qty = t["quantity"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val side = (t["takerSide"] as? String)?.uppercase(Locale.US)?.takeIf { it == "BUY" || it == "SELL" } ?: "BUY"
                val ts = anyToLong(t["ts"]) ?: anyToLong(t["createTime"]) ?: 0L
                ExchangeRecentTrade(
                    id = t["id"]?.toString() ?: "${price}_${ts}",
                    price = price,
                    quantity = qty,
                    side = side,
                    timestampMs = ts,
                )
            }.sortedByDescending { it.timestampMs }

        fun parseGateIoTrades(rows: List<Map<String, Any?>>): List<ExchangeRecentTrade> =
            rows.mapNotNull { t ->
                val price = t["price"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val qty = t["amount"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val side = (t["side"] as? String)?.uppercase(Locale.US)?.takeIf { it == "BUY" || it == "SELL" } ?: "BUY"
                val tsMs = anyToLong(t["create_time_ms"])
                    ?: anyToLong(t["create_time"])?.let { if (it < 10_000_000_000L) it * 1000L else it }
                    ?: 0L
                ExchangeRecentTrade(
                    id = t["id"]?.toString() ?: "${price}_${tsMs}",
                    price = price,
                    quantity = qty,
                    side = side,
                    timestampMs = tsMs,
                )
            }.sortedByDescending { it.timestampMs }
    }

    suspend fun fetchTicker(exchange: ExchangeId, rawSymbol: String): Result<ExchangeTicker> =
        withContext(Dispatchers.IO) {
            runCatching {
                val symbol = normalizePair(rawSymbol)
                when (exchange) {
                    ExchangeId.POLONIEX -> {
                        val url = validatedUrl("${exchange.baseUrl}/markets/$symbol/ticker24h")
                        val body = executeGet(url)
                        val obj = mapAdapter.fromJson(body) ?: error("Respon ticker Poloniex kosong")
                        val close = (obj["close"] as? String) ?: "0"
                        val open = (obj["open"] as? String)?.toDoubleOrNull() ?: 0.0
                        val closeNum = close.toDoubleOrNull() ?: 0.0
                        val chgPct = if (open > 0) String.format(Locale.US, "%.2f", ((closeNum - open) / open) * 100.0) else "0.00"
                        ExchangeTicker(
                            exchange = exchange,
                            symbol = symbol,
                            lastPrice = close,
                            high24h = (obj["high"] as? String) ?: "0",
                            low24h = (obj["low"] as? String) ?: "0",
                            changePercent24h = chgPct,
                            quoteVolume24h = (obj["amount"] as? String) ?: "0",
                        )
                    }
                    ExchangeId.GATE_IO -> {
                        val url = validatedUrl("${exchange.baseUrl}/api/v4/spot/tickers?currency_pair=$symbol")
                        val body = executeGet(url)
                        val list = listAdapter.fromJson(body).orEmpty()
                        val obj = list.firstOrNull() ?: error("Pasangan $symbol tidak ditemukan di Gate.io")
                        ExchangeTicker(
                            exchange = exchange,
                            symbol = symbol,
                            lastPrice = (obj["last"] as? String) ?: "0",
                            high24h = (obj["high_24h"] as? String) ?: "0",
                            low24h = (obj["low_24h"] as? String) ?: "0",
                            changePercent24h = (obj["change_percentage"] as? String) ?: "0.00",
                            quoteVolume24h = (obj["quote_volume"] as? String) ?: "0",
                        )
                    }
                }
            }
        }

    suspend fun fetchOrderBook(exchange: ExchangeId, rawSymbol: String): Result<ExchangeOrderBook> =
        withContext(Dispatchers.IO) {
            runCatching {
                val symbol = normalizePair(rawSymbol)
                when (exchange) {
                    ExchangeId.POLONIEX -> {
                        val url = validatedUrl("${exchange.baseUrl}/markets/$symbol/orderBook?limit=8")
                        val body = executeGet(url)
                        val obj = mapAdapter.fromJson(body) ?: error("Order book Poloniex kosong")
                        @Suppress("UNCHECKED_CAST")
                        val asksRaw = (obj["asks"] as? List<Any?>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val bidsRaw = (obj["bids"] as? List<Any?>).orEmpty()
                        ExchangeOrderBook(
                            asks = parseFlatPairs(asksRaw),
                            bids = parseFlatPairs(bidsRaw),
                        )
                    }
                    ExchangeId.GATE_IO -> {
                        val url = validatedUrl("${exchange.baseUrl}/api/v4/spot/order_book?currency_pair=$symbol&limit=8")
                        val body = executeGet(url)
                        val obj = mapAdapter.fromJson(body) ?: error("Order book Gate.io kosong")
                        @Suppress("UNCHECKED_CAST")
                        val asksRaw = (obj["asks"] as? List<List<String>>).orEmpty()
                        @Suppress("UNCHECKED_CAST")
                        val bidsRaw = (obj["bids"] as? List<List<String>>).orEmpty()
                        ExchangeOrderBook(
                            asks = asksRaw.mapNotNull { if (it.size >= 2) OrderBookEntry(it[0], it[1]) else null },
                            bids = bidsRaw.mapNotNull { if (it.size >= 2) OrderBookEntry(it[0], it[1]) else null },
                        )
                    }
                }
            }
        }

    suspend fun fetchCandles(
        exchange: ExchangeId,
        rawSymbol: String,
        timeframe: String = "1H",
        limit: Int = 48,
    ): Result<List<ExchangeCandle>> = withContext(Dispatchers.IO) {
        runCatching {
            val symbol = normalizePair(rawSymbol)
            val safeLimit = limit.coerceIn(12, 100)
            when (exchange) {
                ExchangeId.POLONIEX -> {
                    val interval = when (timeframe.uppercase(Locale.US)) {
                        "15M" -> "MINUTE_15"
                        "4H" -> "HOUR_4"
                        "1D" -> "DAY_1"
                        else -> "HOUR_1"
                    }
                    val url = validatedUrl("${exchange.baseUrl}/markets/$symbol/candles?interval=$interval&limit=$safeLimit")
                    val body = executeGet(url)
                    val rows = nestedListAdapter.fromJson(body).orEmpty()
                    parsePoloniexCandles(rows)
                }
                ExchangeId.GATE_IO -> {
                    val interval = when (timeframe.uppercase(Locale.US)) {
                        "15M" -> "15m"
                        "4H" -> "4h"
                        "1D" -> "1d"
                        else -> "1h"
                    }
                    val url = validatedUrl("${exchange.baseUrl}/api/v4/spot/candlesticks?currency_pair=$symbol&interval=$interval&limit=$safeLimit")
                    val body = executeGet(url)
                    val rows = nestedListAdapter.fromJson(body).orEmpty()
                    parseGateIoCandles(rows)
                }
            }
        }
    }

    suspend fun fetchRecentTrades(
        exchange: ExchangeId,
        rawSymbol: String,
        limit: Int = 15,
    ): Result<List<ExchangeRecentTrade>> = withContext(Dispatchers.IO) {
        runCatching {
            val symbol = normalizePair(rawSymbol)
            val safeLimit = limit.coerceIn(5, 40)
            when (exchange) {
                ExchangeId.POLONIEX -> {
                    val url = validatedUrl("${exchange.baseUrl}/markets/$symbol/trades?limit=$safeLimit")
                    val body = executeGet(url)
                    parsePoloniexTrades(listAdapter.fromJson(body).orEmpty())
                }
                ExchangeId.GATE_IO -> {
                    val url = validatedUrl("${exchange.baseUrl}/api/v4/spot/trades?currency_pair=$symbol&limit=$safeLimit")
                    val body = executeGet(url)
                    parseGateIoTrades(listAdapter.fromJson(body).orEmpty())
                }
            }
        }
    }

    suspend fun fetchBalances(exchange: ExchangeId, creds: ExchangeCredentials): Result<List<ExchangeBalance>> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (exchange) {
                    ExchangeId.POLONIEX -> {
                        val path = "/accounts/balances"
                        val ts = System.currentTimeMillis().toString()
                        val sig = signPoloniexV3("GET", path, emptyMap(), null, ts, creds.apiSecret)
                        val req = Request.Builder()
                            .url(validatedUrl("${exchange.baseUrl}$path"))
                            .header("key", creds.apiKey)
                            .header("signTimestamp", ts)
                            .header("signature", sig)
                            .get()
                            .build()
                        val body = executeRequest(req)
                        val accounts = listAdapter.fromJson(body).orEmpty()
                        val out = mutableListOf<ExchangeBalance>()
                        for (acc in accounts) {
                            @Suppress("UNCHECKED_CAST")
                            val bals = (acc["balances"] as? List<Map<String, Any?>>).orEmpty()
                            for (b in bals) {
                                val avail = (b["available"] as? String) ?: "0"
                                val hold = (b["hold"] as? String) ?: "0"
                                if ((avail.toDoubleOrNull() ?: 0.0) > 0.0 || (hold.toDoubleOrNull() ?: 0.0) > 0.0) {
                                    out += ExchangeBalance(
                                        currency = (b["currency"] as? String) ?: "?",
                                        available = avail,
                                        locked = hold,
                                    )
                                }
                            }
                        }
                        out.sortedByDescending { it.available.toDoubleOrNull() ?: 0.0 }
                    }
                    ExchangeId.GATE_IO -> {
                        val path = "/api/v4/spot/accounts"
                        val ts = (System.currentTimeMillis() / 1000L).toString()
                        val sig = signGateIoV4("GET", path, "", "", ts, creds.apiSecret)
                        val req = Request.Builder()
                            .url(validatedUrl("${exchange.baseUrl}$path"))
                            .header("KEY", creds.apiKey)
                            .header("Timestamp", ts)
                            .header("SIGN", sig)
                            .get()
                            .build()
                        val body = executeRequest(req)
                        val list = listAdapter.fromJson(body).orEmpty()
                        list.mapNotNull { b ->
                            val avail = (b["available"] as? String) ?: "0"
                            val locked = (b["locked"] as? String) ?: "0"
                            if ((avail.toDoubleOrNull() ?: 0.0) > 0.0 || (locked.toDoubleOrNull() ?: 0.0) > 0.0) {
                                ExchangeBalance(
                                    currency = (b["currency"] as? String) ?: "?",
                                    available = avail,
                                    locked = locked,
                                )
                            } else null
                        }.sortedByDescending { it.available.toDoubleOrNull() ?: 0.0 }
                    }
                }
            }
        }

    suspend fun fetchOpenOrders(
        exchange: ExchangeId,
        creds: ExchangeCredentials,
        rawSymbol: String,
    ): Result<List<ExchangeOrder>> = withContext(Dispatchers.IO) {
        runCatching {
            val symbol = normalizePair(rawSymbol)
            when (exchange) {
                ExchangeId.POLONIEX -> {
                    val path = "/orders"
                    val q = mapOf("symbol" to symbol)
                    val ts = System.currentTimeMillis().toString()
                    val sig = signPoloniexV3("GET", path, q, null, ts, creds.apiSecret)
                    val req = Request.Builder()
                        .url(validatedUrl("${exchange.baseUrl}$path?symbol=$symbol"))
                        .header("key", creds.apiKey)
                        .header("signTimestamp", ts)
                        .header("signature", sig)
                        .get()
                        .build()
                    val list = listAdapter.fromJson(executeRequest(req)).orEmpty()
                    list.map { o ->
                        ExchangeOrder(
                            orderId = (o["id"] as? String) ?: "",
                            symbol = (o["symbol"] as? String) ?: symbol,
                            side = (o["side"] as? String) ?: "",
                            type = (o["type"] as? String) ?: "",
                            price = (o["price"] as? String) ?: "MARKET",
                            quantity = (o["quantity"] as? String) ?: (o["amount"] as? String) ?: "0",
                            status = (o["state"] as? String) ?: "NEW",
                        )
                    }
                }
                ExchangeId.GATE_IO -> {
                    val path = "/api/v4/spot/orders"
                    val qs = "currency_pair=$symbol&status=open"
                    val ts = (System.currentTimeMillis() / 1000L).toString()
                    val sig = signGateIoV4("GET", path, qs, "", ts, creds.apiSecret)
                    val req = Request.Builder()
                        .url(validatedUrl("${exchange.baseUrl}$path?$qs"))
                        .header("KEY", creds.apiKey)
                        .header("Timestamp", ts)
                        .header("SIGN", sig)
                        .get()
                        .build()
                    val list = listAdapter.fromJson(executeRequest(req)).orEmpty()
                    list.map { o ->
                        ExchangeOrder(
                            orderId = (o["id"] as? String) ?: "",
                            symbol = (o["currency_pair"] as? String) ?: symbol,
                            side = ((o["side"] as? String) ?: "").uppercase(Locale.US),
                            type = ((o["type"] as? String) ?: "").uppercase(Locale.US),
                            price = (o["price"] as? String) ?: "MARKET",
                            quantity = (o["amount"] as? String) ?: "0",
                            status = ((o["status"] as? String) ?: "OPEN").uppercase(Locale.US),
                        )
                    }
                }
            }
        }
    }

    suspend fun placeOrder(
        exchange: ExchangeId,
        creds: ExchangeCredentials,
        rawSymbol: String,
        side: String, // "BUY" or "SELL"
        type: String, // "LIMIT" or "MARKET"
        price: String?,
        quantity: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val symbol = normalizePair(rawSymbol)
            val normSide = side.uppercase(Locale.US)
            val normType = type.uppercase(Locale.US)
            require(normSide == "BUY" || normSide == "SELL") { "Sisi order harus BUY atau SELL" }
            require(normType == "LIMIT" || normType == "MARKET") { "Tipe order harus LIMIT atau MARKET" }
            val qtyVal = quantity.toDoubleOrNull()
            require(qtyVal != null && qtyVal > 0.0) { "Jumlah order tidak valid" }
            if (normType == "LIMIT") {
                val pVal = price?.toDoubleOrNull()
                require(pVal != null && pVal > 0.0) { "Harga limit tidak valid" }
            }

            when (exchange) {
                ExchangeId.POLONIEX -> {
                    val path = "/orders"
                    val payloadMap = linkedMapOf<String, Any>(
                        "symbol" to symbol,
                        "side" to normSide,
                        "type" to normType,
                    )
                    if (normType == "LIMIT") {
                        payloadMap["price"] = price.orEmpty()
                        payloadMap["quantity"] = quantity
                    } else if (normSide == "BUY") {
                        payloadMap["amount"] = quantity
                    } else {
                        payloadMap["quantity"] = quantity
                    }
                    val bodyJson = mapAdapter.toJson(payloadMap)
                    val ts = System.currentTimeMillis().toString()
                    val sig = signPoloniexV3("POST", path, emptyMap(), bodyJson, ts, creds.apiSecret)
                    val req = Request.Builder()
                        .url(validatedUrl("${exchange.baseUrl}$path"))
                        .header("key", creds.apiKey)
                        .header("signTimestamp", ts)
                        .header("signature", sig)
                        .post(bodyJson.toRequestBody(jsonMediaType))
                        .build()
                    val res = mapAdapter.fromJson(executeRequest(req)).orEmpty()
                    (res["id"] as? String) ?: "OK"
                }
                ExchangeId.GATE_IO -> {
                    val path = "/api/v4/spot/orders"
                    val payloadMap = linkedMapOf<String, Any>(
                        "currency_pair" to symbol,
                        "side" to normSide.lowercase(Locale.US),
                        "type" to normType.lowercase(Locale.US),
                        "amount" to quantity,
                    )
                    if (normType == "LIMIT") {
                        payloadMap["price"] = price.orEmpty()
                        payloadMap["time_in_force"] = "gtc"
                    } else {
                        payloadMap["time_in_force"] = "ioc"
                    }
                    val bodyJson = mapAdapter.toJson(payloadMap)
                    val ts = (System.currentTimeMillis() / 1000L).toString()
                    val sig = signGateIoV4("POST", path, "", bodyJson, ts, creds.apiSecret)
                    val req = Request.Builder()
                        .url(validatedUrl("${exchange.baseUrl}$path"))
                        .header("KEY", creds.apiKey)
                        .header("Timestamp", ts)
                        .header("SIGN", sig)
                        .post(bodyJson.toRequestBody(jsonMediaType))
                        .build()
                    val res = mapAdapter.fromJson(executeRequest(req)).orEmpty()
                    (res["id"] as? String) ?: "OK"
                }
            }
        }
    }

    suspend fun cancelOrder(
        exchange: ExchangeId,
        creds: ExchangeCredentials,
        orderId: String,
        rawSymbol: String,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val symbol = normalizePair(rawSymbol)
            val safeId = orderId.trim()
            require(safeId.isNotEmpty() && safeId.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                "ID order tidak valid"
            }
            when (exchange) {
                ExchangeId.POLONIEX -> {
                    val path = "/orders/$safeId"
                    val ts = System.currentTimeMillis().toString()
                    val sig = signPoloniexV3("DELETE", path, emptyMap(), null, ts, creds.apiSecret)
                    val req = Request.Builder()
                        .url(validatedUrl("${exchange.baseUrl}$path"))
                        .header("key", creds.apiKey)
                        .header("signTimestamp", ts)
                        .header("signature", sig)
                        .delete()
                        .build()
                    executeRequest(req)
                    true
                }
                ExchangeId.GATE_IO -> {
                    val path = "/api/v4/spot/orders/$safeId"
                    val qs = "currency_pair=$symbol"
                    val ts = (System.currentTimeMillis() / 1000L).toString()
                    val sig = signGateIoV4("DELETE", path, qs, "", ts, creds.apiSecret)
                    val req = Request.Builder()
                        .url(validatedUrl("${exchange.baseUrl}$path?$qs"))
                        .header("KEY", creds.apiKey)
                        .header("Timestamp", ts)
                        .header("SIGN", sig)
                        .delete()
                        .build()
                    executeRequest(req)
                    true
                }
            }
        }
    }

    /**
     * Fetches the device's current public outbound IP address (IPv4 preferred) over HTTPS
     * so users can easily copy and whitelist it when creating Poloniex / Gate.io API keys.
     */
    suspend fun fetchPublicIp(): Result<String> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (endpoint in PUBLIC_IP_ENDPOINTS) {
            try {
                val req = Request.Builder()
                    .url(endpoint)
                    .header("Accept", "application/json, text/plain")
                    .get()
                    .build()
                val body = executeRequest(req)
                val parsed = parseAndValidatePublicIp(body)
                if (parsed != null) {
                    return@withContext Result.success(parsed)
                }
                lastError = IllegalStateException("Respons alamat IP tidak valid")
            } catch (t: Throwable) {
                lastError = t
            }
        }
        Result.failure(lastError ?: IllegalStateException("Gagal memuat alamat IP publik"))
    }

    /**
     * Best-effort lookup of the device's public IPv6 address (returns null on IPv4-only networks).
     */
    suspend fun fetchPublicIpv6(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(PUBLIC_IPV6_ENDPOINT)
                .header("Accept", "application/json")
                .get()
                .build()
            val body = executeRequest(req, ipv6ProbeClient)
            parseAndValidatePublicIp(body)?.takeIf { it.contains(':') }
        }.getOrNull()
    }

    private fun normalizePair(raw: String): String {
        val clean = raw.trim().uppercase(Locale.US).replace("/", "_").replace("-", "_")
        require(Regex("^[A-Z0-9]{2,10}_[A-Z0-9]{2,10}$").matches(clean)) {
            "Format pair harus seperti XEM_USDT"
        }
        return clean
    }

    private fun validatedUrl(url: String): String =
        NemAddressValidator.validateExchangeUrl(url).getOrThrow()

    private fun executeGet(url: String): String =
        executeRequest(Request.Builder().url(url).header("Accept", "application/json").get().build())

    private fun executeRequest(request: Request, client: OkHttpClient = httpClient): String {
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val safeMsg = body.take(180).ifBlank { "HTTP ${resp.code}" }
                throw IllegalStateException("Exchange HTTP ${resp.code}: $safeMsg")
            }
            return body
        }
    }

    private fun parseFlatPairs(raw: List<Any?>): List<OrderBookEntry> {
        val out = mutableListOf<OrderBookEntry>()
        var i = 0
        while (i + 1 < raw.size) {
            val price = raw[i]?.toString() ?: ""
            val qty = raw[i + 1]?.toString() ?: ""
            if (price.isNotEmpty() && qty.isNotEmpty()) out += OrderBookEntry(price, qty)
            i += 2
        }
        return out
    }
}
