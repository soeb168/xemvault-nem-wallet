package com.example.core.network

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class NodeProbeResult(
    val url: String,
    val online: Boolean,
    val latencyMs: Long,
    val blockHeight: Long,
    val nodeVersion: String,
    val nodeIdentityName: String?,
    val statusMessage: String,
    val isTls: Boolean,
    val networkId: Int = 0,
)

/**
 * Thrown when a NEM NIS1 node returns a deterministic validation or HTTP 4xx rejection.
 * Callers should NOT retry the exact same signed payload on another node for these errors.
 */
class NisRejectionException(
    val code: Int,
    val rawMessage: String?,
    message: String,
) : IOException(message)

object NisErrorMapper {
    fun formatRejection(rawMessage: String?, code: Int = 0): String {
        val raw = rawMessage.orEmpty().trim()
        val upper = raw.uppercase()
        return when {
            upper.contains("TIMESTAMP_TOO_FAR_IN_FUTURE") ->
                "Waktu transaksi terlalu maju dari jam jaringan node. Pastikan waktu perangkat sinkron atau gunakan tombol Ambil Waktu Node."
            upper.contains("PAST_DEADLINE") || upper.contains("TOO_FAR_IN_PAST") ->
                "Batas waktu (deadline) transaksi sudah kedaluwarsa. Silakan buat ulang atau perpanjang deadline."
            upper.contains("SIGNATURE_NOT_VERIFIABLE") ->
                "Tanda tangan kriptografi tidak valid atau tidak cocok dengan pengirim/jaringan."
            upper.contains("INSUFFICIENT_FEE") ->
                "Biaya jaringan NIS1 kurang dari minimum yang diminta node."
            upper.contains("INSUFFICIENT_BALANCE") ->
                "Saldo XEM akun pengirim tidak mencukupi (termasuk biaya jaringan)."
            upper.contains("WRONG_NETWORK") || upper.contains("INVALID_VERSION") ->
                "Jaringan transaksi (Mainnet/Testnet) tidak cocok dengan node tujuan."
            upper.contains("MESSAGE_TOO_LARGE") ->
                "Pesan transaksi melebihi batas maksimum 1024 byte."
            upper.contains("DESTINATION_EMPTY") || upper.contains("INVALID_ADDRESS") ->
                "Alamat penerima tidak valid menurut node NIS1."
            upper.contains("TRANSACTION_CACHE_TOO_FULL") ->
                "Cache transaksi node sedang penuh. Coba lagi sebentar atau ganti node."
            upper.contains("SELF_SIGNED") || upper.contains("NOT_ALLOWED") ->
                "Transaksi tidak diizinkan oleh node ini."
            upper.contains("UNKNOWN_ERROR") ->
                "Node mengalami kesalahan internal (FAILURE_UNKNOWN_ERROR). Coba node lain."
            raw.isNotBlank() ->
                if (code != 0) "$raw (kode $code)" else raw
            code != 0 ->
                "Transaksi ditolak node (kode $code)."
            else ->
                "Transaksi ditolak node."
        }
    }
}

/**
 * Lightweight, real NEM NIS1 REST client powered by OkHttp + Moshi.
 * Dynamically targets any selected node URL with tight timeouts for fast failover.
 * Never logs private keys, signatures, or sensitive payloads.
 */
class NemNisClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4_500, TimeUnit.MILLISECONDS)
        .readTimeout(6_000, TimeUnit.MILLISECONDS)
        .writeTimeout(6_000, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .addInterceptor { chain ->
            val reqUrl = chain.request().url.toString()
            com.example.core.security.NemAddressValidator.validateNodeUrl(reqUrl).getOrElse { err ->
                throw IOException(err.message ?: "URL node tidak diizinkan")
            }
            chain.proceed(chain.request())
        }
        .retryOnConnectionFailure(true)
        .build()

    private val probeClient: OkHttpClient = httpClient.newBuilder()
        .connectTimeout(5_000, TimeUnit.MILLISECONDS)
        .readTimeout(5_500, TimeUnit.MILLISECONDS)
        .build()

    private val noRedirectClient: OkHttpClient = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private fun safeQuery(value: String): String =
        java.net.URLEncoder.encode(value.trim(), "UTF-8")

    private val heartbeatAdapter = moshi.adapter(NisHeartbeatResponse::class.java)
    private val heightAdapter = moshi.adapter(NisChainHeightResponse::class.java)
    private val nodeInfoAdapter = moshi.adapter(NisNodeInfoResponse::class.java)
    private val accountAdapter = moshi.adapter(NisAccountMetaDataPair::class.java)
    private val transfersAdapter = moshi.adapter(NisTransfersResponse::class.java)
    private val harvestsAdapter = moshi.adapter(NisHarvestsResponse::class.java)
    private val announceReqAdapter = moshi.adapter(NisAnnounceRequest::class.java)
    private val announceResAdapter = moshi.adapter(NisAnnounceResponse::class.java)
    private val networkTimeAdapter = moshi.adapter(NisNetworkTimeResponse::class.java)
    private val errorResAdapter = moshi.adapter(NisErrorResponse::class.java)
    private val namespaceInfoAdapter = moshi.adapter(NisNamespaceInfo::class.java)
    private val namespacePageAdapter = moshi.adapter(NisNamespacePageResponse::class.java)
    private val namespaceWrappedAdapter = moshi.adapter(NisNamespacePageWrappedResponse::class.java)
    private val ownedMosaicsAdapter = moshi.adapter(NisOwnedMosaicsResponse::class.java)
    private val mosaicSupplyAdapter = moshi.adapter(NisMosaicSupplyResponse::class.java)
    private val mosaicDefsAdapter = moshi.adapter(NisMosaicDefinitionsResponse::class.java)
    private val accountFullAdapter = moshi.adapter(NisAccountFullResponse::class.java)
    private val blockReqAdapter = moshi.adapter(NisBlockHeightRequest::class.java)
    private val blockResAdapter = moshi.adapter(NisBlockResponse::class.java)
    private val chainScoreAdapter = moshi.adapter(NisChainScoreResponse::class.java)
    private val txMetaPairAdapter = moshi.adapter(NisTransactionMetaPair::class.java)
    private val unconfirmedAdapter = moshi.adapter(NisUnconfirmedTxResponse::class.java)

    suspend fun probeNode(baseUrl: String): NodeProbeResult = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trimEnd('/')
        val isTls = cleanUrl.startsWith("https://", ignoreCase = true)
        val startNs = System.nanoTime()
        try {
            val hbReq = Request.Builder().url("$cleanUrl/heartbeat").get().build()
            var hbOk = false
            var hbStatusCode = 0
            var hbStatusMsg = ""
            runCatching {
                probeClient.newCall(hbReq).execute().use { resp ->
                    hbStatusCode = resp.code
                    if (resp.isSuccessful) {
                        val hbBody = resp.body?.string().orEmpty()
                        val heartbeat = runCatching { heartbeatAdapter.fromJson(hbBody) }.getOrNull()
                        if (heartbeat != null && heartbeat.code == 1) {
                            hbOk = true
                        } else {
                            hbStatusMsg = heartbeat?.message ?: "Node tidak siap"
                        }
                    } else {
                        hbStatusMsg = "HTTP ${resp.code}"
                    }
                }
            }.onFailure { err ->
                hbStatusMsg = err.message?.take(48) ?: "Timeout"
            }

            // Some reverse-proxied supernodes block or alter /heartbeat while still serving /chain/height and /node/info.
            if (!hbOk && hbStatusCode in listOf(0, 404, 405, 501)) {
                val (fallbackHeight, fallbackInfo) = coroutineScope {
                    val hDef = async {
                        runCatching {
                            val hReq = Request.Builder().url("$cleanUrl/chain/height").get().build()
                            probeClient.newCall(hReq).execute().use { resp ->
                                if (!resp.isSuccessful) 0L
                                else heightAdapter.fromJson(resp.body?.string().orEmpty())?.height ?: 0L
                            }
                        }.getOrDefault(0L)
                    }
                    val iDef = async {
                        runCatching {
                            val iReq = Request.Builder().url("$cleanUrl/node/info").get().build()
                            probeClient.newCall(iReq).execute().use { resp ->
                                if (!resp.isSuccessful) null
                                else nodeInfoAdapter.fromJson(resp.body?.string().orEmpty())
                            }
                        }.getOrNull()
                    }
                    hDef.await() to iDef.await()
                }
                val latencyMs = elapsedMs(startNs)
                if (fallbackHeight > 0L || fallbackInfo?.metaData?.version != null) {
                    return@withContext NodeProbeResult(
                        url = cleanUrl,
                        online = true,
                        latencyMs = latencyMs,
                        blockHeight = fallbackHeight,
                        nodeVersion = fallbackInfo?.metaData?.version ?: "NIS1",
                        nodeIdentityName = fallbackInfo?.identity?.name,
                        statusMessage = "Aktif",
                        isTls = isTls,
                        networkId = fallbackInfo?.metaData?.networkId ?: 0,
                    )
                }
                return@withContext NodeProbeResult(
                    url = cleanUrl,
                    online = false,
                    latencyMs = latencyMs,
                    blockHeight = 0L,
                    nodeVersion = "—",
                    nodeIdentityName = null,
                    statusMessage = hbStatusMsg.ifBlank { "Node tidak merespon" },
                    isTls = isTls,
                )
            }

            val latencyMs = elapsedMs(startNs)
            if (!hbOk) {
                return@withContext NodeProbeResult(
                    url = cleanUrl,
                    online = false,
                    latencyMs = latencyMs,
                    blockHeight = 0L,
                    nodeVersion = "—",
                    nodeIdentityName = null,
                    statusMessage = hbStatusMsg.ifBlank { "Node tidak siap" },
                    isTls = isTls,
                )
            }

            val (height, info) = coroutineScope {
                val hDef = async {
                    runCatching {
                        val hReq = Request.Builder().url("$cleanUrl/chain/height").get().build()
                        probeClient.newCall(hReq).execute().use { resp ->
                            if (!resp.isSuccessful) 0L
                            else heightAdapter.fromJson(resp.body?.string().orEmpty())?.height ?: 0L
                        }
                    }.getOrDefault(0L)
                }
                val iDef = async {
                    runCatching {
                        val iReq = Request.Builder().url("$cleanUrl/node/info").get().build()
                        probeClient.newCall(iReq).execute().use { resp ->
                            if (!resp.isSuccessful) null
                            else nodeInfoAdapter.fromJson(resp.body?.string().orEmpty())
                        }
                    }.getOrNull()
                }
                hDef.await() to iDef.await()
            }

            NodeProbeResult(
                url = cleanUrl,
                online = true,
                latencyMs = latencyMs,
                blockHeight = height,
                nodeVersion = info?.metaData?.version ?: "NIS1",
                nodeIdentityName = info?.identity?.name,
                statusMessage = "Aktif",
                isTls = isTls,
                networkId = info?.metaData?.networkId ?: 0,
            )
        } catch (e: IOException) {
            NodeProbeResult(
                url = cleanUrl,
                online = false,
                latencyMs = elapsedMs(startNs),
                blockHeight = 0L,
                nodeVersion = "—",
                nodeIdentityName = null,
                statusMessage = e.message?.take(48) ?: "Timeout",
                isTls = isTls,
            )
        } catch (e: Exception) {
            NodeProbeResult(
                url = cleanUrl,
                online = false,
                latencyMs = elapsedMs(startNs),
                blockHeight = 0L,
                nodeVersion = "—",
                nodeIdentityName = null,
                statusMessage = "Respon tidak valid",
                isTls = isTls,
            )
        }
    }

    suspend fun getAccount(baseUrl: String, address: String): Result<NisAccountMetaDataPair> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${baseUrl.trimEnd('/')}/account/get?address=${safeQuery(address)}"
                val req = Request.Builder().url(url).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} dari node")
                    val body = resp.body?.string().orEmpty()
                    accountAdapter.fromJson(body) ?: throw IOException("Data akun kosong")
                }
            }
        }

    suspend fun getTransfers(baseUrl: String, address: String): Result<List<NisTransactionMetaPair>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${baseUrl.trimEnd('/')}/account/transfers/all?address=${safeQuery(address)}"
                val req = Request.Builder().url(url).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} dari node")
                    val body = resp.body?.string().orEmpty()
                    transfersAdapter.fromJson(body)?.data.orEmpty()
                }
            }
        }

    suspend fun getHarvests(baseUrl: String, address: String): Result<List<NisHarvestInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${baseUrl.trimEnd('/')}/account/harvests?address=${safeQuery(address)}"
                val req = Request.Builder().url(url).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} dari node")
                    val body = resp.body?.string().orEmpty()
                    harvestsAdapter.fromJson(body)?.data.orEmpty()
                }
            }
        }

    /**
     * Fetches the synchronized NEM network time (seconds since NEM Genesis Epoch)
     * from the node's `/time-sync/network-time` endpoint.
     */
    suspend fun getNetworkTimeSeconds(baseUrl: String): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${baseUrl.trimEnd('/')}/time-sync/network-time"
            val req = Request.Builder().url(url).get().build()
            probeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IOException("HTTP ${resp.code} saat sinkron waktu node")
                val body = resp.body?.string().orEmpty()
                val parsed = networkTimeAdapter.fromJson(body)
                    ?: throw IOException("Respon waktu jaringan kosong")
                val ms = if (parsed.receiveTimeStamp > 0L) parsed.receiveTimeStamp else parsed.sendTimeStamp
                require(ms > 0L) { "Timestamp jaringan node tidak valid" }
                ms / 1000L
            }
        }
    }

    suspend fun announceTransaction(
        baseUrl: String,
        dataHex: String,
        signatureHex: String,
    ): Result<NisAnnounceResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = announceReqAdapter.toJson(NisAnnounceRequest(dataHex.trim(), signatureHex.trim()))
            val validBase = com.example.core.security.NemAddressValidator.validateNodeUrl(baseUrl).getOrThrow()
            val req = Request.Builder()
                .url("${validBase.trimEnd('/')}/transaction/announce")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            noRedirectClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errMsg = runCatching { errorResAdapter.fromJson(body)?.message }.getOrNull()
                        ?: runCatching { announceResAdapter.fromJson(body)?.message }.getOrNull()
                    if (resp.code in 400..499) {
                        val readable = NisErrorMapper.formatRejection(errMsg ?: body.take(120), resp.code)
                        throw NisRejectionException(resp.code, errMsg, readable)
                    }
                    throw IOException("Gagal broadcast (HTTP ${resp.code}): ${errMsg ?: body.take(120)}")
                }
                val parsed = announceResAdapter.fromJson(body)
                    ?: throw IOException("Respon announce tidak valid")
                if (parsed.code != 1) {
                    val readable = NisErrorMapper.formatRejection(parsed.message, parsed.code)
                    parsed.copy(message = readable)
                } else {
                    parsed
                }
            }
        }
    }

    /**
     * Checks a user-configured custom payout endpoint URL or NIS1 supernode via HTTP GET.
     * For NIS1 supernodes (isNisNode = true), checks `/heartbeat` (and `/chain/height` fallback)
     * instead of `/` which commonly returns HTTP 404. Never sends private keys or wallet secrets.
     */
    suspend fun pingPayoutEndpoint(
        endpointUrl: String,
        isNisNode: Boolean = false,
    ): Result<Pair<Int, Long>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val validUrl = com.example.core.security.NemAddressValidator.validateNodeUrl(endpointUrl).getOrThrow()
                val cleanBase = validUrl.trimEnd('/')
                val startNs = System.nanoTime()
                if (isNisNode) {
                    val hbReq = Request.Builder().url("$cleanBase/heartbeat").get().build()
                    val hbRes = runCatching {
                        probeClient.newCall(hbReq).execute().use { resp -> resp.code }
                    }.getOrNull()
                    if (hbRes != null && hbRes in 200..299) {
                        return@runCatching Pair(hbRes, elapsedMs(startNs))
                    }
                    // Fallback to /chain/height for reverse-proxied supernodes
                    val heightReq = Request.Builder().url("$cleanBase/chain/height").get().build()
                    probeClient.newCall(heightReq).execute().use { resp ->
                        Pair(resp.code, elapsedMs(startNs))
                    }
                } else {
                    val req = Request.Builder().url(validUrl).get().build()
                    noRedirectClient.newCall(req).execute().use { resp ->
                        Pair(resp.code, elapsedMs(startNs))
                    }
                }
            }
        }

    private fun elapsedMs(startNs: Long): Long =
        ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

    suspend fun lookupNamespace(baseUrl: String, fqn: String): Result<NisNamespaceInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safe = java.net.URLEncoder.encode(fqn.trim().lowercase(), "UTF-8")
                val req = Request.Builder().url("${baseUrl.trimEnd('/')}/namespace?namespace=$safe").get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.code == 404) return@use null
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank() || body == "{}") null else namespaceInfoAdapter.fromJson(body)
                }
            }
        }

    suspend fun getAccountNamespaces(baseUrl: String, address: String): Result<List<NisNamespaceInfo>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/account/namespace/page?address=${safeQuery(address)}")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    val body = resp.body?.string().orEmpty()
                    // NIS1 nodes return either flat list or meta-wrapped list depending on version
                    val wrapped = runCatching { namespaceWrappedAdapter.fromJson(body)?.data }.getOrNull()
                    if (!wrapped.isNullOrEmpty() && wrapped.any { it.namespace != null }) {
                        wrapped.mapNotNull { it.namespace }
                    } else {
                        namespacePageAdapter.fromJson(body)?.data.orEmpty()
                    }
                }
            }
        }

    suspend fun getOwnedMosaics(baseUrl: String, address: String): Result<List<NisMosaicAttachment>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/account/mosaic/owned?address=${safeQuery(address)}")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    ownedMosaicsAdapter.fromJson(resp.body?.string().orEmpty())?.data.orEmpty()
                }
            }
        }

    suspend fun getMosaicSupply(baseUrl: String, namespaceId: String, name: String): Result<NisMosaicSupplyResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val ns = java.net.URLEncoder.encode(namespaceId.trim().lowercase(), "UTF-8")
                val nm = java.net.URLEncoder.encode(name.trim().lowercase(), "UTF-8")
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/mosaic/supply?mosaicId.namespaceId=$ns&mosaicId.name=$nm")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    mosaicSupplyAdapter.fromJson(resp.body?.string().orEmpty())
                        ?: throw IOException("Data supply kosong")
                }
            }
        }

    suspend fun getAccountMosaicDefinitions(baseUrl: String, address: String): Result<List<NisMosaicDef>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/account/mosaic/definition/page?address=${safeQuery(address)}")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    mosaicDefsAdapter.fromJson(resp.body?.string().orEmpty())?.data
                        ?.mapNotNull { it.mosaic }.orEmpty()
                }
            }
        }

    suspend fun getAccountFull(baseUrl: String, address: String): Result<NisAccountFullResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/account/get?address=${safeQuery(address)}")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    accountFullAdapter.fromJson(resp.body?.string().orEmpty())
                        ?: throw IOException("Data akun kosong")
                }
            }
        }

    suspend fun getUnconfirmedTransactions(baseUrl: String, address: String): Result<List<NisUnconfirmedMetaPair>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/account/unconfirmedTransactions?address=${safeQuery(address)}")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    unconfirmedAdapter.fromJson(resp.body?.string().orEmpty())?.data.orEmpty()
                }
            }
        }

    suspend fun getBlockAtHeight(baseUrl: String, height: Long): Result<NisBlockResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = blockReqAdapter.toJson(NisBlockHeightRequest(height))
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/block/at/public")
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    blockResAdapter.fromJson(resp.body?.string().orEmpty())
                        ?: throw IOException("Blok tidak ditemukan")
                }
            }
        }

    suspend fun getChainHeight(baseUrl: String): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/chain/height")
                    .get().build()
                probeClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    heightAdapter.fromJson(resp.body?.string().orEmpty())?.height
                        ?: throw IOException("Tinggi blok tidak tersedia")
                }
            }
        }

    suspend fun getChainScore(baseUrl: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/chain/score")
                    .get().build()
                probeClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    chainScoreAdapter.fromJson(resp.body?.string().orEmpty())?.score.orEmpty()
                }
            }
        }

    suspend fun getLastBlock(baseUrl: String): Result<NisBlockResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/chain/last-block")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    blockResAdapter.fromJson(resp.body?.string().orEmpty())
                        ?: throw IOException("Blok terakhir kosong")
                }
            }
        }

    suspend fun getRecentBlocks(
        baseUrl: String,
        count: Int = 8,
    ): Result<Pair<Long, List<NisBlockResponse>>> = withContext(Dispatchers.IO) {
        runCatching {
            val tipHeight = getChainHeight(baseUrl).getOrElse {
                getLastBlock(baseUrl).getOrThrow().height
            }
            require(tipHeight > 0L) { "Tinggi blok node tidak valid" }
            val safeCount = count.coerceIn(1, 15)
            val startHeight = (tipHeight - safeCount + 1).coerceAtLeast(1L)
            val heights = (tipHeight downTo startHeight).toList()
            val blocks = coroutineScope {
                heights.map { h ->
                    async { getBlockAtHeight(baseUrl, h).getOrNull() }
                }.awaitAll().filterNotNull().sortedByDescending { it.height }
            }
            require(blocks.isNotEmpty()) { "Gagal memuat blok terbaru dari node aktif" }
            Pair(tipHeight, blocks)
        }
    }

    suspend fun getTransactionByHash(baseUrl: String, hash: String): Result<NisTransactionMetaPair> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safe = java.net.URLEncoder.encode(hash.trim(), "UTF-8")
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/transaction/get?hash=$safe")
                    .get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    txMetaPairAdapter.fromJson(resp.body?.string().orEmpty())
                        ?: throw IOException("Transaksi tidak ditemukan")
                }
            }
        }
}
