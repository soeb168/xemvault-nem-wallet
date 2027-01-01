package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.ContactEntity
import com.example.core.data.HarvestRecordEntity
import com.example.core.data.NodeEntity
import com.example.core.data.PayoutRuleEntity
import com.example.core.data.ServiceFeeLogEntity
import com.example.core.data.TransactionEntity
import com.example.core.data.VaultPreferences
import com.example.core.data.WalletAccountEntity
import com.example.core.data.PostQuantumBackupBundle
import com.example.core.data.XemRepository
import com.example.BuildConfig
import com.example.core.network.AppUpdateCheckResult
import com.example.core.network.AppUpdateChecker
import com.example.core.network.ContactSheetClient
import com.example.core.network.ContactSubmitResult
import com.example.core.network.MarketPriceClient
import com.example.core.security.SecurityAuditReport
import com.example.core.security.WalletLockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SyncState {
    data object Idle : SyncState
    data class Scanning(val label: String) : SyncState
    data class Synced(val message: String) : SyncState
    data class Error(val message: String) : SyncState
}

data class MarketState(
    val xemUsdPrice: Double = 0.0,
    val change24hPercent: Double = 0.0,
    val priceSource: String = "—",
    val fxRates: Map<String, Double> = mapOf("USD" to 1.0),
    val isLoading: Boolean = false,
    val lastUpdatedMs: Long = 0L,
) {
    fun priceIn(currencyCode: String): Double {
        if (xemUsdPrice <= 0.0) return 0.0
        val upper = currencyCode.uppercase()
        if (upper == "USD") return xemUsdPrice
        val rate = fxRates[upper] ?: return 0.0
        return xemUsdPrice * rate
    }
}

data class XemUiState(
    val preferences: VaultPreferences = VaultPreferences(),
    val nodes: List<NodeEntity> = emptyList(),
    val wallets: List<WalletAccountEntity> = emptyList(),
    val activeWallet: WalletAccountEntity? = null,
    val transactions: List<TransactionEntity> = emptyList(),
    val harvests: List<HarvestRecordEntity> = emptyList(),
    val payoutRules: List<PayoutRuleEntity> = emptyList(),
    val serviceFeeLogs: List<ServiceFeeLogEntity> = emptyList(),
    val contacts: List<ContactEntity> = emptyList(),
    val syncState: SyncState = SyncState.Idle,
    val isBroadcasting: Boolean = false,
    val market: MarketState = MarketState(),
    val auditReport: SecurityAuditReport? = null,
    val isAuditing: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateInfo: AppUpdateCheckResult? = null,
    val updateError: String? = null,
) {
    val networkNodes: List<NodeEntity>
        get() = nodes.filter { it.network == preferences.selectedNetwork }

    val activeNode: NodeEntity?
        get() = nodes.firstOrNull { it.url == preferences.activeNodeUrl }
            ?: nodes.firstOrNull { it.isDefault }
            ?: networkNodes.firstOrNull()

    val onlineNetworkNodesCount: Int
        get() = networkNodes.count { it.online }

    val highestBlockHeight: Long
        get() = networkNodes.maxOfOrNull { it.blockHeight } ?: 0L

    val totalHarvestRewardMicro: Long
        get() = harvests.sumOf { it.totalFeeMicro }

    val activeXemUnitPriceInSelectedCurrency: Double
        get() = market.priceIn(preferences.fiatCurrencyCode)
}

@OptIn(ExperimentalCoroutinesApi::class)
class XemViewModel(
    private val repository: XemRepository,
    private val marketPriceClient: MarketPriceClient = MarketPriceClient(),
    private val contactSheetClient: ContactSheetClient = ContactSheetClient(),
    private val appUpdateChecker: AppUpdateChecker = AppUpdateChecker(),
) : ViewModel() {

    private val syncStateFlow = MutableStateFlow<SyncState>(SyncState.Idle)
    private val broadcastingFlow = MutableStateFlow(false)
    private val marketStateFlow = MutableStateFlow(MarketState())
    private val auditReportFlow = MutableStateFlow<SecurityAuditReport?>(null)
    private val isAuditingFlow = MutableStateFlow(false)
    private data class UpdateBundle(
        val isChecking: Boolean = false,
        val info: AppUpdateCheckResult? = null,
        val error: String? = null,
    )
    private val updateBundleFlow = MutableStateFlow(UpdateBundle())
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var autoSyncJob: Job? = null
    private var pendingConfirmJob: Job? = null

    private fun schedulePendingConfirmationSync(address: String) {
        if (address.isBlank()) return
        pendingConfirmJob?.cancel()
        pendingConfirmJob = viewModelScope.launch {
            for (waitMs in listOf(4_000L, 16_000L, 35_000L)) {
                delay(waitMs)
                runCatching { repository.syncWalletWithFailover(address) }
            }
        }
    }

    private val activeTransactionsFlow = repository.activeWallet.flatMapLatest { wallet ->
        if (wallet == null) flowOf(emptyList()) else repository.observeTransactions(wallet.address)
    }

    private val activeHarvestsFlow = repository.activeWallet.flatMapLatest { wallet ->
        if (wallet == null) flowOf(emptyList()) else repository.observeHarvests(wallet.address)
    }

    private data class CoreBundle(
        val prefs: VaultPreferences,
        val nodes: List<NodeEntity>,
        val wallets: List<WalletAccountEntity>,
        val activeWallet: WalletAccountEntity?,
    )

    private val coreBundleFlow = combine(
        repository.preferences,
        repository.nodes,
        repository.wallets,
        repository.activeWallet,
    ) { prefs, nodes, wallets, active ->
        CoreBundle(prefs, nodes, wallets, active)
    }

    private val activityBundleFlow = combine(
        activeTransactionsFlow,
        activeHarvestsFlow,
        repository.payoutRules,
        repository.serviceFeeLogs,
        syncStateFlow,
    ) { txs, harvests, rules, feeLogs, syncState ->
        ActivityBundle(txs, harvests, rules, feeLogs, syncState)
    }

    private data class ActivityBundle(
        val txs: List<TransactionEntity>,
        val harvests: List<HarvestRecordEntity>,
        val rules: List<PayoutRuleEntity>,
        val feeLogs: List<ServiceFeeLogEntity>,
        val syncState: SyncState,
    )

    private data class ExtrasBundle(
        val isBroadcasting: Boolean,
        val market: MarketState,
        val auditReport: SecurityAuditReport?,
        val isAuditing: Boolean,
        val contacts: List<ContactEntity>,
    )

    private val extrasFlow = combine(
        broadcastingFlow,
        marketStateFlow,
        auditReportFlow,
        isAuditingFlow,
        repository.contacts,
    ) { isBroadcasting, market, auditReport, isAuditing, contacts ->
        ExtrasBundle(isBroadcasting, market, auditReport, isAuditing, contacts)
    }

    val uiState: StateFlow<XemUiState> = combine(
        coreBundleFlow,
        activityBundleFlow,
        extrasFlow,
        updateBundleFlow,
    ) { core, act, extras, upd ->
        XemUiState(
            preferences = core.prefs,
            nodes = core.nodes,
            wallets = core.wallets,
            activeWallet = core.activeWallet,
            transactions = act.txs,
            harvests = act.harvests,
            payoutRules = act.rules,
            serviceFeeLogs = act.feeLogs,
            contacts = extras.contacts,
            syncState = act.syncState,
            isBroadcasting = extras.isBroadcasting,
            market = if (extras.market.xemUsdPrice > 0.0) {
                extras.market
            } else if (core.prefs.cachedXemUsdPrice > 0.0) {
                extras.market.copy(
                    xemUsdPrice = core.prefs.cachedXemUsdPrice,
                    change24hPercent = core.prefs.cachedXemChange24h,
                    fxRates = marketPriceClient.parseFxRates(core.prefs.cachedFxRatesJson),
                    lastUpdatedMs = core.prefs.lastPriceSyncMs,
                    priceSource = "Cache",
                )
            } else {
                extras.market
            },
            auditReport = extras.auditReport,
            isAuditing = extras.isAuditing,
            isCheckingUpdate = upd.isChecking,
            updateInfo = upd.info,
            updateError = upd.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = XemUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeedNodes()
            refreshMarketPrices(silent = true)
            scanNodesAndSync(silent = false)
        }
        startAutoSyncLoop()
    }

    private fun startAutoSyncLoop() {
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            while (isActive) {
                val intervalSec = uiState.value.preferences.syncIntervalSeconds.coerceAtLeast(30)
                delay(intervalSec * 1_000L)
                if (uiState.value.preferences.highSpeedParallelSync) {
                    scanNodesAndSync(silent = true)
                }
            }
        }
    }

    fun scanNodesAndSync(silent: Boolean = false) {
        if (syncStateFlow.value is SyncState.Scanning) return
        viewModelScope.launch {
            syncStateFlow.value = SyncState.Scanning("Memindai node NIS1 & sinkronisasi blok…")
            runCatching {
                val summary = repository.scanAllNodesAndAutoSelect()
                syncStateFlow.value = SyncState.Synced(summary.message)
                if (!silent) {
                    _messages.emit(summary.message)
                }
            }.onFailure { err ->
                val msg = err.message ?: "Gagal memindai node"
                syncStateFlow.value = SyncState.Error(msg)
                if (!silent) _messages.emit(msg)
            }
        }
    }

    fun syncWalletOnly() {
        val wallet = uiState.value.activeWallet
        if (wallet == null) {
            scanNodesAndSync(silent = false)
            return
        }
        viewModelScope.launch {
            syncStateFlow.value = SyncState.Scanning("Menyinkronkan saldo & riwayat…")
            val result = repository.syncWalletWithFailover(wallet.address)
            result.fold(
                onSuccess = { usedUrl ->
                    val msg = "Wallet tersinkron via ${usedUrl.removePrefix("https://").removePrefix("http://")}"
                    syncStateFlow.value = SyncState.Synced(msg)
                    _messages.emit(msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal menyinkronkan wallet"
                    syncStateFlow.value = SyncState.Error(msg)
                    _messages.emit(msg)
                },
            )
        }
    }

    fun toggleAutoNode(enabled: Boolean) {
        viewModelScope.launch {
            syncStateFlow.value = SyncState.Scanning(
                if (enabled) "Mengaktifkan Auto-Node tercepat…" else "Mode manual aktif"
            )
            repository.setAutoNode(enabled)
            syncStateFlow.value = SyncState.Synced(
                if (enabled) "Auto-Node aktif & memilih node terbaik" else "Auto-Node dimatikan"
            )
            _messages.emit(
                if (enabled) "Auto-Node aktif: otomatis memilih node cepat & aman" else "Mode pilih node manual aktif"
            )
        }
    }

    fun toggleParallelSync(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHighSpeedParallelSync(enabled)
            _messages.emit(
                if (enabled) "Sinkronisasi paralel kecepatan tinggi aktif" else "Sinkronisasi otomatis dijeda"
            )
        }
    }

    fun setSyncIntervalSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.setSyncIntervalSeconds(seconds)
            startAutoSyncLoop()
            _messages.emit("Interval sinkronisasi diatur ke ${seconds} detik")
        }
    }

    fun selectNetwork(network: String) {
        viewModelScope.launch {
            syncStateFlow.value = SyncState.Scanning("Beralih ke jaringan $network…")
            repository.setNetwork(network)
            syncStateFlow.value = SyncState.Synced("Terhubung ke jaringan $network")
            _messages.emit("Jaringan aktif: $network")
        }
    }

    fun selectNode(url: String, setAsDefault: Boolean) {
        viewModelScope.launch {
            repository.selectManualNode(url, setAsDefault)
            val label = if (setAsDefault) "Node default diperbarui & dihubungkan" else "Terhubung ke node pilihan"
            _messages.emit(label)
            syncWalletOnly()
        }
    }

    fun addCustomNode(
        name: String,
        url: String,
        region: String,
        network: String,
        setAsDefault: Boolean,
        onDone: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.addCustomNode(name, url, region, network, setAsDefault)
            result.fold(
                onSuccess = { node ->
                    val status = if (node.online) "aktif (${node.latencyMs} ms)" else node.statusMessage
                    val msg = "Node ${node.name} disimpan — $status"
                    _messages.emit(msg)
                    onDone(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "URL node tidak valid"
                    _messages.emit(msg)
                    onDone(false, msg)
                },
            )
        }
    }

    fun deleteCustomNode(url: String) {
        viewModelScope.launch {
            repository.deleteCustomNode(url)
            _messages.emit("Node kustom dihapus")
        }
    }

    fun pingNode(url: String) {
        viewModelScope.launch {
            val res = repository.pingSingleNode(url)
            res.fold(
                onSuccess = { node ->
                    val msg = if (node.online) {
                        "${node.name} aktif · ${node.latencyMs} ms · Blok #${node.blockHeight}"
                    } else {
                        "${node.name} offline: ${node.statusMessage}"
                    }
                    _messages.emit(msg)
                },
                onFailure = { err ->
                    _messages.emit(err.message ?: "Gagal menguji node")
                },
            )
        }
    }

    fun addWallet(
        label: String,
        address: String,
        privateKeyHex: String?,
        onDone: (Boolean, String) -> Unit,
    ) {
        addWalletWithSecurity(
            label = label,
            address = address,
            privateKeyHex = privateKeyHex,
            pqProtected = false,
            hasMnemonicBackup = false,
            pqFingerprint = "",
            derivationIndex = 0,
            onDone = onDone,
        )
    }

    fun addWalletWithSecurity(
        label: String,
        address: String,
        privateKeyHex: String?,
        pqProtected: Boolean,
        hasMnemonicBackup: Boolean,
        pqFingerprint: String,
        derivationIndex: Int,
        onDone: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.addWallet(
                label = label,
                rawAddress = address,
                optionalPrivateKeyHex = privateKeyHex,
                pqProtected = pqProtected,
                hasMnemonicBackup = hasMnemonicBackup,
                pqFingerprint = pqFingerprint,
                derivationIndex = derivationIndex,
            )
            result.fold(
                onSuccess = { wallet ->
                    val msg = when {
                        wallet.pqProtected && wallet.hasMnemonicBackup ->
                            "Wallet ${wallet.label} aktif (Perisai Kuantum + Frasa BIP-39)"
                        wallet.hasEncryptedKey ->
                            "Wallet ${wallet.label} ditambahkan (Key terenkripsi Keystore)"
                        else ->
                            "Wallet ${wallet.label} ditambahkan (Pantau on-chain)"
                    }
                    _messages.emit(msg)
                    runDeepSecurityAudit(silent = true)
                    onDone(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal menambahkan wallet"
                    _messages.emit(msg)
                    onDone(false, msg)
                },
            )
        }
    }

    fun switchWallet(address: String) {
        viewModelScope.launch {
            repository.switchWallet(address)
            runDeepSecurityAudit(silent = true)
            _messages.emit("Wallet aktif diganti")
        }
    }

    fun deleteWallet(address: String) {
        viewModelScope.launch {
            repository.deleteWallet(address)
            runDeepSecurityAudit(silent = true)
            _messages.emit("Wallet dihapus dari perangkat")
        }
    }

    fun renameWallet(
        address: String,
        newLabel: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val res = repository.renameWallet(address, newLabel)
            res.fold(
                onSuccess = { savedName ->
                    val msg = "Nama wallet diubah menjadi \"$savedName\""
                    _messages.emit(msg)
                    onDone(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal mengubah nama wallet"
                    _messages.emit(msg)
                    onDone(false, msg)
                },
            )
        }
    }

    fun broadcastSignedTransaction(
        dataHex: String,
        signatureHex: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (broadcastingFlow.value) return
        viewModelScope.launch {
            broadcastingFlow.value = true
            val result = repository.broadcastSignedTransaction(dataHex, signatureHex)
            broadcastingFlow.value = false
            result.fold(
                onSuccess = { res ->
                    val fullHash = res.transactionHash?.data.orEmpty()
                    val shortHash = fullHash.take(14)
                    val ok = res.code == 1
                    val msg = if (ok) {
                        "Transaksi tercatat & menunggu konfirmasi blok! Hash: $shortHash…"
                    } else {
                        "Node menolak: ${res.message ?: "Kode ${res.code}"}"
                    }
                    if (ok) {
                        uiState.value.activeWallet?.address?.let { schedulePendingConfirmationSync(it) }
                    }
                    _messages.emit(msg)
                    onResult(ok, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal mengirim transaksi"
                    _messages.emit(msg)
                    onResult(false, msg)
                },
            )
        }
    }

    fun signTransferOffline(
        recipientAddress: String,
        amountMicro: Long,
        plainMessage: String,
        customNemTimestamp: Long?,
        deadlineSeconds: Long,
        onResult: (Result<com.example.core.security.SignedNemTransaction>) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.signTransferOffline(
                recipientAddress = recipientAddress,
                amountMicro = amountMicro,
                plainMessage = plainMessage,
                customNemTimestamp = customNemTimestamp,
                deadlineSeconds = deadlineSeconds,
            )
            res.fold(
                onSuccess = { _messages.emit("Transaksi berhasil ditandatangani offline (belum disiarkan)") },
                onFailure = { err -> _messages.emit(err.message ?: "Gagal menandatangani transaksi offline") },
            )
            onResult(res)
        }
    }

    fun fetchNetworkTimeSeconds(onDone: (Long?) -> Unit) {
        viewModelScope.launch {
            val network = uiState.value.activeWallet?.network ?: uiState.value.preferences.selectedNetwork
            val res = repository.resolveNetworkTimeSeconds(networkName = network, useFallbackClock = false)
            res.fold(
                onSuccess = { ts ->
                    _messages.emit("Waktu node disinkronkan: $ts (NEM epoch)")
                    onDone(ts)
                },
                onFailure = { err ->
                    _messages.emit(err.message ?: "Gagal mengambil waktu node")
                    onDone(null)
                },
            )
        }
    }

    fun sendXemTransfer(
        recipientAddress: String,
        amountMicro: Long,
        plainMessage: String,
        onResult: (Boolean, String, String) -> Unit,
    ) {
        if (broadcastingFlow.value) return
        viewModelScope.launch {
            broadcastingFlow.value = true
            val result = repository.sendXemTransfer(recipientAddress, amountMicro, plainMessage)
            broadcastingFlow.value = false
            result.fold(
                onSuccess = { res ->
                    val fullHash = res.transactionHash?.data.orEmpty()
                    val shortHash = fullHash.take(14)
                    val ok = res.code == 1
                    val msg = if (ok) {
                        "XEM terkirim & langsung tercatat di Aktivitas On-Chain! Hash: $shortHash…"
                    } else {
                        "Node menolak: ${res.message ?: "Kode ${res.code}"}"
                    }
                    if (ok) {
                        uiState.value.activeWallet?.address?.let { schedulePendingConfirmationSync(it) }
                    }
                    _messages.emit(msg)
                    onResult(ok, msg, fullHash)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal mengirim XEM"
                    _messages.emit(msg)
                    onResult(false, msg, "")
                },
            )
        }
    }

    fun addPayoutRule(
        nodeUrl: String,
        nodeName: String,
        payoutAddress: String,
        minThresholdXem: Double,
        syncIntervalMinutes: Int,
        payoutEndpointUrl: String,
        onDone: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.addPayoutRule(
                nodeUrl = nodeUrl,
                nodeName = nodeName,
                payoutAddress = payoutAddress,
                minThresholdXem = minThresholdXem,
                syncIntervalMinutes = syncIntervalMinutes,
                payoutEndpointUrl = payoutEndpointUrl,
            )
            result.fold(
                onSuccess = {
                    val msg = "Aturan payout node $nodeName disimpan"
                    _messages.emit(msg)
                    repository.syncAllPayoutRules()
                    onDone(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Data payout tidak valid"
                    _messages.emit(msg)
                    onDone(false, msg)
                },
            )
        }
    }

    fun togglePayoutAutoSync(rule: PayoutRuleEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.togglePayoutRuleAutoSync(rule, enabled)
            _messages.emit(
                if (enabled) "Auto-sync payout ${rule.nodeName} aktif" else "Auto-sync payout ${rule.nodeName} dijeda"
            )
        }
    }

    fun deletePayoutRule(id: Long) {
        viewModelScope.launch {
            repository.deletePayoutRule(id)
            _messages.emit("Aturan payout node dihapus")
        }
    }

    fun syncPayoutRulesNow() {
        viewModelScope.launch {
            syncStateFlow.value = SyncState.Scanning("Memeriksa status payout semua node…")
            val count = repository.syncAllPayoutRules()
            val msg = if (count > 0) {
                "$count node payout telah disinkronkan secara paralel"
            } else {
                "Belum ada aturan payout node"
            }
            syncStateFlow.value = SyncState.Synced(msg)
            _messages.emit(msg)
        }
    }

    fun emitMessage(msg: String) {
        viewModelScope.launch { _messages.emit(msg) }
    }

    fun saveServiceFeeConfig(
        enabled: Boolean,
        address: String,
        mode: String,
        percentValue: Double,
        fixedXem: Double,
        minXem: Double,
        maxXem: Double,
        onDone: (Boolean, String) -> Unit,
    ) {
        viewModelScope.launch {
            val res = repository.saveServiceFeeConfig(
                enabled = enabled,
                rawAddress = address,
                mode = mode,
                percentValue = percentValue,
                fixedXem = fixedXem,
                minXem = minXem,
                maxXem = maxXem,
            )
            res.fold(
                onSuccess = {
                    val msg = if (enabled) {
                        val rateLabel = if (mode == "FIXED") "$fixedXem XEM" else "$percentValue%"
                        "Fee layanan aktif ($rateLabel per transaksi)"
                    } else {
                        "Fee layanan dinonaktifkan"
                    }
                    _messages.emit(msg)
                    onDone(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Pengaturan fee tidak valid"
                    _messages.emit(msg)
                    onDone(false, msg)
                },
            )
        }
    }

    fun recordServiceFeeDraft(
        recipientAddress: String,
        txAmountMicro: Long,
        serviceFeeMicro: Long,
        nisNetworkFeeMicro: Long,
        network: String,
    ) {
        viewModelScope.launch {
            repository.recordServiceFeeDraft(
                recipientAddress = recipientAddress,
                txAmountMicro = txAmountMicro,
                serviceFeeMicro = serviceFeeMicro,
                nisNetworkFeeMicro = nisNetworkFeeMicro,
                network = network,
            )
        }
    }

    fun syncFeeCollectorReceipts() {
        viewModelScope.launch {
            syncStateFlow.value = SyncState.Scanning("Memeriksa pembayaran fee masuk on-chain…")
            val res = repository.syncFeeCollectorReceipts()
            res.fold(
                onSuccess = { (totalMicro, count) ->
                    val formatted = com.example.core.security.NemAddressValidator.formatMicroXem(totalMicro, 4, showUnit = true)
                    val msg = "Fee masuk terlacak: $formatted ($count transaksi)"
                    syncStateFlow.value = SyncState.Synced(msg)
                    _messages.emit(msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal memeriksa saldo fee masuk"
                    syncStateFlow.value = SyncState.Error(msg)
                    _messages.emit(msg)
                },
            )
        }
    }

    fun deleteServiceFeeLog(id: Long) {
        viewModelScope.launch {
            repository.deleteServiceFeeLog(id)
            _messages.emit("Riwayat log fee dihapus")
        }
    }

    fun refreshMarketPrices(silent: Boolean = false) {
        viewModelScope.launch {
            marketStateFlow.value = marketStateFlow.value.copy(isLoading = true)
            val res = marketPriceClient.fetchLivePrices()
            res.fold(
                onSuccess = { snap ->
                    marketStateFlow.value = MarketState(
                        xemUsdPrice = snap.xemUsdPrice,
                        change24hPercent = snap.change24hPercent,
                        priceSource = snap.source,
                        fxRates = snap.usdFxRates,
                        isLoading = false,
                        lastUpdatedMs = snap.fetchedAtMs,
                    )
                    repository.saveCachedMarketPrices(
                        xemUsdPrice = snap.xemUsdPrice,
                        change24h = snap.change24hPercent,
                        fxRatesJson = marketPriceClient.serializeFxRates(snap.usdFxRates),
                        syncedAtMs = snap.fetchedAtMs,
                    )
                    if (!silent) _messages.emit("Harga 1 XEM & kurs dunia diperbarui (${snap.source})")
                },
                onFailure = { err ->
                    marketStateFlow.value = marketStateFlow.value.copy(isLoading = false)
                    if (!silent) _messages.emit(err.message ?: "Gagal memuat harga pasar live")
                },
            )
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            repository.setLanguageCode(code)
            _messages.emit("Bahasa diperbarui")
        }
    }

    fun setFiatCurrency(code: String) {
        viewModelScope.launch {
            repository.setFiatCurrencyCode(code)
            _messages.emit("Mata uang utama: ${code.uppercase()}")
        }
    }

    fun setScreenShield(enabled: Boolean) {
        viewModelScope.launch {
            repository.setScreenShieldEnabled(enabled)
            runDeepSecurityAudit(silent = true)
            _messages.emit(
                if (enabled) "Pelindung layar anti-screenshot aktif" else "Pelindung layar dimatikan"
            )
        }
    }

    fun setTxNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setTxNotificationsEnabled(enabled)
            _messages.emit(
                if (enabled) "Notifikasi transaksi XEM diaktifkan" else "Notifikasi transaksi XEM dinonaktifkan"
            )
        }
    }

    fun setTxNotificationSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setTxNotificationSoundEnabled(enabled)
            _messages.emit(
                if (enabled) "Suara notifikasi transaksi aktif" else "Notifikasi transaksi mode senyap"
            )
        }
    }

    fun sendTestNotification(onDone: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val sent = repository.sendTestNotification()
            _messages.emit(
                if (sent) {
                    "Notifikasi percobaan dikirim dengan logo NEM!"
                } else {
                    "Izin notifikasi belum aktif — aktifkan izin notifikasi di perangkat."
                }
            )
            onDone?.invoke(sent)
        }
    }

    fun saveContactSheetUrl(url: String, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        val clean = url.trim()
        if (clean.isEmpty()) {
            viewModelScope.launch {
                repository.setContactSheetUrl("")
                onDone(true, "URL dikembalikan ke link Google Sheet bawaan")
            }
            return
        }
        val valid = ContactSheetClient.validateHttpsUrl(clean)
        valid.fold(
            onSuccess = { safeUrl ->
                viewModelScope.launch {
                    repository.setContactSheetUrl(safeUrl)
                    val msg = "Link Google Sheet disimpan"
                    _messages.emit(msg)
                    onDone(true, msg)
                }
            },
            onFailure = { err ->
                onDone(false, err.message ?: "Link tidak valid")
            },
        )
    }

    fun submitContactMessage(
        sheetUrl: String,
        name: String,
        contact: String,
        message: String,
        onResult: (Result<ContactSubmitResult>) -> Unit,
    ) {
        viewModelScope.launch {
            val state = uiState.value
            val cleanUrl = sheetUrl.trim().ifBlank { state.preferences.contactSheetUrl }
            val result = contactSheetClient.submitMessage(
                rawUrl = cleanUrl,
                senderName = name,
                senderContact = contact,
                message = message,
                languageCode = state.preferences.languageCode,
                network = state.preferences.selectedNetwork,
                appVersion = BuildConfig.VERSION_NAME,
            )
            result.onSuccess {
                repository.setContactSheetUrl(cleanUrl)
            }
            onResult(result)
        }
    }

    fun preparePostQuantumBackup(
        address: String,
        onResult: (Result<PostQuantumBackupBundle>) -> Unit,
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                repository.preparePostQuantumBackup(address)
            }
            onResult(res)
        }
    }

    fun confirmPostQuantumBackup(
        address: String,
        pqFingerprint: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val res = repository.confirmPostQuantumBackup(address, pqFingerprint)
            res.fold(
                onSuccess = {
                    val msg = "Cadangan pasca-kuantum terkonfirmasi & Perisai PQ aktif"
                    _messages.emit(msg)
                    runDeepSecurityAudit(silent = true)
                    onDone(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal menyimpan status cadangan PQ"
                    _messages.emit(msg)
                    onDone(false, msg)
                },
            )
        }
    }

    fun convertWalletToWatchOnly(
        address: String,
        onDone: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val res = repository.convertWalletToWatchOnly(address)
            res.fold(
                onSuccess = {
                    val msg = "Kunci lokal dihapus. Wallet kini mode Pantau Saja (Watch-Only)."
                    _messages.emit(msg)
                    runDeepSecurityAudit(silent = true)
                    onDone(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal mengubah wallet ke mode pantau"
                    _messages.emit(msg)
                    onDone(false, msg)
                },
            )
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
            val label = when (mode.uppercase()) {
                "LIGHT" -> "Mode Terang"
                "SYSTEM" -> "Ikuti Sistem"
                else -> "Mode Gelap"
            }
            _messages.emit("Tema aplikasi: $label")
        }
    }

    fun discoverNodesFromNemScan() {
        if (syncStateFlow.value is SyncState.Scanning) return
        viewModelScope.launch {
            syncStateFlow.value = SyncState.Scanning("Mengambil node otomatis dari nemscan.io…")
            runCatching {
                val summary = repository.discoverNodesFromNemScan()
                syncStateFlow.value = SyncState.Synced(summary.message)
                _messages.emit(summary.message)
            }.onFailure { err ->
                val msg = err.message ?: "Gagal mengambil node dari nemscan.io"
                syncStateFlow.value = SyncState.Error(msg)
                _messages.emit(msg)
            }
        }
    }

    fun saveContact(
        id: Long = 0L,
        name: String,
        address: String,
        note: String = "",
        onDone: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val res = repository.saveContact(id = id, name = name, rawAddress = address, note = note)
            res.fold(
                onSuccess = { contact ->
                    val msg = "Kontak \"${contact.name}\" disimpan"
                    _messages.emit(msg)
                    onDone(true, msg)
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal menyimpan kontak"
                    _messages.emit(msg)
                    onDone(false, msg)
                },
            )
        }
    }

    fun deleteContact(id: Long) {
        viewModelScope.launch {
            repository.deleteContact(id)
            _messages.emit("Kontak dihapus")
        }
    }

    fun enablePasswordLock(
        password: String,
        biometricEnabled: Boolean,
        onDone: (Boolean, String) -> Unit,
    ) {
        val valid = WalletLockManager.validatePasswordStrength(password)
        valid.fold(
            onSuccess = { cleanPass ->
                viewModelScope.launch {
                    val hashed = withContext(Dispatchers.Default) {
                        WalletLockManager.hashSecret(cleanPass)
                    }
                    repository.savePasswordLock(hashed.hashBase64, hashed.saltBase64, biometricEnabled)
                    val msg = "Kunci wallet Password aktif"
                    _messages.emit(msg)
                    onDone(true, msg)
                }
            },
            onFailure = { err ->
                onDone(false, err.message ?: "Password tidak memenuhi syarat")
            },
        )
    }

    fun enablePatternLock(
        patternDots: List<Int>,
        biometricEnabled: Boolean,
        onDone: (Boolean, String) -> Unit,
    ) {
        val valid = WalletLockManager.validatePattern(patternDots)
        valid.fold(
            onSuccess = { encoded ->
                viewModelScope.launch {
                    val hashed = withContext(Dispatchers.Default) {
                        WalletLockManager.hashSecret(encoded)
                    }
                    repository.savePatternLock(hashed.hashBase64, hashed.saltBase64, biometricEnabled)
                    val msg = "Kunci wallet Pola aktif"
                    _messages.emit(msg)
                    onDone(true, msg)
                }
            },
            onFailure = { err ->
                onDone(false, err.message ?: "Pola minimal 4 titik")
            },
        )
    }

    fun enableBiometricOnlyLock(onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            repository.saveBiometricOnlyLock()
            val msg = "Kunci wallet Sidik Jari aktif"
            _messages.emit(msg)
            onDone(true, msg)
        }
    }

    fun setLockBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setLockBiometricEnabled(enabled)
        }
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoLockOnBackground(enabled)
        }
    }

    fun disableWalletLock(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.disableWalletLock()
            _messages.emit("Kunci wallet dinonaktifkan")
            onDone()
        }
    }

    fun runDeepSecurityAudit(silent: Boolean = false) {
        if (isAuditingFlow.value) return
        viewModelScope.launch {
            isAuditingFlow.value = true
            val report = withContext(Dispatchers.Default) {
                repository.runDeepSecurityAudit()
            }
            auditReportFlow.value = report
            isAuditingFlow.value = false
            if (!silent) {
                _messages.emit("Audit keamanan selesai: Skor ${report.score}/100 (${report.passCount} lolos)")
            }
        }
    }

    fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoCheckUpdatesEnabled(enabled)
            _messages.emit(
                if (enabled) "Cek update otomatis diaktifkan" else "Cek update otomatis dimatikan"
            )
        }
    }

    fun checkForAppUpdate(silent: Boolean = false) {
        if (updateBundleFlow.value.isChecking) return
        viewModelScope.launch {
            updateBundleFlow.value = updateBundleFlow.value.copy(isChecking = true, error = null)
            appUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME).fold(
                onSuccess = { info ->
                    updateBundleFlow.value = UpdateBundle(
                        isChecking = false,
                        info = info,
                        error = null,
                    )
                    if (info.hasUpdate) {
                        _messages.emit("Update baru tersedia: v${info.latestVersion}! Buka Pengaturan untuk mengunduh.")
                    } else if (!silent) {
                        _messages.emit("Aplikasi sudah versi terbaru (v${info.currentVersion}).")
                    }
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal memeriksa pembaruan dari GitHub."
                    updateBundleFlow.value = updateBundleFlow.value.copy(
                        isChecking = false,
                        error = if (silent) null else msg,
                    )
                    if (!silent) {
                        _messages.emit(msg)
                    }
                },
            )
        }
    }

    class Factory(
        private val repository: XemRepository,
        private val marketPriceClient: MarketPriceClient = MarketPriceClient(),
        private val contactSheetClient: ContactSheetClient = ContactSheetClient(),
        private val appUpdateChecker: AppUpdateChecker = AppUpdateChecker(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return XemViewModel(repository, marketPriceClient, contactSheetClient, appUpdateChecker) as T
        }
    }
}
