package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.TransactionEntity
import com.example.core.data.XemRepository
import com.example.core.network.NemScanNodeFetcher
import com.example.core.network.NisAccountFullResponse
import com.example.core.network.NisBlockResponse
import com.example.core.network.NisMosaicAttachment
import com.example.core.network.NisMosaicDef
import com.example.core.network.NisMosaicSupplyResponse
import com.example.core.network.NisNamespaceInfo
import com.example.core.network.NisTransactionMetaPair
import com.example.core.network.NisUnconfirmedMetaPair
import com.example.core.security.NemAddressValidator
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EcosystemUiState(
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    // Namespace
    val accountNamespaces: List<NisNamespaceInfo> = emptyList(),
    val namespaceSearchDone: Boolean = false,
    val namespaceLookupResult: NisNamespaceInfo? = null,
    // Mosaic
    val ownedMosaics: List<NisMosaicAttachment> = emptyList(),
    val mosaicDefinitions: List<NisMosaicDef> = emptyList(),
    val mosaicSupplyResult: NisMosaicSupplyResponse? = null,
    // Multisig / Smart Contract
    val multisigAccount: NisAccountFullResponse? = null,
    val unconfirmedTxs: List<NisUnconfirmedMetaPair> = emptyList(),
    // Explorer & nemscan.io source
    val explorerAccount: NisAccountFullResponse? = null,
    val explorerBlock: NisBlockResponse? = null,
    val explorerTx: NisTransactionMetaPair? = null,
    val explorerTxStatus: String = "", // "CONFIRMED", "PENDING", "FAILED", "NOT_FOUND"
    val explorerLocalTx: TransactionEntity? = null,
    val explorerTxNote: String = "",
    val explorerSourceUrl: String = NemScanNodeFetcher.NEMSCAN_BASE_URL,
    val explorerSourceReachable: Boolean = false,
    val explorerSourceStatus: String = "",
    // Live Network Activity Feed
    val isLoadingLiveFeed: Boolean = false,
    val liveBlockHeight: Long = 0L,
    val liveChainScore: String = "",
    val recentBlocks: List<NisBlockResponse> = emptyList(),
    val liveFeedUpdatedAtMs: Long = 0L,
    val liveFeedError: String? = null,
    val autoRefreshEnabled: Boolean = true,
    val expandedBlockHeight: Long? = null,
)

class NemEcosystemViewModel(private val repository: XemRepository) : ViewModel() {
    private val _state = MutableStateFlow(EcosystemUiState())
    val state: StateFlow<EcosystemUiState> = _state.asStateFlow()

    fun loadForWallet(address: String) {
        if (!NemAddressValidator.isValidAddress(address)) return
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, statusMessage = null) }
            val nsRes = repository.getAccountNamespaces(address)
            val mosRes = repository.getOwnedMosaics(address)
            val defRes = repository.getAccountMosaicDefinitions(address)
            val fullRes = repository.getAccountFull(address)
            val uncRes = repository.getUnconfirmedTransactions(address)
            _state.update {
                it.copy(
                    isBusy = false,
                    accountNamespaces = nsRes.getOrDefault(emptyList()),
                    ownedMosaics = mosRes.getOrDefault(emptyList()),
                    mosaicDefinitions = defRes.getOrDefault(emptyList()),
                    multisigAccount = fullRes.getOrNull(),
                    unconfirmedTxs = uncRes.getOrDefault(emptyList()),
                    statusMessage = "Data ekosistem NEM disinkronkan dari node aktif",
                )
            }
        }
    }

    fun checkNamespaceAvailability(fqn: String) {
        val clean = fqn.trim().lowercase()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, namespaceSearchDone = false, statusMessage = null) }
            val res = repository.lookupNamespace(clean)
            res.fold(
                onSuccess = { info ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            namespaceSearchDone = true,
                            namespaceLookupResult = info,
                            statusMessage = if (info == null) {
                                "Namespace '$clean' tersedia untuk didaftarkan!"
                            } else {
                                "Namespace '$clean' sudah terdaftar di blok #${info.height}"
                            },
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            namespaceSearchDone = false,
                            statusMessage = "Gagal memeriksa namespace: ${err.message}",
                        )
                    }
                },
            )
        }
    }

    fun lookupMosaicSupply(namespaceId: String, name: String) {
        if (namespaceId.isBlank() || name.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, statusMessage = null) }
            repository.getMosaicSupply(namespaceId, name).fold(
                onSuccess = { supply ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            mosaicSupplyResult = supply,
                            statusMessage = "Supply mosaic ditemukan: ${supply.supply}",
                        )
                    }
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            mosaicSupplyResult = null,
                            statusMessage = "Mosaic tidak ditemukan: ${err.message}",
                        )
                    }
                },
            )
        }
    }

    fun inspectMultisigAccount(rawAddress: String) {
        if (!NemAddressValidator.isValidAddress(rawAddress)) {
            _state.update { it.copy(statusMessage = "Format alamat NEM tidak valid (40 karakter Base32)") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, statusMessage = null) }
            val fullRes = repository.getAccountFull(rawAddress)
            val uncRes = repository.getUnconfirmedTransactions(rawAddress)
            fullRes.fold(
                onSuccess = { info ->
                    _state.update {
                        it.copy(
                            isBusy = false,
                            multisigAccount = info,
                            unconfirmedTxs = uncRes.getOrDefault(emptyList()),
                            statusMessage = "Status kontrak multisig dimuat",
                        )
                    }
                },
                onFailure = { err ->
                    _state.update { it.copy(isBusy = false, statusMessage = "Gagal memuat akun: ${err.message}") }
                },
            )
        }
    }

    fun exploreAddress(rawAddress: String) {
        if (!NemAddressValidator.isValidAddress(rawAddress)) {
            _state.update { it.copy(statusMessage = "Alamat NEM harus 40 karakter Base32 diawali N/T") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, statusMessage = null) }
            repository.getAccountFull(rawAddress).fold(
                onSuccess = { acc ->
                    _state.update { it.copy(isBusy = false, explorerAccount = acc, statusMessage = "Data akun berhasil dimuat") }
                },
                onFailure = { err ->
                    _state.update { it.copy(isBusy = false, explorerAccount = null, statusMessage = "Gagal memuat akun: ${err.message}") }
                },
            )
        }
    }

    fun exploreBlock(heightStr: String) {
        val height = heightStr.trim().toLongOrNull()
        if (height == null || height <= 0L) {
            _state.update { it.copy(statusMessage = "Masukkan nomor blok valid (> 0)") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isBusy = true, statusMessage = null) }
            repository.getBlockAtHeight(height).fold(
                onSuccess = { blk ->
                    _state.update { it.copy(isBusy = false, explorerBlock = blk, statusMessage = "Blok #$height ditemukan") }
                },
                onFailure = { err ->
                    _state.update { it.copy(isBusy = false, explorerBlock = null, statusMessage = "Gagal memuat blok: ${err.message}") }
                },
            )
        }
    }

    fun exploreTransaction(hash: String, activeWalletAddress: String = "") {
        val clean = hash.trim()
        if (clean.length < 12) {
            _state.update { it.copy(statusMessage = "Masukkan hash transaksi hex yang valid") }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isBusy = true,
                    statusMessage = null,
                    explorerTx = null,
                    explorerLocalTx = null,
                    explorerTxStatus = "",
                    explorerTxNote = "",
                )
            }
            val localTx = runCatching { repository.getLocalTransaction(clean) }.getOrNull()
            val chainRes = if (clean.startsWith("pending-")) {
                Result.failure(IllegalStateException("Transaksi lokal masih diproses"))
            } else {
                repository.getTransactionByHash(clean)
            }

            if (chainRes.isSuccess) {
                val txPair = chainRes.getOrThrow()
                val height = txPair.meta?.height ?: 0L
                val isConfirmed = height > 0L
                _state.update {
                    it.copy(
                        isBusy = false,
                        explorerTx = txPair,
                        explorerLocalTx = localTx,
                        explorerTxStatus = if (isConfirmed) "CONFIRMED" else "PENDING",
                        explorerTxNote = if (isConfirmed) {
                            "Terkonfirmasi on-chain di blok #$height"
                        } else {
                            "Sudah diterima jaringan, menunggu masuk blok berikutnya"
                        },
                        statusMessage = if (isConfirmed) {
                            "Transaksi ditemukan & terkonfirmasi di Blok #$height"
                        } else {
                            "Transaksi diterima jaringan (menunggu blok)"
                        },
                    )
                }
                return@launch
            }

            // Fallback: check unconfirmed mempool for active wallet (newly sent tx sits here ~60s)
            val walletAddr = activeWalletAddress.ifBlank { localTx?.walletAddress.orEmpty() }
            if (walletAddr.isNotBlank() && NemAddressValidator.isValidAddress(walletAddr)) {
                val unconfirmedList = repository.getUnconfirmedTransactions(walletAddr).getOrDefault(emptyList())
                val matchUnconfirmed = unconfirmedList.firstOrNull { item ->
                    val uHash = item.meta?.data ?: item.meta?.hash?.data.orEmpty()
                    uHash.equals(clean, ignoreCase = true)
                }
                if (matchUnconfirmed != null || localTx?.txStatus == "PENDING" || localTx?.txStatus == "BROADCASTING") {
                    _state.update {
                        it.copy(
                            isBusy = false,
                            explorerTx = null,
                            explorerLocalTx = localTx,
                            explorerTxStatus = "PENDING",
                            explorerTxNote = "Transaksi berada di mempool NEM (unconfirmed). Biasanya terkonfirmasi dalam ~1 menit.",
                            statusMessage = "Transaksi berstatus Menunggu Konfirmasi Blok (Mempool)",
                        )
                    }
                    return@launch
                }
            }

            if (localTx != null) {
                val st = localTx.txStatus.ifBlank { "CONFIRMED" }
                _state.update {
                    it.copy(
                        isBusy = false,
                        explorerTx = null,
                        explorerLocalTx = localTx,
                        explorerTxStatus = st,
                        explorerTxNote = when (st) {
                            "FAILED" -> "Transaksi gagal atau ditolak node sebelum masuk blockchain."
                            "PENDING", "BROADCASTING" -> "Transaksi sudah tercatat lokal & sedang menunggu konfirmasi node."
                            else -> "Tercatat di riwayat wallet lokal. Ketuk Muat Ulang jika node sedang sibuk."
                        },
                        statusMessage = when (st) {
                            "FAILED" -> "Status transaksi: Gagal dikirim"
                            "PENDING", "BROADCASTING" -> "Status transaksi: Menunggu konfirmasi blok"
                            else -> "Menampilkan catatan lokal transaksi"
                        },
                    )
                }
                return@launch
            }

            _state.update {
                it.copy(
                    isBusy = false,
                    explorerTx = null,
                    explorerLocalTx = null,
                    explorerTxStatus = "NOT_FOUND",
                    explorerTxNote = chainRes.exceptionOrNull()?.message
                        ?: "Hash belum ditemukan di node aktif. Jika baru dikirim, tunggu beberapa detik lalu cari lagi.",
                    statusMessage = "Transaksi belum ditemukan di node aktif",
                )
            }
        }
    }

    fun refreshLiveNetworkFeed(
        silent: Boolean = false,
        blockCount: Int = 8,
        network: String = "MAINNET",
    ) {
        viewModelScope.launch {
            if (!silent) {
                _state.update { it.copy(isLoadingLiveFeed = true, liveFeedError = null) }
            }
            val (snapshot, blocksRes, score) = coroutineScope {
                val snapDef = async {
                    runCatching { repository.fetchNemScanExplorerSnapshot(network = network) }.getOrNull()
                }
                val blkDef = async { repository.getRecentBlocks(count = blockCount) }
                val scoreDef = async { repository.getChainScore().getOrDefault("") }
                Triple(snapDef.await(), blkDef.await(), scoreDef.await())
            }
            blocksRes.fold(
                onSuccess = { (tipHeight, blocks) ->
                    _state.update { current ->
                        val keepExpanded = current.expandedBlockHeight?.takeIf { h ->
                            blocks.any { it.height == h }
                        } ?: blocks.firstOrNull { it.transactions.isNotEmpty() }?.height
                            ?: blocks.firstOrNull()?.height
                        val resolvedHeight = maxOf(tipHeight, snapshot?.blockHeight ?: 0L)
                        val resolvedScore = score.ifBlank { snapshot?.chainScore.orEmpty() }
                            .ifBlank { current.liveChainScore }
                        current.copy(
                            isLoadingLiveFeed = false,
                            explorerSourceUrl = snapshot?.sourceUrl ?: current.explorerSourceUrl,
                            explorerSourceReachable = snapshot?.reachable ?: current.explorerSourceReachable,
                            explorerSourceStatus = snapshot?.statusMessage ?: current.explorerSourceStatus,
                            liveBlockHeight = resolvedHeight,
                            liveChainScore = resolvedScore,
                            recentBlocks = blocks,
                            liveFeedUpdatedAtMs = System.currentTimeMillis(),
                            liveFeedError = null,
                            expandedBlockHeight = keepExpanded,
                        )
                    }
                },
                onFailure = { err ->
                    _state.update { current ->
                        val resolvedHeight = if ((snapshot?.blockHeight ?: 0L) > current.liveBlockHeight) {
                            snapshot?.blockHeight ?: current.liveBlockHeight
                        } else {
                            current.liveBlockHeight
                        }
                        current.copy(
                            isLoadingLiveFeed = false,
                            explorerSourceUrl = snapshot?.sourceUrl ?: current.explorerSourceUrl,
                            explorerSourceReachable = snapshot?.reachable ?: current.explorerSourceReachable,
                            explorerSourceStatus = snapshot?.statusMessage ?: current.explorerSourceStatus,
                            liveBlockHeight = resolvedHeight,
                            liveChainScore = snapshot?.chainScore?.ifBlank { current.liveChainScore } ?: current.liveChainScore,
                            liveFeedError = err.message ?: "Gagal memuat aktivitas jaringan NEM",
                        )
                    }
                },
            )
        }
    }

    fun toggleAutoRefresh(enabled: Boolean) {
        _state.update { it.copy(autoRefreshEnabled = enabled) }
    }

    fun toggleExpandedBlock(height: Long) {
        _state.update { current ->
            current.copy(
                expandedBlockHeight = if (current.expandedBlockHeight == height) null else height,
            )
        }
    }

    fun inspectBlockFromFeed(block: NisBlockResponse) {
        _state.update {
            it.copy(
                explorerBlock = block,
                expandedBlockHeight = block.height,
                statusMessage = "Menampilkan ${block.transactions.size} transaksi di Blok #${block.height}",
            )
        }
    }

    class Factory(private val repository: XemRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NemEcosystemViewModel(repository) as T
        }
    }
}
