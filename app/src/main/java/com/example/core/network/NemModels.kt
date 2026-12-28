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
    val message: NisMessage? = null,
    val otherTrans: NisOtherTransaction? = null,
)

@JsonClass(generateAdapter = true)
data class NisOtherTransaction(
    val amount: Long? = null,
    val recipient: String? = null,
    val message: NisMessage? = null,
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
    val defaults: List<SeedNode> = listOf(
        SeedNode(
            name = "HugeAlice 3",
            url = "https://hugealice3.nem.ninja:7891",
            region = "Global TLS",
            network = "MAINNET",
            isDefaultSeed = true,
        ),
        SeedNode(
            name = "Alice 2 (SSL)",
            url = "https://alice2.nem.ninja:7891",
            region = "Eropa",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Alice 3 (SSL)",
            url = "https://alice3.nem.ninja:7891",
            region = "Asia Pasifik",
            network = "MAINNET",
        ),
        SeedNode(
            name = "San NIS1 Node",
            url = "http://san.nem.ninja:7890",
            region = "Asia Tenggara",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Go NIS1 Node",
            url = "http://go.nem.ninja:7890",
            region = "Global",
            network = "MAINNET",
        ),
        SeedNode(
            name = "Nemp Mainnet",
            url = "http://nemp.nem.ninja:7890",
            region = "Amerika",
            network = "MAINNET",
        ),
        SeedNode(
            name = "HugeAlice Testnet",
            url = "https://hugealice2.nem.ninja:7891",
            region = "Testnet TLS",
            network = "TESTNET",
        ),
        SeedNode(
            name = "NIS1 Testnet",
            url = "http://hugetestalice.nem.ninja:7890",
            region = "Testnet Public",
            network = "TESTNET",
        ),
    )
}
