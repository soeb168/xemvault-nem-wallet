package com.example.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class NisHeartbeatResponse(
    val code: Int = 0,
    val type: Int = 0,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisChainHeightResponse(
    val height: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class NisNodeInfoResponse(
    val endpoint: NisEndpoint? = null,
    val identity: NisIdentity? = null,
    val metaData: NisNodeMetaData? = null,
)

@JsonClass(generateAdapter = true)
data class NisEndpoint(
    val protocol: String? = null,
    val port: Int? = null,
    val host: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisIdentity(
    val name: String? = null,
    @Json(name = "public-key") val publicKey: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisNodeMetaData(
    val version: String? = null,
    val application: String? = null,
    val networkId: Int? = null,
    val platform: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisAccountMetaDataPair(
    val meta: NisAccountMeta? = null,
    val account: NisAccountInfo? = null,
)

@JsonClass(generateAdapter = true)
data class NisAccountMeta(
    val status: String? = null,
    val remoteStatus: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisAccountInfo(
    val address: String? = null,
    val balance: Long = 0L,
    val vestedBalance: Long = 0L,
    val importance: Double = 0.0,
    val harvestedBlocks: Long = 0L,
    val publicKey: String? = null,
    val label: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisTransfersResponse(
    val data: List<NisTransactionMetaPair> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisTransactionMetaPair(
    val meta: NisTransactionMeta? = null,
    val transaction: NisTransaction? = null,
)

@JsonClass(generateAdapter = true)
data class NisTransactionMeta(
    val id: Long = 0L,
    val height: Long = 0L,
    val hash: NisHash? = null,
    val data: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisHash(
    val data: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisTransaction(
    val timeStamp: Long = 0L,
    val amount: Long? = null,
    val fee: Long = 0L,
    val recipient: String? = null,
    val type: Int = 0,
    val deadline: Long = 0L,
    val signer: String? = null,
    val signature: String? = null,
    val message: NisMessage? = null,
    val mosaics: List<NisMosaicAttachment> = emptyList(),
    val otherTrans: NisOtherTransaction? = null,
)

@JsonClass(generateAdapter = true)
data class NisOtherTransaction(
    val type: Int = 0,
    val amount: Long? = null,
    val fee: Long? = null,
    val recipient: String? = null,
    val signer: String? = null,
    val message: NisMessage? = null,
    val mosaics: List<NisMosaicAttachment> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisMessage(
    val payload: String? = null,
    val type: Int? = null,
)

@JsonClass(generateAdapter = true)
data class NisHarvestsResponse(
    val data: List<NisHarvestInfo> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisHarvestInfo(
    val id: Long = 0L,
    val height: Long = 0L,
    val totalFee: Long = 0L,
    val timeStamp: Long = 0L,
    val difficulty: Long = 0L,
    val hash: NisHash? = null,
)

@JsonClass(generateAdapter = true)
data class NisAnnounceRequest(
    val data: String,
    val signature: String,
)

@JsonClass(generateAdapter = true)
data class NisAnnounceResponse(
    val type: Int = 0,
    val code: Int = 0,
    val message: String? = null,
    val transactionHash: NisHash? = null,
)

@JsonClass(generateAdapter = true)
data class NisNetworkTimeResponse(
    val sendTimeStamp: Long = 0L,
    val receiveTimeStamp: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class NisErrorResponse(
    val timeStamp: Long = 0L,
    val error: String? = null,
    val message: String? = null,
    val status: Int = 0,
)

data class SeedNode(
    val name: String,
    val url: String,
    val region: String,
    val network: String, // "MAINNET" or "TESTNET"
    val isDefaultSeed: Boolean = false,
)

/**
 * Curated real NEM NIS1 public infrastructure node endpoints.
 * Users can also add, pin, and set their own private/supernode URL as Default.
 */
object NemSeedNodes {
    const val DEFAULT_MAINNET_URL = "https://arasio.tsvr.net:7891"
    const val DEFAULT_TESTNET_URL = "https://ntn1.dusanjp.com:7891"

    /**
     * Retired seed URLs from earlier builds that are offline, refused, or misclassified.
     * Automatically pruned on startup for existing installations (custom nodes untouched).
     */
    val legacyDeadUrls: Set<String> = setOf(
        "https://hugealice3.nem.ninja:7891",
        "https://alice2.nem.ninja:7891",
        "https://alice3.nem.ninja:7891",
        "http://san.nem.ninja:7890",
        "http://go.nem.ninja:7890",
        "http://nemp.nem.ninja:7890",
        "https://hugealice2.nem.ninja:7891",
        "http://hugetestalice.nem.ninja:7890",
    )

    val defaults: List<SeedNode> = listOf(
        // Verified live MAINNET HTTPS (TLS :7891)
        SeedNode(
            name = "Arasio (SSL)",
            url = DEFAULT_MAINNET_URL,
            region = "Jepang TLS",
            network = "MAINNET",
            isDefaultSeed = true,
        ),
        SeedNode(
            name = "Awaodori (SSL)",
            url = "https://awaodori.kasanetalk.net:7891",
            region = "Jepang TLS",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Gomasio (SSL)",
            url = "https://gomasio.tsvr.net:7891",
            region = "Jepang TLS",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Yosakoi (SSL)",
            url = "https://yosakoi.kasanetalk.net:7891",
            region = "Jepang TLS",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Hanabi (SSL)",
            url = "https://hanabi.kasanetalk.net:7891",
            region = "Jepang TLS",
            network = "MAINNET",
        ),
        SeedNode(
            name = "DusanJP (SSL)",
            url = "https://1n.dusanjp.com:7891",
            region = "Jepang TLS",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Symbolism Nagoya (SSL)",
            url = "https://symbolism.from.nagoya:7891",
            region = "Jepang TLS",
            network = "MAINNET",
        ),
        SeedNode(
            name = "SioRamen (SSL)",
            url = "https://sioramen.tsvr.net:7891",
            region = "Jepang TLS",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Mosio (SSL)",
            url = "https://mosio.tsvr.net:7891",
            region = "Jepang TLS",
            network = "MAINNET",
        ),
        // Verified live MAINNET HTTP (:7890) fallback nodes
        SeedNode(
            name = "HugeAlice 3",
            url = "http://hugealice3.nem.ninja:7890",
            region = "Jerman HTTP",
            network = "MAINNET",
        ),
        SeedNode(
            name = "HugeAlice 2",
            url = "http://hugealice2.nem.ninja:7890",
            region = "Jerman HTTP",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Alpaquita",
            url = "http://75.119.142.41:7890",
            region = "Prancis HTTP",
            network = "MAINNET",
        ),
        // Verified live TESTNET HTTPS & HTTP nodes
        SeedNode(
            name = "Testnet 1a (SSL)",
            url = DEFAULT_TESTNET_URL,
            region = "Testnet TLS",
            network = "TESTNET",
        ),
        SeedNode(
            name = "Testnet 2a (SSL)",
            url = "https://ntn2.dusanjp.com:7891",
            region = "Testnet TLS",
            network = "TESTNET",
        ),
        SeedNode(
            name = "Ocracoke Testnet",
            url = "http://ocracoke.nemtest.net:7890",
            region = "Testnet HTTP",
            network = "TESTNET",
        ),
        SeedNode(
            name = "Tortuga Testnet",
            url = "http://tortuga.nemtest.net:7890",
            region = "Testnet HTTP",
            network = "TESTNET",
        ),
        SeedNode(
            name = "Libertalia Testnet",
            url = "http://libertalia.nemtest.net:7890",
            region = "Testnet HTTP",
            network = "TESTNET",
        ),
    )
}
