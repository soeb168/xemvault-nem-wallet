package com.example.core.network

import com.example.core.security.NemAddressValidator
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DiscoveredNode(
    val url: String,
    val name: String,
    val region: String,
    val network: String,
    val isTls: Boolean,
    val source: String,
)

data class NemScanExplorerSnapshot(
    val sourceUrl: String,
    val reachable: Boolean,
    val statusMessage: String,
    val nodes: List<DiscoveredNode> = emptyList(),
    val blockHeight: Long = 0L,
    val chainScore: String = "",
)

/**
 * Automatically discovers live HTTP & HTTPS NEM NIS1 nodes and Explorer metadata from:
 * 1) https://nemscan.io/ (NEMSCAN explorer API, node directory & HTML advertised endpoints)
 * 2) Native NIS1 peer-list discovery (/node/peer-list/reachable & /node/peer-list/all)
 *    from currently known online nodes.
 *
 * Security hardening:
 * - followRedirects = false and followSslRedirects = false (no open redirect / downgrade)
 * - Strict HTTPS allowlist via NemAddressValidator.validateNemScanUrl for directory requests
 * - Strict URL validation via NemAddressValidator.validateNodeUrl for every discovered node
 * - Bounded response body reading (max 2 MB) to prevent unbounded memory allocation
 */
class NemScanNodeFetcher {
    companion object {
        const val NEMSCAN_BASE_URL = "https://nemscan.io/"
        const val SOURCE_LABEL = "nemscan.io"
        private const val MAX_BODY_BYTES = 2 * 1024 * 1024L
    }

    private val directoryClient = OkHttpClient.Builder()
        .connectTimeout(3_000, TimeUnit.MILLISECONDS)
        .readTimeout(3_500, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val hopUrl = chain.request().url.toString()
            NemAddressValidator.validateNemScanUrl(hopUrl).getOrElse { err ->
                throw java.io.IOException(err.message ?: "URL sumber nemscan.io tidak diizinkan")
            }
            chain.proceed(chain.request())
        }
        .retryOnConnectionFailure(true)
        .build()

    private val peerClient = OkHttpClient.Builder()
        .connectTimeout(4_500, TimeUnit.MILLISECONDS)
        .readTimeout(6_000, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val hopUrl = chain.request().url.toString()
            NemAddressValidator.validateNodeUrl(hopUrl).getOrElse { err ->
                throw java.io.IOException(err.message ?: "URL node peer tidak diizinkan")
            }
            chain.proceed(chain.request())
        }
        .retryOnConnectionFailure(true)
        .build()

    private val moshi = Moshi.Builder().build()

    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private val listAdapter = moshi.adapter<List<Map<String, Any?>>>(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java),
        )
    )

    private val nemScanNodeEndpoints = listOf(
        "${NEMSCAN_BASE_URL}api/nodes",
        "${NEMSCAN_BASE_URL}api/nodes.json",
        "${NEMSCAN_BASE_URL}nodes.json",
        "${NEMSCAN_BASE_URL}nodes",
        NEMSCAN_BASE_URL,
    )

    private val nemScanExplorerEndpoints = listOf(
        "${NEMSCAN_BASE_URL}api/status",
        "${NEMSCAN_BASE_URL}status.json",
        "${NEMSCAN_BASE_URL}api/nodes",
        "${NEMSCAN_BASE_URL}nodes",
        NEMSCAN_BASE_URL,
    )

    private val rawNodeUrlRegex = Regex(
        """https?://[a-zA-Z0-9.-]+:(?:7890|7891)(?:/[^\s"'<>]*)?""",
        RegexOption.IGNORE_CASE,
    )
    private val ipv4HostRegex = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")

    private fun readBodyBounded(body: ResponseBody?): String {
        if (body == null) return ""
        val source = body.source()
        source.request(MAX_BODY_BYTES + 1)
        val buffer = source.buffer
        val bytesToRead = minOf(buffer.size, MAX_BODY_BYTES)
        return buffer.readUtf8(bytesToRead)
    }

    suspend fun discoverNodes(
        seedNodeUrls: List<String>,
        network: String = "MAINNET",
        maxNodes: Int = 24,
    ): List<DiscoveredNode> = withContext(Dispatchers.IO) {
        val discovered = linkedMapOf<String, DiscoveredNode>()

        // 1) Primary source: https://nemscan.io/ (JSON directory, /nodes page, or embedded URLs)
        for (endpoint in nemScanNodeEndpoints) {
            if (discovered.size >= maxNodes) break
            val safeEndpoint = NemAddressValidator.validateNemScanUrl(endpoint).getOrNull() ?: continue
            runCatching {
                val req = Request.Builder()
                    .url(safeEndpoint)
                    .header("Accept", "application/json,text/html;q=0.9")
                    .header("User-Agent", "XemVault-Android/1.5")
                    .get()
                    .build()
                directoryClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = readBodyBounded(resp.body)
                    if (body.isBlank()) return@use
                    val fromJson = extractNodesFromNemScanJson(body, network)
                    fromJson.forEach { node ->
                        if (discovered.size < maxNodes) {
                            discovered.putIfAbsent(node.url, node)
                        }
                    }
                    if (fromJson.isEmpty()) {
                        extractNodesFromText(body, network, source = SOURCE_LABEL).forEach { node ->
                            if (discovered.size < maxNodes) {
                                discovered.putIfAbsent(node.url, node)
                            }
                        }
                    }
                }
            }
        }

        // 2) Native NIS1 peer-list discovery in parallel from known seed/online nodes (Mainnet & Testnet)
        if (discovered.size < maxNodes) {
            val validSeeds = seedNodeUrls.distinct()
                .mapNotNull { NemAddressValidator.validateNodeUrl(it).getOrNull()?.trimEnd('/') }
                .take(5)
            val peerNodes = coroutineScope {
                validSeeds.map { cleanBase ->
                    async {
                        val found = mutableListOf<DiscoveredNode>()
                        for (path in listOf("/node/peer-list/reachable", "/node/peer-list/all")) {
                            runCatching {
                                val req = Request.Builder().url("$cleanBase$path").get().build()
                                peerClient.newCall(req).execute().use { resp ->
                                    if (!resp.isSuccessful) return@use
                                    val body = readBodyBounded(resp.body)
                                    found.addAll(extractNodesFromPeerListJson(body, network))
                                }
                            }
                            if (found.isNotEmpty()) break
                        }
                        found
                    }
                }.awaitAll().flatten()
            }
            for (node in peerNodes) {
                if (discovered.size >= maxNodes) break
                discovered.putIfAbsent(node.url, node)
            }
        }

        // Prioritize HTTPS endpoints first
        discovered.values.sortedByDescending { it.isTls }.take(maxNodes)
    }

    /**
     * Checks https://nemscan.io/ for live explorer status, advertised nodes,
     * and optional block height/chain score metadata.
     */
    suspend fun fetchExplorerSnapshot(
        network: String = "MAINNET",
    ): NemScanExplorerSnapshot = withContext(Dispatchers.IO) {
        val discoveredNodes = linkedMapOf<String, DiscoveredNode>()
        var reachable = false
        var bestHeight = 0L
        var bestScore = ""

        val results = coroutineScope {
            nemScanExplorerEndpoints.map { endpoint ->
                async {
                    val safeEndpoint = NemAddressValidator.validateNemScanUrl(endpoint).getOrNull()
                        ?: return@async null
                    runCatching {
                        val req = Request.Builder()
                            .url(safeEndpoint)
                            .header("Accept", "application/json,text/html;q=0.9")
                            .header("User-Agent", "XemVault-Android/1.5")
                            .get()
                            .build()
                        directoryClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use null
                            val body = readBodyBounded(resp.body)
                            if (body.isBlank()) return@use Triple(true, 0L to "", emptyList<DiscoveredNode>())
                            var h = 0L
                            var s = ""
                            val trimmed = body.trim()
                            if (trimmed.startsWith("{")) {
                                runCatching {
                                    val obj = mapAdapter.fromJson(trimmed)
                                    h = (obj?.get("height") as? Number)?.toLong()
                                        ?: (obj?.get("blockHeight") as? Number)?.toLong()
                                        ?: (obj?.get("latestBlock") as? Number)?.toLong()
                                        ?: 0L
                                    s = ((obj?.get("chainScore") as? String)
                                        ?: (obj?.get("score") as? String)
                                        ?: "").take(64)
                                }
                            }
                            val found = mutableListOf<DiscoveredNode>()
                            found.addAll(extractNodesFromNemScanJson(body, network))
                            found.addAll(extractNodesFromText(body, network, source = SOURCE_LABEL))
                            Triple(true, h to s, found)
                        }
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }

        for ((ok, meta, nodes) in results) {
            if (ok) reachable = true
            if (meta.first > bestHeight) bestHeight = meta.first
            if (meta.second.isNotBlank() && bestScore.isBlank()) bestScore = meta.second
            nodes.forEach { node -> discoveredNodes.putIfAbsent(node.url, node) }
        }

        val status = when {
            reachable && discoveredNodes.isNotEmpty() ->
                "Terhubung ke nemscan.io (${discoveredNodes.size} node terdeteksi)"
            reachable ->
                "Sumber nemscan.io aktif • Sinkron blok via node NIS1"
            else ->
                "nemscan.io sedang tidak merespon • Menampilkan blok via node NIS1 aktif"
        }

        NemScanExplorerSnapshot(
            sourceUrl = NEMSCAN_BASE_URL,
            reachable = reachable,
            statusMessage = status,
            nodes = discoveredNodes.values.sortedByDescending { it.isTls },
            blockHeight = bestHeight,
            chainScore = bestScore,
        )
    }

    /**
     * Parses JSON from nemscan.io (supports top-level array `[...]` or wrapped object
     * `{"nodes":[...]}`, `{"data":[...]}`, `{"active":[...]}`) with strict URL validation.
     */
    fun extractNodesFromNemScanJson(
        rawJson: String,
        network: String = "MAINNET",
    ): List<DiscoveredNode> {
        val trimmed = rawJson.trim()
        if (trimmed.startsWith("[")) {
            return extractNodesFromNodeWatchJson(trimmed, network)
        }
        if (!trimmed.startsWith("{")) return emptyList()
        val root = runCatching { mapAdapter.fromJson(trimmed) }.getOrNull() ?: return emptyList()
        val candidateLists = buildList<List<*>> {
            (root["nodes"] as? List<*>)?.let { add(it) }
            (root["data"] as? List<*>)?.let { add(it) }
            (root["active"] as? List<*>)?.let { add(it) }
        }
        val result = linkedMapOf<String, DiscoveredNode>()
        for (list in candidateLists) {
            for (item in list) {
                when (item) {
                    is String -> {
                        val validated = NemAddressValidator.validateNodeUrl(item).getOrNull() ?: continue
                        val isTls = NemAddressValidator.isSecureHttps(validated)
                        val host = extractHost(validated)
                        result.putIfAbsent(
                            validated,
                            DiscoveredNode(
                                url = validated,
                                name = "$host (${if (isTls) "SSL" else "HTTP"})".take(32),
                                region = "$SOURCE_LABEL • ${if (isTls) "TLS" else "Live"}",
                                network = network,
                                isTls = isTls,
                                source = SOURCE_LABEL,
                            ),
                        )
                    }
                    is Map<*, *> -> {
                        val nodeNet = (item["network"] as? String)?.trim()?.uppercase(Locale.US)
                        if (!nodeNet.isNullOrBlank() && nodeNet != network.uppercase(Locale.US)) continue
                        val rawUrl = (item["url"] as? String)
                            ?: (item["endpoint"] as? String)
                            ?: buildUrlFromHostMap(item)
                        if (rawUrl.isNullOrBlank()) continue
                        val validated = NemAddressValidator.validateNodeUrl(rawUrl).getOrNull() ?: continue
                        val isTls = NemAddressValidator.isSecureHttps(validated)
                        val host = extractHost(validated)
                        val name = ((item["name"] as? String) ?: (item["label"] as? String))?.trim().orEmpty()
                            .ifBlank { host }
                            .take(32)
                        val region = ((item["region"] as? String) ?: "$SOURCE_LABEL • ${if (isTls) "TLS" else "Live"}").take(40)
                        if (!isTls && !ipv4HostRegex.matches(host)) {
                            NemAddressValidator.validateNodeUrl("https://$host:7891").getOrNull()?.let { tlsUrl ->
                                result.putIfAbsent(
                                    tlsUrl,
                                    DiscoveredNode(
                                        url = tlsUrl,
                                        name = "${name.take(26)} (SSL)",
                                        region = "$SOURCE_LABEL • TLS",
                                        network = network,
                                        isTls = true,
                                        source = SOURCE_LABEL,
                                    ),
                                )
                            }
                        }
                        result.putIfAbsent(
                            validated,
                            DiscoveredNode(
                                url = validated,
                                name = name,
                                region = region,
                                network = network,
                                isTls = isTls,
                                source = SOURCE_LABEL,
                            ),
                        )
                    }
                }
            }
        }
        if (result.isEmpty()) {
            // Also try native NIS1 peer-list schema inside JSON object
            return extractNodesFromPeerListJson(trimmed, network)
        }
        return result.values.toList()
    }

    private fun buildUrlFromHostMap(map: Map<*, *>): String? {
        val host = (map["host"] as? String)?.trim().orEmpty()
        if (host.isBlank()) return null
        val proto = ((map["protocol"] as? String) ?: "https").lowercase(Locale.US)
        val port = (map["port"] as? Number)?.toInt() ?: if (proto == "https") 7891 else 7890
        if (port !in 1..65535) return null
        val safeProto = if (proto == "https" || port == 7891) "https" else "http"
        return "$safeProto://$host:$port"
    }

    private fun extractHost(validatedUrl: String): String =
        validatedUrl.removePrefix("https://").removePrefix("http://").substringBefore(':').substringBefore('/')

    /**
     * Parses a JSON array of node entries (compatible with nemscan.io / nodewatch schemas),
     * preferring highest-block nodes and proposing HTTPS:7891 siblings for domain hosts.
     */
    fun extractNodesFromNodeWatchJson(
        rawJson: String,
        network: String = "MAINNET",
    ): List<DiscoveredNode> {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("[")) return emptyList()
        val parsed = runCatching { listAdapter.fromJson(trimmed) }.getOrNull() ?: return emptyList()

        data class RawEntry(val endpoint: String, val name: String, val height: Long)
        val entries = parsed.mapNotNull { obj ->
            val endpoint = ((obj["endpoint"] as? String) ?: (obj["url"] as? String))?.trim().orEmpty()
            if (endpoint.isBlank()) return@mapNotNull null
            val name = (obj["name"] as? String)?.trim().orEmpty()
            val height = (obj["height"] as? Number)?.toLong() ?: 0L
            RawEntry(endpoint = endpoint, name = name, height = height)
        }.sortedByDescending { it.height }

        val result = linkedMapOf<String, DiscoveredNode>()
        for (entry in entries) {
            val validated = NemAddressValidator.validateNodeUrl(entry.endpoint).getOrNull() ?: continue
            val isTls = NemAddressValidator.isSecureHttps(validated)
            val host = extractHost(validated)
            val lowerHost = host.lowercase(Locale.US)
            if (lowerHost == "localhost" || lowerHost == "0.0.0.0" || lowerHost == "::1" || lowerHost.startsWith("127.")) {
                continue
            }
            val displayName = entry.name.ifBlank { host }.take(32)
            // Propose HTTPS:7891 first for domain hosts (TLS certs are issued for hostnames, not raw IPs)
            if (!isTls && !ipv4HostRegex.matches(host)) {
                NemAddressValidator.validateNodeUrl("https://$host:7891").getOrNull()?.let { tlsUrl ->
                    result.putIfAbsent(
                        tlsUrl,
                        DiscoveredNode(
                            url = tlsUrl,
                            name = "${displayName.take(26)} (SSL)",
                            region = "$SOURCE_LABEL • TLS",
                            network = network,
                            isTls = true,
                            source = SOURCE_LABEL,
                        ),
                    )
                }
            }
            result.putIfAbsent(
                validated,
                DiscoveredNode(
                    url = validated,
                    name = displayName,
                    region = "$SOURCE_LABEL • Live",
                    network = network,
                    isTls = isTls,
                    source = SOURCE_LABEL,
                ),
            )
        }
        return result.values.toList()
    }

    /**
     * Pure parser helper exposed for unit testing.
     * Extracts and strictly validates http/https NEM endpoints from JSON or HTML text.
     */
    fun extractNodesFromText(
        rawBody: String,
        network: String,
        source: String = SOURCE_LABEL,
    ): List<DiscoveredNode> {
        val result = linkedMapOf<String, DiscoveredNode>()
        rawNodeUrlRegex.findAll(rawBody).forEach { match ->
            val candidate = match.value.trimEnd('/', ',', ';', '"', '\'')
            val validated = NemAddressValidator.validateNodeUrl(candidate).getOrNull() ?: return@forEach
            val isTls = NemAddressValidator.isSecureHttps(validated)
            val host = extractHost(validated)
            val lowerHost = host.lowercase(Locale.US)
            if (lowerHost == "localhost" || lowerHost == "0.0.0.0" || lowerHost == "::1" || lowerHost.startsWith("127.")) {
                return@forEach
            }
            result.putIfAbsent(
                validated,
                DiscoveredNode(
                    url = validated,
                    name = "$host (${if (isTls) "HTTPS" else "HTTP"})",
                    region = source,
                    network = network,
                    isTls = isTls,
                    source = source,
                ),
            )
        }
        return result.values.toList()
    }

    /**
     * Parses NIS1 /node/peer-list/reachable or /node/peer-list/all JSON responses
     * into validated http://<host>:7890 and https://<host>:7891 candidates.
     */
    @Suppress("UNCHECKED_CAST")
    fun extractNodesFromPeerListJson(
        rawJson: String,
        network: String,
    ): List<DiscoveredNode> {
        val result = linkedMapOf<String, DiscoveredNode>()
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return emptyList()

        runCatching {
            val root = mapAdapter.fromJson(trimmed) ?: return emptyList()
            val arrays = buildList<List<*>> {
                (root["data"] as? List<*>)?.let { add(it) }
                (root["active"] as? List<*>)?.let { add(it) }
            }
            for (arr in arrays) {
                for (entry in arr) {
                    val obj = entry as? Map<String, Any?> ?: continue
                    val endpoint = obj["endpoint"] as? Map<String, Any?> ?: continue
                    val host = (endpoint["host"] as? String)?.trim().orEmpty()
                    if (host.isBlank() || host.equals("localhost", true) || host.startsWith("127.")) continue
                    val protoRaw = ((endpoint["protocol"] as? String) ?: "http").lowercase(Locale.US)
                    val portRaw = (endpoint["port"] as? Number)?.toInt()
                        ?: if (protoRaw == "https") 7891 else 7890
                    val identity = obj["identity"] as? Map<String, Any?>
                    val identityName = (identity?.get("name") as? String)?.trim().orEmpty()
                    val displayName = identityName.ifBlank { host }

                    val meta = obj["metaData"] as? Map<String, Any?>
                    val netId = (meta?.get("networkId") as? Number)?.toInt() ?: 0
                    val nodeNet = when (netId) {
                        -104 -> "TESTNET"
                        104 -> "MAINNET"
                        else -> network
                    }
                    if (nodeNet != network) continue

                    val scheme = if (protoRaw == "https" || portRaw == 7891) "https" else "http"
                    val safePort = if (portRaw in 1..65535) portRaw else if (scheme == "https") 7891 else 7890
                    val primaryCandidate = "$scheme://$host:$safePort"
                    NemAddressValidator.validateNodeUrl(primaryCandidate).getOrNull()?.let { validUrl ->
                        val isTls = NemAddressValidator.isSecureHttps(validUrl)
                        result.putIfAbsent(
                            validUrl,
                            DiscoveredNode(
                                url = validUrl,
                                name = displayName.take(32),
                                region = "Auto Peer • $SOURCE_LABEL",
                                network = nodeNet,
                                isTls = isTls,
                                source = "peer-list",
                            ),
                        )
                    }

                    // Also propose HTTPS:7891 sibling for HTTP:7890 domain nodes so probing can upgrade to TLS when supported
                    if (scheme == "http" && safePort == 7890 && !ipv4HostRegex.matches(host)) {
                        NemAddressValidator.validateNodeUrl("https://$host:7891").getOrNull()?.let { tlsUrl ->
                            result.putIfAbsent(
                                tlsUrl,
                                DiscoveredNode(
                                    url = tlsUrl,
                                    name = "${displayName.take(26)} (SSL)",
                                    region = "Auto Peer TLS",
                                    network = nodeNet,
                                    isTls = true,
                                    source = "peer-list-tls",
                                ),
                            )
                        }
                    }
                }
            }
        }
        return result.values.toList()
    }
}
