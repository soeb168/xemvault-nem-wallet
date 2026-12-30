package com.example.core.network

import com.example.core.security.NemAddressValidator
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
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

/**
 * Automatically discovers live HTTP & HTTPS NEM NIS1 nodes by checking:
 * 1) https://nemscan.io (extracting any advertised http/https endpoints)
 * 2) Native NIS1 peer-list discovery (/node/peer-list/reachable & /node/peer-list/all)
 *    from currently known online nodes.
 * Every discovered URL is strictly validated through NemAddressValidator.validateNodeUrl.
 */
class NemScanNodeFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(4_500, TimeUnit.MILLISECONDS)
        .readTimeout(6_000, TimeUnit.MILLISECONDS)
        .followSslRedirects(false)
        .addNetworkInterceptor { chain ->
            val hopUrl = chain.request().url.toString()
            NemAddressValidator.validateNodeUrl(hopUrl).getOrElse { err ->
                throw java.io.IOException(err.message ?: "URL redirect node tidak diizinkan")
            }
            chain.proceed(chain.request())
        }
        .retryOnConnectionFailure(true)
        .build()

    private val mapAdapter = Moshi.Builder().build().adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private val listAdapter = Moshi.Builder().build().adapter<List<Map<String, Any?>>>(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java),
        )
    )

    private val nodeWatchMainnetEndpoint = "https://nodewatch.symbol.tools/api/nem/nodes"

    private val nemscanEndpoints = listOf(
        "https://nemscan.io/api/nodes",
        "https://nemscan.io/nodes.json",
        "https://nemscan.io/",
    )

    private val rawNodeUrlRegex = Regex("""https?://[a-zA-Z0-9.-]+:(?:7890|7891)(?:/[^\s"'<>]*)?""", RegexOption.IGNORE_CASE)
    private val ipv4HostRegex = Regex("""^\d{1,3}(?:\.\d{1,3}){3}$""")

    suspend fun discoverNodes(
        seedNodeUrls: List<String>,
        network: String = "MAINNET",
        maxNodes: Int = 24,
    ): List<DiscoveredNode> = withContext(Dispatchers.IO) {
        val discovered = linkedMapOf<String, DiscoveredNode>()

        // 1) Primary live JSON directory powering nemscan.io (Mainnet only)
        if (network.equals("MAINNET", ignoreCase = true)) {
            runCatching {
                val req = Request.Builder()
                    .url(nodeWatchMainnetEndpoint)
                    .header("Accept", "application/json")
                    .header("User-Agent", "XemVault-Android/1.0")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    extractNodesFromNodeWatchJson(body, network)
                        .forEach { node ->
                            if (discovered.size < maxNodes) {
                                discovered.putIfAbsent(node.url, node)
                            }
                        }
                }
            }
        }

        // 2) Try nemscan.io endpoints (JSON API or embedded URLs in HTML)
        if (discovered.size < maxNodes) {
            for (endpoint in nemscanEndpoints) {
                runCatching {
                    val req = Request.Builder()
                        .url(endpoint)
                        .header("Accept", "application/json,text/html;q=0.9")
                        .header("User-Agent", "XemVault-Android/1.0")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val body = resp.body?.string().orEmpty()
                        if (body.isBlank()) return@use
                        extractNodesFromText(body, network, source = "nemscan.io")
                            .forEach { node ->
                                discovered.putIfAbsent(node.url, node)
                            }
                    }
                }
                if (discovered.size >= maxNodes) break
            }
        }

        // 3) Live native NIS1 peer-list discovery (works for both Mainnet and Testnet)
        if (discovered.size < maxNodes) {
            for (seedUrl in seedNodeUrls.distinct().take(4)) {
                if (discovered.size >= maxNodes) break
                val cleanBase = seedUrl.trimEnd('/')
                for (path in listOf("/node/peer-list/reachable", "/node/peer-list/all")) {
                    runCatching {
                        val req = Request.Builder().url("$cleanBase$path").get().build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use
                            val body = resp.body?.string().orEmpty()
                            extractNodesFromPeerListJson(body, network)
                                .forEach { node ->
                                    if (discovered.size < maxNodes) {
                                        discovered.putIfAbsent(node.url, node)
                                    }
                                }
                        }
                    }
                    if (discovered.size >= maxNodes) break
                }
            }
        }

        // Prioritize HTTPS endpoints first
        discovered.values.sortedByDescending { it.isTls }.take(maxNodes)
    }

    /**
     * Parses live JSON array from https://nodewatch.symbol.tools/api/nem/nodes
     * (the crawler powering nemscan.io), preferring highest-block nodes and
     * proposing HTTPS:7891 siblings for domain hosts.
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
            val endpoint = (obj["endpoint"] as? String)?.trim().orEmpty()
            if (endpoint.isBlank()) return@mapNotNull null
            val name = (obj["name"] as? String)?.trim().orEmpty()
            val height = (obj["height"] as? Number)?.toLong() ?: 0L
            RawEntry(endpoint = endpoint, name = name, height = height)
        }.sortedByDescending { it.height }

        val result = linkedMapOf<String, DiscoveredNode>()
        for (entry in entries) {
            val validated = NemAddressValidator.validateNodeUrl(entry.endpoint).getOrNull() ?: continue
            val isTls = NemAddressValidator.isSecureHttps(validated)
            val host = validated.removePrefix("https://").removePrefix("http://").substringBefore(':').substringBefore('/')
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
                            region = "nemscan.io • TLS",
                            network = network,
                            isTls = true,
                            source = "nodewatch",
                        )
                    )
                }
            }
            result.putIfAbsent(
                validated,
                DiscoveredNode(
                    url = validated,
                    name = displayName,
                    region = "nemscan.io • Live",
                    network = network,
                    isTls = isTls,
                    source = "nodewatch",
                )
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
        source: String = "nemscan.io",
    ): List<DiscoveredNode> {
        val result = linkedMapOf<String, DiscoveredNode>()
        rawNodeUrlRegex.findAll(rawBody).forEach { match ->
            val candidate = match.value.trimEnd('/', ',', ';', '"', '\'')
            val validated = NemAddressValidator.validateNodeUrl(candidate).getOrNull() ?: return@forEach
            val isTls = NemAddressValidator.isSecureHttps(validated)
            val host = validated.removePrefix("https://").removePrefix("http://").substringBefore(':').substringBefore('/')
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
                )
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
                                region = "Auto Peer • nemscan.io",
                                network = nodeNet,
                                isTls = isTls,
                                source = "peer-list",
                            )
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
                                )
                            )
                        }
                    }
                }
            }
        }
        return result.values.toList()
    }
}
