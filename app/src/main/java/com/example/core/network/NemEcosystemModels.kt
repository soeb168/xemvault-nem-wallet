package com.example.core.network

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class NisNamespacePageResponse(
    val data: List<NisNamespaceInfo> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisNamespaceInfo(
    val fqn: String = "",
    val owner: String = "",
    val height: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class NisNamespacePageWrappedResponse(
    val data: List<NisNamespaceMetaPair> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisNamespaceMetaPair(
    val meta: NisSimpleMeta? = null,
    val namespace: NisNamespaceInfo? = null,
)

@JsonClass(generateAdapter = true)
data class NisSimpleMeta(
    val id: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class NisOwnedMosaicsResponse(
    val data: List<NisMosaicAttachment> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisMosaicAttachment(
    val mosaicId: NisMosaicId? = null,
    val quantity: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class NisMosaicId(
    val namespaceId: String = "",
    val name: String = "",
) {
    val fullName: String get() = if (namespaceId.isNotBlank()) "$namespaceId:$name" else name
}

@JsonClass(generateAdapter = true)
data class NisMosaicSupplyResponse(
    val mosaicId: NisMosaicId? = null,
    val supply: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class NisMosaicDefinitionsResponse(
    val data: List<NisMosaicDefMetaPair> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisMosaicDefMetaPair(
    val meta: NisSimpleMeta? = null,
    val mosaic: NisMosaicDef? = null,
)

@JsonClass(generateAdapter = true)
data class NisMosaicDef(
    val creator: String = "",
    val id: NisMosaicId? = null,
    val description: String = "",
    val properties: List<NisMosaicProperty> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisMosaicProperty(
    val name: String = "",
    val value: String = "",
)

@JsonClass(generateAdapter = true)
data class NisAccountFullResponse(
    val meta: NisAccountFullMeta? = null,
    val account: NisAccountFullInfo? = null,
)

@JsonClass(generateAdapter = true)
data class NisAccountFullMeta(
    val status: String? = null,
    val remoteStatus: String? = null,
    val cosignatories: List<NisAccountFullInfo> = emptyList(),
    val cosignatoryOf: List<NisAccountFullInfo> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisAccountFullInfo(
    val address: String? = null,
    val balance: Long = 0L,
    val vestedBalance: Long = 0L,
    val importance: Double = 0.0,
    val harvestedBlocks: Long = 0L,
    val publicKey: String? = null,
    val multisigInfo: NisMultisigInfo? = null,
)

@JsonClass(generateAdapter = true)
data class NisMultisigInfo(
    val cosignatoriesCount: Int = 0,
    val minCosignatories: Int = 0,
)

@JsonClass(generateAdapter = true)
data class NisBlockHeightRequest(
    val height: Long,
)

@JsonClass(generateAdapter = true)
data class NisBlockResponse(
    val height: Long = 0L,
    val timeStamp: Long = 0L,
    val type: Int = 0,
    val version: Int = 0,
    val signer: String? = null,
    val prevBlockHash: NisHash? = null,
    val transactions: List<NisTransaction> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisChainScoreResponse(
    val score: String? = null,
)

@JsonClass(generateAdapter = true)
data class NisUnconfirmedTxResponse(
    val data: List<NisUnconfirmedMetaPair> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NisUnconfirmedMetaPair(
    val meta: NisTransactionMeta? = null,
    val transaction: NisTransaction? = null,
)
