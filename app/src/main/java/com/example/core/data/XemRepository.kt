package com.example.core.data

import com.example.core.network.NemNisClient
import com.example.core.network.NemScanNodeFetcher
import com.example.core.network.NemSeedNodes
import com.example.core.network.NisAnnounceResponse
import com.example.core.network.NisErrorMapper
import com.example.core.network.NisRejectionException
import com.example.core.network.NisTransactionMetaPair
import com.example.core.notifications.XemNotificationHelper
import com.example.core.security.KeystoreVault
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.core.security.QuantumVaultEngine
import com.example.core.security.SignedNemTransaction
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class PostQuantumBackupBundle(
    val address: String,
    val label: String,
    val privateKeyHex: String,
    val pqFingerprint: String,
    val sealedEnvelope: String,
)

data class SyncSummary(
    val syncedNodeUrl: String,
    val onlineNodesCount: Int,
    val totalNodesCount: Int,
    val highestBlockHeight: Long,
    val latencyMs: Long,
    val accountSynced: Boolean,
    val message: String,
)

data class NodeDiscoverySummary(
    val discoveredCount: Int,
    val onlineCount: Int,
    val httpsCount: Int,
    val httpCount: Int,
    val message: String,
)

class XemRepository(
    private val db: XemVaultDatabase,
    private val prefs: PreferencesStore,
    private val nisClient: NemNisClient,
    private val keystoreVault: KeystoreVault,
    private val nemScanFetcher: NemScanNodeFetcher = NemScanNodeFetcher(),
    private val notificationHelper: XemNotificationHelper? = null,
) {
    private val nodeDao = db.nodeDao()
    private val recentlyNotifiedTxHashes = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val walletDao = db.walletDao()
    private val txDao = db.transactionDao()
    private val harvestDao = db.harvestDao()
    private val payoutDao = db.payoutRuleDao()
    private val feeLogDao = db.serviceFeeLogDao()
    private val contactDao = db.contactDao()

    val nodes: Flow<List<NodeEntity>> = nodeDao.observeAll()
    val wallets: Flow<List<WalletAccountEntity>> = walletDao.observeAll()
    val activeWallet: Flow<WalletAccountEntity?> = walletDao.observeActive()
    val payoutRules: Flow<List<PayoutRuleEntity>> = payoutDao.observeAll()
    val serviceFeeLogs: Flow<List<ServiceFeeLogEntity>> = feeLogDao.observeAll()
    val contacts: Flow<List<ContactEntity>> = contactDao.observeAll()
    val preferences: Flow<VaultPreferences> = prefs.preferences

    fun observeTransactions(address: String): Flow<List<TransactionEntity>> =
        txDao.observeForWallet(address)

    fun observeHarvests(address: String): Flow<List<HarvestRecordEntity>> =
        harvestDao.observeForWallet(address)

    suspend fun ensureSeedNodes() {
        val deadUrls = NemSeedNodes.legacyDeadUrls.toList()
        if (deadUrls.isNotEmpty()) {
            nodeDao.deleteNonCustomByUrls(deadUrls)
        }
        val seedEntities = NemSeedNodes.defaults.map { seed ->
            NodeEntity(
                url = seed.url,
                name = seed.name,
                region = seed.region,
                network = seed.network,
                isCustom = false,
                isDefault = seed.isDefaultSeed,
                isTls = NemAddressValidator.isSecureHttps(seed.url),
                statusMessage = "Menunggu pemindaian",
            )
        }
        nodeDao.insertAllIgnore(seedEntities)

        val currentPrefs = prefs.preferences.first()
        val fallbackUrl = if (currentPrefs.selectedNetwork == "TESTNET") {
            NemSeedNodes.DEFAULT_TESTNET_URL
        } else {
            NemSeedNodes.DEFAULT_MAINNET_URL
        }
        if (currentPrefs.defaultNodeUrl in NemSeedNodes.legacyDeadUrls) {
            prefs.setDefaultNodeUrl(fallbackUrl)
            nodeDao.setDefaultNode(fallbackUrl)
        } else if (currentPrefs.activeNodeUrl in NemSeedNodes.legacyDeadUrls) {
            prefs.setActiveNodeUrl(fallbackUrl)
        }
    }

    /**
     * Parallel high-speed health probe across all saved nodes.
     * Ranks online nodes preferring highest block height (within 2 blocks of tip),
     * HTTPS/TLS security, and lowest RTT latency.
     */
    suspend fun scanAllNodesAndAutoSelect(): SyncSummary = coroutineScope {
        ensureSeedNodes()
        val currentPrefs = prefs.preferences.first()
        val allNodes = nodeDao.getAll()
        val probeResults = allNodes.map { node ->
            async { node to nisClient.probeNode(node.url) }
        }.awaitAll()

        val nowMs = System.currentTimeMillis()
        val updatedNodes = probeResults.map { (node, probe) ->
            node.copy(
                online = probe.online,
                latencyMs = probe.latencyMs,
                blockHeight = probe.blockHeight,
                nodeVersion = probe.nodeVersion,
                isTls = probe.isTls,
                lastCheckedMs = nowMs,
                statusMessage = probe.statusMessage,
            )
        }
        updatedNodes.forEach { nodeDao.upsert(it) }

        val networkNodes = updatedNodes.filter { it.network == currentPrefs.selectedNetwork }
        val onlineNetworkNodes = networkNodes.filter { it.online }
        val maxHeight = onlineNetworkNodes.maxOfOrNull { it.blockHeight } ?: 0L

        val bestNode = selectBestNode(onlineNetworkNodes, maxHeight)
        val chosenNodeUrl = if (currentPrefs.autoNodeEnabled && bestNode != null) {
            prefs.setActiveNodeUrl(bestNode.url)
            bestNode.url
        } else {
            val currentActive = updatedNodes.firstOrNull { it.url == currentPrefs.activeNodeUrl }
            if (currentActive?.online == true) {
                currentActive.url
            } else if (bestNode != null) {
                prefs.setActiveNodeUrl(bestNode.url)
                bestNode.url
            } else {
                currentPrefs.defaultNodeUrl
            }
        }

        prefs.setLastGlobalSyncMs(nowMs)
        val chosenNode = updatedNodes.firstOrNull { it.url == chosenNodeUrl }
        val activeWallet = walletDao.getAll().firstOrNull { it.isActive }
        var accountSynced = false
        if (activeWallet != null && onlineNetworkNodes.isNotEmpty()) {
            accountSynced = syncWalletWithFailover(activeWallet.address, onlineNetworkNodes, chosenNodeUrl).isSuccess
        }
        val feeAddrNet = com.example.core.security.NemAddressValidator.detectNetwork(currentPrefs.serviceFeeAddress)?.name
        if (currentPrefs.serviceFeeEnabled && onlineNetworkNodes.isNotEmpty() && feeAddrNet == currentPrefs.selectedNetwork) {
            runCatching { syncFeeCollectorReceipts() }
        }

        val summaryMsg = when {
            onlineNetworkNodes.isEmpty() ->
                "Tidak ada node ${currentPrefs.selectedNetwork} aktif terdeteksi. Periksa koneksi atau tambahkan node kustom."
            accountSynced ->
                "Tersinkron ke ${chosenNode?.name ?: chosenNodeUrl} (${chosenNode?.latencyMs ?: 0} ms) · Tinggi blok #$maxHeight"
            else ->
                "${onlineNetworkNodes.size}/${networkNodes.size} node aktif · Node tercepat: ${chosenNode?.name ?: "—"} (${chosenNode?.latencyMs ?: 0} ms)"
        }

        SyncSummary(
            syncedNodeUrl = chosenNodeUrl,
            onlineNodesCount = onlineNetworkNodes.size,
            totalNodesCount = networkNodes.size,
            highestBlockHeight = maxHeight,
            latencyMs = chosenNode?.latencyMs ?: 0L,
            accountSynced = accountSynced,
            message = summaryMsg,
        )
    }

    private fun selectBestNode(onlineNodes: List<NodeEntity>, maxHeight: Long): NodeEntity? {
        if (onlineNodes.isEmpty()) return null
        val nearTip = onlineNodes.filter { maxHeight == 0L || (maxHeight - it.blockHeight) <= 3L }
        val pool = nearTip.ifEmpty { onlineNodes }
        return pool.minWithOrNull(
            compareBy<NodeEntity> { !it.isTls } // prefer HTTPS TLS first
                .thenBy { it.latencyMs }
                .thenByDescending { it.blockHeight }
        )
    }

    suspend fun syncWalletWithFailover(
        address: String,
        preferredCandidates: List<NodeEntity>? = null,
        preferredUrl: String? = null,
    ): Result<String> = coroutineScope {
        val currentPrefs = prefs.preferences.first()
        val candidates = (preferredCandidates ?: nodeDao.getAll())
            .filter { it.network == currentPrefs.selectedNetwork || it.url == preferredUrl }
            .sortedWith(
                compareByDescending<NodeEntity> { it.url == (preferredUrl ?: currentPrefs.activeNodeUrl) }
                    .thenByDescending { it.online }
                    .thenBy { !it.isTls }
                    .thenBy { if (it.latencyMs > 0L) it.latencyMs else Long.MAX_VALUE }
            )
            .ifEmpty { listOfNotNull(nodeDao.getByUrl(currentPrefs.activeNodeUrl)) }

        var lastError: Throwable? = null
        for (node in candidates.take(4)) {
            val accResult = nisClient.getAccount(node.url, address)
            if (accResult.isSuccess) {
                val accPair = accResult.getOrThrow()
                val acc = accPair.account
                val existing = walletDao.getByAddress(address) ?: continue
                walletDao.upsert(
                    existing.copy(
                        balanceMicro = acc?.balance ?: 0L,
                        vestedBalanceMicro = acc?.vestedBalance ?: 0L,
                        importance = acc?.importance ?: 0.0,
                        harvestedBlocks = acc?.harvestedBlocks ?: 0L,
                        publicKey = acc?.publicKey ?: existing.publicKey,
                        remoteHarvestStatus = accPair.meta?.remoteStatus ?: "INACTIVE",
                        lastSyncedMs = System.currentTimeMillis(),
                    )
                )

                // Fetch transfers and harvest rewards in parallel for high-speed sync
                val txDeferred = async { nisClient.getTransfers(node.url, address) }
                val harvestDeferred = async { nisClient.getHarvests(node.url, address) }
                val txRes = txDeferred.await()
                val harvestRes = harvestDeferred.await()

                txRes.onSuccess { pairs ->
                    val mapped = pairs.mapNotNull { mapTransaction(address, it) }
                    if (mapped.isNotEmpty()) {
                        val existingHashes = txDao.getHashesForWallet(address).toHashSet()
                        val hadExistingHistory = existingHashes.isNotEmpty() || existing.lastSyncedMs > 0L
                        txDao.upsertAll(mapped)
                        if (hadExistingHistory && currentPrefs.txNotificationsEnabled && notificationHelper != null) {
                            val newTxs = mapped
                                .filter { it.txHash !in existingHashes && recentlyNotifiedTxHashes.add(it.txHash) }
                                .sortedByDescending { it.nemTimestamp }
                                .take(3)
                            newTxs.forEach { tx ->
                                when (tx.direction) {
                                    "IN" -> notificationHelper.notifyIncomingXem(
                                        amountMicro = tx.amountMicro,
                                        senderAddress = tx.senderAddress.ifBlank { tx.counterparty },
                                        txHash = tx.txHash,
                                        message = tx.message,
                                        soundEnabled = currentPrefs.txNotificationSoundEnabled,
                                    )
                                    "OUT" -> notificationHelper.notifyOutgoingXem(
                                        amountMicro = tx.amountMicro,
                                        recipientAddress = tx.recipientAddress.ifBlank { tx.counterparty },
                                        txHash = tx.txHash,
                                        message = tx.message,
                                        soundEnabled = currentPrefs.txNotificationSoundEnabled,
                                    )
                                }
                            }
                        }
                    }
                }

                harvestRes.onSuccess { harvests ->
                    val mapped = harvests.map { h ->
                        HarvestRecordEntity(
                            harvestId = h.id,
                            walletAddress = address,
                            height = h.height,
                            totalFeeMicro = h.totalFee,
                            nemTimestamp = h.timeStamp,
                            blockHash = h.hash?.data.orEmpty(),
                            syncedFromNodeUrl = node.url,
                        )
                    }
                    if (mapped.isNotEmpty()) harvestDao.upsertAll(mapped)
                    // Update tracked rewards for payout rules targeting this node
                    val totalHarvestMicro = mapped.sumOf { it.totalFeeMicro }
                    payoutDao.getAll()
                        .filter { it.nodeUrl == node.url && it.payoutAddress == address }
                        .forEach { rule ->
                            payoutDao.update(
                                rule.copy(
                                    trackedRewardMicro = totalHarvestMicro,
                                    lastCheckedMs = System.currentTimeMillis(),
                                    statusLabel = "Tersinkron (${mapped.size} blok)",
                                )
                            )
                        }
                }

                prefs.setActiveNodeUrl(node.url)
                prefs.setLastGlobalSyncMs(System.currentTimeMillis())
                return@coroutineScope Result.success(node.url)
            } else {
                lastError = accResult.exceptionOrNull()
            }
        }
        Result.failure(lastError ?: IllegalStateException("Semua node gagal dihubungi"))
    }

    private fun mapTransaction(walletAddress: String, pair: NisTransactionMetaPair): TransactionEntity? {
        val tx = pair.transaction ?: return null
        val hash = pair.meta?.hash?.data ?: return null
        val inner = tx.otherTrans
        val normalizedSelf = NemAddressValidator.normalizeAddress(walletAddress)
        val selfNet = NemAddressValidator.detectNetwork(normalizedSelf) ?: NemNetwork.MAINNET
        val recipient = NemAddressValidator.normalizeAddress(inner?.recipient ?: tx.recipient.orEmpty())
        val signerHex = tx.signer.orEmpty().trim()
        val derivedSender = if (signerHex.length == 64) {
            NemCryptoEngine.deriveAddressFromPublicKeyHex(signerHex, selfNet).getOrDefault("")
        } else {
            ""
        }
        val amount = inner?.amount ?: tx.amount ?: 0L
        val msgPayload = inner?.message?.payload ?: tx.message?.payload
        val msgType = inner?.message?.type ?: tx.message?.type ?: 1
        val decodedMsg = if (msgType == 1) {
            NemAddressValidator.decodeNemPlainMessage(msgPayload)
        } else {
            if (!msgPayload.isNullOrBlank()) "[Pesan terenkripsi]" else ""
        }
        val direction = when {
            recipient == normalizedSelf && derivedSender == normalizedSelf -> "SELF"
            recipient == normalizedSelf -> "IN"
            else -> "OUT"
        }
        val counterparty = when (direction) {
            "IN" -> derivedSender.ifBlank { signerHex.take(16) }
            else -> recipient.ifBlank { derivedSender.ifBlank { signerHex.take(16) } }
        }
        return TransactionEntity(
            txHash = hash,
            walletAddress = normalizedSelf,
            direction = direction,
            counterparty = counterparty,
            amountMicro = amount,
            feeMicro = tx.fee,
            message = decodedMsg,
            blockHeight = pair.meta?.height ?: 0L,
            nemTimestamp = tx.timeStamp,
            senderAddress = derivedSender,
            recipientAddress = recipient,
            signerPublicKey = signerHex,
            txType = tx.type,
            deadline = tx.deadline,
            txStatus = "CONFIRMED",
        )
    }

    /**
     * Automatically fetches active HTTP & HTTPS NEM NIS1 nodes from
     * https://nemscan.io/ and reachable peer-list endpoints,
     * probes them in parallel, and stores them locally.
     */
    suspend fun discoverNodesFromNemScan(): NodeDiscoverySummary = coroutineScope {
        ensureSeedNodes()
        val currentPrefs = prefs.preferences.first()
        val existingNodes = nodeDao.getAll()
        val seedUrls = existingNodes
            .filter { it.network == currentPrefs.selectedNetwork }
            .sortedByDescending { it.online }
            .map { it.url }
            .ifEmpty { NemSeedNodes.defaults.filter { it.network == currentPrefs.selectedNetwork }.map { it.url } }

        val discovered = nemScanFetcher.discoverNodes(
            seedNodeUrls = seedUrls,
            network = currentPrefs.selectedNetwork,
            maxNodes = 20,
        )
        if (discovered.isEmpty()) {
            return@coroutineScope NodeDiscoverySummary(
                discoveredCount = 0,
                onlineCount = 0,
                httpsCount = 0,
                httpCount = 0,
                message = "Tidak ada node baru ditemukan dari nemscan.io / peer-list saat ini.",
            )
        }

        val probeResults = discovered.map { cand ->
            async { cand to nisClient.probeNode(cand.url) }
        }.awaitAll()

        val nowMs = System.currentTimeMillis()
        val onlineEntities = mutableListOf<NodeEntity>()
        probeResults.forEach { (cand, probe) ->
            val entity = NodeEntity(
                url = cand.url,
                name = probe.nodeIdentityName?.takeIf { it.isNotBlank() }?.take(32) ?: cand.name,
                region = cand.region,
                network = cand.network,
                isCustom = false,
                isDefault = false,
                isTls = probe.isTls,
                online = probe.online,
                latencyMs = probe.latencyMs,
                blockHeight = probe.blockHeight,
                nodeVersion = probe.nodeVersion,
                lastCheckedMs = nowMs,
                statusMessage = probe.statusMessage,
            )
            // Keep online nodes and nemscan.io-advertised entries for user visibility
            if (probe.online || cand.source == com.example.core.network.NemScanNodeFetcher.SOURCE_LABEL) {
                val existing = nodeDao.getByUrl(cand.url)
                if (existing == null || !existing.isCustom) {
                    nodeDao.upsert(
                        if (existing != null) entity.copy(isDefault = existing.isDefault) else entity
                    )
                }
            }
            if (probe.online) onlineEntities.add(entity)
        }

        val maxHeight = onlineEntities.maxOfOrNull { it.blockHeight } ?: 0L
        val best = selectBestNode(onlineEntities, maxHeight)
        if (currentPrefs.autoNodeEnabled && best != null) {
            prefs.setActiveNodeUrl(best.url)
        }
        val httpsCount = onlineEntities.count { it.isTls }
        val httpCount = onlineEntities.count { !it.isTls }
        val msg = if (onlineEntities.isNotEmpty()) {
            "nemscan.io: ${onlineEntities.size} node aktif ($httpsCount HTTPS, $httpCount HTTP) ditambahkan"
        } else {
            "Diperiksa ${discovered.size} node dari nemscan.io — belum ada yang merespon"
        }
        NodeDiscoverySummary(
            discoveredCount = discovered.size,
            onlineCount = onlineEntities.size,
            httpsCount = httpsCount,
            httpCount = httpCount,
            message = msg,
        )
    }

    suspend fun fetchNemScanExplorerSnapshot(
        network: String = "MAINNET",
    ): com.example.core.network.NemScanExplorerSnapshot {
        return nemScanFetcher.fetchExplorerSnapshot(network = network)
    }

    suspend fun saveContact(
        id: Long = 0L,
        name: String,
        rawAddress: String,
        note: String = "",
    ): Result<ContactEntity> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama kontak wajib diisi."))
        }
        val cleanAddress = NemAddressValidator.normalizeAddress(rawAddress)
        val network = NemAddressValidator.detectNetwork(cleanAddress)
            ?: return Result.failure(
                IllegalArgumentException("Alamat NEM tidak valid. Harus 40 karakter Base32 diawali 'N' atau 'T'.")
            )
        val existing = if (id == 0L) contactDao.getByAddress(cleanAddress) else null
        val entity = ContactEntity(
            id = existing?.id ?: id,
            name = cleanName,
            address = cleanAddress,
            network = network.name,
            note = note.trim(),
            createdAtMs = existing?.createdAtMs ?: System.currentTimeMillis(),
        )
        contactDao.upsert(entity)
        return Result.success(entity)
    }

    suspend fun deleteContact(id: Long) {
        contactDao.deleteById(id)
    }

    suspend fun addCustomNode(
        name: String,
        rawUrl: String,
        region: String,
        network: String,
        setAsDefault: Boolean,
    ): Result<NodeEntity> {
        val validUrl = NemAddressValidator.validateNodeUrl(rawUrl)
            .getOrElse { return Result.failure(it) }
        val probe = nisClient.probeNode(validUrl)
        val detectedNetwork = when (probe.networkId) {
            104 -> "MAINNET"
            -104 -> "TESTNET"
            else -> network
        }
        val cleanName = name.trim()
            .ifBlank { probe.nodeIdentityName?.takeIf { it.isNotBlank() }?.take(32) ?: "Supernode Kustom" }
        val cleanRegion = region.trim().ifBlank { "Supernode" }
        val entity = NodeEntity(
            url = validUrl,
            name = cleanName,
            region = cleanRegion,
            network = detectedNetwork,
            isCustom = true,
            isDefault = setAsDefault,
            isTls = NemAddressValidator.isSecureHttps(validUrl),
            online = probe.online,
            latencyMs = probe.latencyMs,
            blockHeight = probe.blockHeight,
            nodeVersion = probe.nodeVersion,
            lastCheckedMs = System.currentTimeMillis(),
            statusMessage = probe.statusMessage,
        )
        nodeDao.upsert(entity)
        if (setAsDefault) {
            nodeDao.setDefaultNode(validUrl)
            prefs.setDefaultNodeUrl(validUrl)
            prefs.setActiveNodeUrl(validUrl)
            prefs.setAutoNode(false)
            if (detectedNetwork != prefs.preferences.first().selectedNetwork) {
                prefs.setSelectedNetwork(detectedNetwork)
            }
        }
        return Result.success(entity)
    }

    suspend fun pingSingleNode(url: String): Result<NodeEntity> {
        val existing = nodeDao.getByUrl(url)
            ?: return Result.failure(IllegalArgumentException("Node tidak ditemukan."))
        val probe = nisClient.probeNode(url)
        val detectedNetwork = when (probe.networkId) {
            104 -> "MAINNET"
            -104 -> "TESTNET"
            else -> existing.network
        }
        val updated = existing.copy(
            network = detectedNetwork,
            online = probe.online,
            latencyMs = probe.latencyMs,
            blockHeight = probe.blockHeight,
            nodeVersion = probe.nodeVersion,
            isTls = probe.isTls,
            lastCheckedMs = System.currentTimeMillis(),
            statusMessage = probe.statusMessage,
        )
        nodeDao.upsert(updated)
        return Result.success(updated)
    }

    suspend fun selectManualNode(url: String, setAsDefault: Boolean) {
        prefs.setActiveNodeUrl(url)
        if (setAsDefault) {
            nodeDao.setDefaultNode(url)
            prefs.setDefaultNodeUrl(url)
            prefs.setAutoNode(false)
        } else {
            prefs.setAutoNode(false)
        }
    }

    suspend fun deleteCustomNode(url: String) {
        nodeDao.deleteCustomNode(url)
    }

    suspend fun setAutoNode(enabled: Boolean) {
        prefs.setAutoNode(enabled)
        if (enabled) {
            scanAllNodesAndAutoSelect()
        }
    }

    suspend fun setHighSpeedParallelSync(enabled: Boolean) {
        prefs.setHighSpeedParallelSync(enabled)
    }

    suspend fun setNetwork(network: String) {
        prefs.setSelectedNetwork(network)
        scanAllNodesAndAutoSelect()
    }

    suspend fun setSyncIntervalSeconds(seconds: Int) {
        prefs.setSyncIntervalSeconds(seconds)
    }

    suspend fun addWallet(
        label: String,
        rawAddress: String,
        optionalPrivateKeyHex: String? = null,
        pqProtected: Boolean = false,
        hasMnemonicBackup: Boolean = false,
        pqFingerprint: String = "",
        derivationIndex: Int = 0,
    ): Result<WalletAccountEntity> {
        val cleanAddress = NemAddressValidator.normalizeAddress(rawAddress)
        val network = NemAddressValidator.detectNetwork(cleanAddress)
            ?: return Result.failure(
                IllegalArgumentException("Alamat NEM tidak valid. Harus 40 karakter Base32 diawali 'N' (Mainnet) atau 'T' (Testnet).")
            )
        val encryptedKey = optionalPrivateKeyHex
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { rawKey ->
                if (!NemAddressValidator.isValidPrivateKeyHex(rawKey)) {
                    return Result.failure(
                        IllegalArgumentException("Private key hex harus tepat 64 karakter heksadesimal.")
                    )
                }
                keystoreVault.encrypt(rawKey.removePrefix("0x").removePrefix("0X"))
            }

        val entity = WalletAccountEntity(
            address = cleanAddress,
            label = label.trim().ifBlank { "Wallet ${network.label}" },
            network = network.name,
            hasEncryptedKey = encryptedKey != null,
            encryptedPrivateKey = encryptedKey,
            isActive = true,
            pqProtected = pqProtected,
            hasMnemonicBackup = hasMnemonicBackup,
            pqFingerprint = pqFingerprint,
            derivationIndex = derivationIndex,
        )
        walletDao.upsert(entity)
        walletDao.setActiveWallet(cleanAddress)
        prefs.setSelectedNetwork(network.name)
        syncWalletWithFailover(cleanAddress)
        return Result.success(entity)
    }

    suspend fun switchWallet(address: String) {
        walletDao.setActiveWallet(address)
        val wallet = walletDao.getByAddress(address)
        if (wallet != null) {
            prefs.setSelectedNetwork(wallet.network)
            syncWalletWithFailover(address)
        }
    }

    suspend fun deleteWallet(address: String) {
        txDao.deleteForWallet(address)
        harvestDao.deleteForWallet(address)
        walletDao.deleteByAddress(address)
        val remaining = walletDao.getAll().firstOrNull()
        if (remaining != null) {
            walletDao.setActiveWallet(remaining.address)
        }
    }

    suspend fun renameWallet(address: String, newLabel: String): Result<String> {
        val cleanLabel = newLabel.trim()
        if (cleanLabel.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nama wallet tidak boleh kosong."))
        }
        if (cleanLabel.length > 40) {
            return Result.failure(IllegalArgumentException("Nama wallet maksimal 40 karakter."))
        }
        val existing = walletDao.getByAddress(address)
            ?: return Result.failure(IllegalArgumentException("Wallet tidak ditemukan."))
        walletDao.updateLabel(existing.address, cleanLabel)
        return Result.success(cleanLabel)
    }

    private suspend fun getBroadcastCandidates(
        targetNetwork: String,
        preferredUrl: String,
    ): List<NodeEntity> {
        val all = nodeDao.getAll()
        val sameNetwork = all.filter { it.network.equals(targetNetwork, ignoreCase = true) }
        val pool = sameNetwork.ifEmpty {
            listOfNotNull(nodeDao.getByUrl(preferredUrl))
        }
        return pool.sortedWith(
            compareByDescending<NodeEntity> { it.url == preferredUrl }
                .thenByDescending { it.online }
                .thenBy { !it.isTls }
                .thenBy { if (it.latencyMs > 0L) it.latencyMs else Long.MAX_VALUE }
        )
    }

    /**
     * Queries `/time-sync/network-time` from same-network nodes and subtracts a 5s safety margin
     * so transactions never trigger FAILURE_TIMESTAMP_TOO_FAR_IN_FUTURE.
     */
    suspend fun resolveNetworkTimeSeconds(
        networkName: String? = null,
        useFallbackClock: Boolean = true,
    ): Result<Long> {
        val currentPrefs = prefs.preferences.first()
        val targetNet = networkName ?: currentPrefs.selectedNetwork
        val candidates = getBroadcastCandidates(targetNet, currentPrefs.activeNodeUrl)
        for (node in candidates.take(3)) {
            val timeRes = nisClient.getNetworkTimeSeconds(node.url)
            if (timeRes.isSuccess) {
                val safeSeconds = (timeRes.getOrThrow() - 5L).coerceAtLeast(1L)
                return Result.success(safeSeconds)
            }
        }
        return if (useFallbackClock) {
            val localFallback = ((System.currentTimeMillis() / 1000L) - NemAddressValidator.NEM_EPOCH_UNIX_SECONDS - 30L)
                .coerceAtLeast(1L)
            Result.success(localFallback)
        } else {
            Result.failure(IllegalStateException("Tidak bisa mengambil waktu jaringan dari node $targetNet."))
        }
    }

    private suspend fun announceWithFailover(
        targetNetwork: String,
        dataHex: String,
        signatureHex: String,
    ): Result<NisAnnounceResponse> {
        val activeUrl = prefs.preferences.first().activeNodeUrl
        val candidates = getBroadcastCandidates(targetNetwork, activeUrl)
        if (candidates.isEmpty()) {
            return Result.failure(
                IllegalStateException("Tidak ada node $targetNetwork yang tersedia. Tambahkan atau pindai node terlebih dahulu.")
            )
        }
        var lastError: Throwable? = null
        for (node in candidates.take(3)) {
            val res = nisClient.announceTransaction(node.url, dataHex, signatureHex)
            if (res.isSuccess) {
                return res
            }
            val err = res.exceptionOrNull()
            // Never retry deterministic NIS1 validation/4xx rejections on another node
            if (err is NisRejectionException) {
                return Result.failure(err)
            }
            lastError = err
        }
        return Result.failure(lastError ?: IllegalStateException("Gagal menyiarkan transaksi ke node $targetNetwork."))
    }

    suspend fun broadcastSignedTransaction(
        dataHex: String,
        signatureHex: String,
    ): Result<NisAnnounceResponse> {
        val cleanData = dataHex.trim().removePrefix("0x").removePrefix("0X")
        val cleanSig = signatureHex.trim().removePrefix("0x").removePrefix("0X")
        if (!NemAddressValidator.isValidHexPayload(cleanData)) {
            return Result.failure(IllegalArgumentException("Payload data transaksi hex tidak valid."))
        }
        if (!NemAddressValidator.isValidHexPayload(cleanSig)) {
            return Result.failure(IllegalArgumentException("Signature hex tidak valid."))
        }
        val parsed = NemCryptoEngine.verifySignedTransfer(cleanData, cleanSig)
        if (parsed.isSuccess) {
            val summary = parsed.getOrThrow()
            if (!summary.signatureValid) {
                return Result.failure(
                    IllegalArgumentException("Verifikasi lokal gagal: signature tidak cocok dengan data transaksi.")
                )
            }
            val senderAddr = NemCryptoEngine.deriveAddressFromPublicKeyHex(
                summary.signerPublicKeyHex,
                summary.network,
            ).getOrDefault("")
            val activeWallet = walletDao.getAll().firstOrNull { it.isActive }
            val walletAddr = activeWallet?.address ?: senderAddr
            val tempHash = "pending-${cleanSig.take(40).lowercase()}"
            val tempTx = if (walletAddr.isNotBlank()) {
                TransactionEntity(
                    txHash = tempHash,
                    walletAddress = NemAddressValidator.normalizeAddress(walletAddr),
                    direction = if (summary.recipientAddress.equals(walletAddr, ignoreCase = true)) "SELF" else "OUT",
                    counterparty = summary.recipientAddress,
                    amountMicro = summary.amountMicro,
                    feeMicro = summary.feeMicro,
                    message = summary.plainMessage,
                    blockHeight = 0L,
                    nemTimestamp = summary.nemTimestamp,
                    senderAddress = senderAddr,
                    recipientAddress = summary.recipientAddress,
                    txType = 257,
                    deadline = summary.deadline,
                    txStatus = "BROADCASTING",
                )
            } else {
                null
            }
            if (tempTx != null) txDao.upsert(tempTx)

            val res = announceWithFailover(summary.network.name, cleanData, cleanSig)
            res.onSuccess { announce ->
                val txHash = announce.transactionHash?.data.orEmpty()
                if (announce.code == 1) {
                    if (tempTx != null) {
                        val finalHash = txHash.ifBlank { tempHash }
                        if (finalHash != tempHash) txDao.deleteByHash(tempHash)
                        txDao.upsert(tempTx.copy(txHash = finalHash, txStatus = "PENDING"))
                    }
                    if (txHash.isNotBlank()) recentlyNotifiedTxHashes.add(txHash)
                    val currentPrefs = prefs.preferences.first()
                    if (currentPrefs.txNotificationsEnabled && notificationHelper != null) {
                        notificationHelper.notifyOutgoingXem(
                            amountMicro = summary.amountMicro,
                            recipientAddress = summary.recipientAddress,
                            txHash = txHash.ifBlank { cleanSig.take(16) },
                            message = summary.plainMessage,
                            soundEnabled = currentPrefs.txNotificationSoundEnabled,
                        )
                    }
                } else if (tempTx != null) {
                    val failReason = NisErrorMapper.formatRejection(announce.message, announce.code)
                    txDao.upsert(
                        tempTx.copy(
                            txStatus = "FAILED",
                            message = listOf(tempTx.message, "Ditolak: $failReason")
                                .filter { it.isNotBlank() }
                                .joinToString(" • "),
                        )
                    )
                }
            }.onFailure { err ->
                if (tempTx != null) {
                    txDao.upsert(
                        tempTx.copy(
                            txStatus = "FAILED",
                            message = listOf(tempTx.message, "Gagal kirim: ${err.message?.take(60) ?: "koneksi"}")
                                .filter { it.isNotBlank() }
                                .joinToString(" • "),
                        )
                    )
                }
            }
            return res
        }
        // Inspect transaction type so a tampered Transfer (0x0101) can never bypass local verification
        val txBytes = runCatching { NemCryptoEngine.hexToBytes(cleanData) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Data transaksi tidak dapat dibaca."))
        if (txBytes.size >= 4) {
            val txType = java.nio.ByteBuffer.wrap(txBytes, 0, 4)
                .order(java.nio.ByteOrder.LITTLE_ENDIAN).int
            if (txType == 0x0101) {
                return Result.failure(
                    parsed.exceptionOrNull()
                        ?: IllegalArgumentException("Payload transaksi Transfer tidak valid dan ditolak sebelum disiarkan.")
                )
            }
        }
        // Fallback only for non-transfer transaction types (e.g., multisig/importance/mosaic)
        val activeNetwork = prefs.preferences.first().selectedNetwork
        return announceWithFailover(activeNetwork, cleanData, cleanSig)
    }

    /**
     * Builds and signs a NEM NIS1 transfer transaction locally WITHOUT broadcasting it.
     * Supports air-gapped / offline signing with optional manual NEM epoch timestamp and deadline.
     */
    suspend fun signTransferOffline(
        recipientAddress: String,
        amountMicro: Long,
        plainMessage: String,
        customNemTimestamp: Long? = null,
        deadlineSeconds: Long = 3600L,
    ): Result<SignedNemTransaction> {
        val wallet = walletDao.getAll().firstOrNull { it.isActive }
            ?: return Result.failure(IllegalStateException("Belum ada wallet aktif."))
        val network = NemNetwork.entries.firstOrNull { it.name == wallet.network }
            ?: NemNetwork.MAINNET
        val cleanRecipient = NemAddressValidator.normalizeAddress(recipientAddress)
        if (!NemAddressValidator.isValidAddress(cleanRecipient, network) ||
            !NemCryptoEngine.isValidAddressChecksum(cleanRecipient)
        ) {
            return Result.failure(
                IllegalArgumentException("Alamat tujuan ${network.label} tidak valid atau checksum tidak cocok.")
            )
        }
        if (amountMicro <= 0L) {
            return Result.failure(IllegalArgumentException("Jumlah XEM harus lebih dari 0."))
        }
        val encryptedKey = wallet.encryptedPrivateKey
        if (!wallet.hasEncryptedKey || encryptedKey.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Wallet ini mode pantau (watch-only). Impor private key atau recovery phrase untuk menandatangani offline.")
            )
        }
        val privateKeyHex = keystoreVault.decrypt(encryptedKey)
            .getOrElse {
                return Result.failure(IllegalStateException("Gagal membuka private key dari Android Keystore."))
            }
        val derived = NemCryptoEngine.deriveFromPrivateKeyHex(privateKeyHex, network)
            .getOrElse {
                return Result.failure(IllegalStateException("Private key wallet tidak valid untuk ${network.label}."))
            }
        if (!derived.address.equals(wallet.address, ignoreCase = true)) {
            return Result.failure(
                IllegalStateException("Kunci wallet tidak cocok dengan alamat aktif. Impor ulang wallet untuk mencegah penolakan node.")
            )
        }
        val feeMicro = NemAddressValidator.calculateNis1FeeMicro(amountMicro, plainMessage)
        val nemTimestamp = if (customNemTimestamp != null && customNemTimestamp > 0L) {
            customNemTimestamp
        } else {
            resolveNetworkTimeSeconds(network.name, useFallbackClock = true).getOrElse {
                ((System.currentTimeMillis() / 1000L) - NemAddressValidator.NEM_EPOCH_UNIX_SECONDS - 30L).coerceAtLeast(1L)
            }
        }
        return NemCryptoEngine.buildAndSignTransfer(
            privateKeyHex = privateKeyHex,
            network = network,
            recipientAddress = cleanRecipient,
            amountMicro = amountMicro,
            plainMessage = plainMessage,
            feeMicro = feeMicro,
            nemTimestamp = nemTimestamp,
            deadlineSeconds = deadlineSeconds,
        )
    }

    /**
     * Builds, signs locally with the Keystore-encrypted private key using synchronized
     * node network time, and sends a NEM NIS1 transfer transaction to same-network nodes.
     */
    suspend fun sendXemTransfer(
        recipientAddress: String,
        amountMicro: Long,
        plainMessage: String,
    ): Result<NisAnnounceResponse> {
        val wallet = walletDao.getAll().firstOrNull { it.isActive }
            ?: return Result.failure(IllegalStateException("Belum ada wallet aktif."))
        val network = NemNetwork.entries.firstOrNull { it.name == wallet.network }
            ?: NemNetwork.MAINNET
        val cleanRecipient = NemAddressValidator.normalizeAddress(recipientAddress)
        if (!NemAddressValidator.isValidAddress(cleanRecipient, network) ||
            !NemCryptoEngine.isValidAddressChecksum(cleanRecipient)
        ) {
            return Result.failure(
                IllegalArgumentException("Alamat tujuan ${network.label} tidak valid atau checksum tidak cocok.")
            )
        }
        if (amountMicro <= 0L) {
            return Result.failure(IllegalArgumentException("Jumlah XEM harus lebih dari 0."))
        }
        val feeMicro = NemAddressValidator.calculateNis1FeeMicro(amountMicro, plainMessage)
        if (amountMicro > Long.MAX_VALUE - feeMicro) {
            return Result.failure(IllegalArgumentException("Jumlah transaksi melebihi batas aman."))
        }
        val totalDebit = amountMicro + feeMicro
        if (wallet.balanceMicro < totalDebit) {
            val need = NemAddressValidator.formatMicroXem(totalDebit, 6, true)
            val have = NemAddressValidator.formatMicroXem(wallet.balanceMicro, 6, true)
            return Result.failure(
                IllegalStateException("Saldo tidak cukup. Butuh $need, tersedia $have.")
            )
        }
        val encryptedKey = wallet.encryptedPrivateKey
        if (!wallet.hasEncryptedKey || encryptedKey.isNullOrBlank()) {
            return Result.failure(
                IllegalStateException("Wallet ini hanya pantau (watch-only). Impor private key atau recovery phrase untuk mengirim langsung.")
            )
        }
        val privateKeyHex = keystoreVault.decrypt(encryptedKey)
            .getOrElse {
                return Result.failure(IllegalStateException("Gagal membuka private key dari Android Keystore."))
            }
        val derived = NemCryptoEngine.deriveFromPrivateKeyHex(privateKeyHex, network)
            .getOrElse {
                return Result.failure(IllegalStateException("Private key wallet tidak valid untuk ${network.label}."))
            }
        if (!derived.address.equals(wallet.address, ignoreCase = true)) {
            return Result.failure(
                IllegalStateException("Kunci wallet tidak cocok dengan alamat aktif. Impor ulang wallet untuk mencegah penolakan node.")
            )
        }
        val nemTimestamp = resolveNetworkTimeSeconds(network.name, useFallbackClock = true).getOrElse {
            ((System.currentTimeMillis() / 1000L) - NemAddressValidator.NEM_EPOCH_UNIX_SECONDS - 30L).coerceAtLeast(1L)
        }
        val signed = NemCryptoEngine.buildAndSignTransfer(
            privateKeyHex = privateKeyHex,
            network = network,
            recipientAddress = cleanRecipient,
            amountMicro = amountMicro,
            plainMessage = plainMessage,
            feeMicro = feeMicro,
            nemTimestamp = nemTimestamp,
        ).getOrElse { err ->
            return Result.failure(err)
        }
        val tempHash = "pending-${signed.signatureHex.take(40).lowercase()}"
        val pendingEntity = TransactionEntity(
            txHash = tempHash,
            walletAddress = NemAddressValidator.normalizeAddress(wallet.address),
            direction = if (cleanRecipient.equals(wallet.address, ignoreCase = true)) "SELF" else "OUT",
            counterparty = cleanRecipient,
            amountMicro = amountMicro,
            feeMicro = feeMicro,
            message = plainMessage,
            blockHeight = 0L,
            nemTimestamp = nemTimestamp,
            senderAddress = NemAddressValidator.normalizeAddress(wallet.address),
            recipientAddress = cleanRecipient,
            signerPublicKey = derived.publicKeyHex,
            txType = 257,
            deadline = nemTimestamp + 3600L,
            txStatus = "BROADCASTING",
        )
        txDao.upsert(pendingEntity)

        val announceRes = announceWithFailover(network.name, signed.dataHex, signed.signatureHex)
        announceRes.onFailure { err ->
            txDao.upsert(
                pendingEntity.copy(
                    txStatus = "FAILED",
                    message = listOf(plainMessage, "Gagal kirim: ${err.message?.take(60) ?: "koneksi"}")
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                )
            )
        }
        return announceRes.map { res ->
            if (res.code == 1) {
                val txHash = res.transactionHash?.data.orEmpty()
                val finalHash = txHash.ifBlank { tempHash }
                if (finalHash != tempHash) txDao.deleteByHash(tempHash)
                txDao.upsert(
                    pendingEntity.copy(
                        txHash = finalHash,
                        txStatus = "PENDING",
                    )
                )
                if (txHash.isNotBlank()) recentlyNotifiedTxHashes.add(txHash)
                val currentPrefs = prefs.preferences.first()
                if (currentPrefs.txNotificationsEnabled && notificationHelper != null) {
                    notificationHelper.notifyOutgoingXem(
                        amountMicro = amountMicro,
                        recipientAddress = cleanRecipient,
                        txHash = txHash.ifBlank { signed.signatureHex.take(16) },
                        message = plainMessage,
                        soundEnabled = currentPrefs.txNotificationSoundEnabled,
                    )
                }
                res
            } else {
                val reason = NisErrorMapper.formatRejection(res.message, res.code)
                txDao.upsert(
                    pendingEntity.copy(
                        txStatus = "FAILED",
                        message = listOf(plainMessage, "Ditolak: $reason")
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                    )
                )
                res.copy(message = reason)
            }
        }
    }

    suspend fun setTxNotificationsEnabled(enabled: Boolean) {
        prefs.setTxNotificationsEnabled(enabled)
        if (enabled) notificationHelper?.ensureChannels()
    }

    suspend fun setTxNotificationSoundEnabled(enabled: Boolean) {
        prefs.setTxNotificationSoundEnabled(enabled)
    }

    suspend fun sendTestNotification(): Boolean {
        val currentPrefs = prefs.preferences.first()
        return notificationHelper?.notifyTest(soundEnabled = currentPrefs.txNotificationSoundEnabled) ?: false
    }

    suspend fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        prefs.setAutoCheckUpdatesEnabled(enabled)
    }

    suspend fun addPayoutRule(
        nodeUrl: String,
        nodeName: String,
        payoutAddress: String,
        minThresholdXem: Double,
        syncIntervalMinutes: Int,
        payoutEndpointUrl: String,
    ): Result<Long> {
        val validNodeUrl = NemAddressValidator.validateNodeUrl(nodeUrl)
            .getOrElse { return Result.failure(IllegalArgumentException("URL node / supernode tidak valid: ${it.message}")) }
        val cleanAddress = NemAddressValidator.normalizeAddress(payoutAddress)
        if (!NemAddressValidator.isValidAddress(cleanAddress)) {
            return Result.failure(IllegalArgumentException("Alamat payout NEM tidak valid."))
        }
        val validatedEndpoint = if (payoutEndpointUrl.isNotBlank()) {
            NemAddressValidator.validateNodeUrl(payoutEndpointUrl)
                .getOrElse { return Result.failure(it) }
        } else {
            ""
        }
        val cleanNodeName = nodeName.trim().ifBlank {
            validNodeUrl.removePrefix("https://").removePrefix("http://").substringBefore('/').take(32)
        }
        val thresholdMicro = (minThresholdXem.coerceAtLeast(0.05) * NemAddressValidator.MICRO_XEM_PER_XEM).toLong()
        val id = payoutDao.upsert(
            PayoutRuleEntity(
                nodeUrl = validNodeUrl,
                nodeName = cleanNodeName,
                payoutAddress = cleanAddress,
                minThresholdMicro = thresholdMicro,
                syncIntervalMinutes = syncIntervalMinutes.coerceIn(5, 1440),
                payoutEndpointUrl = validatedEndpoint,
                autoSyncEnabled = true,
                statusLabel = "Terjadwal tiap ${syncIntervalMinutes}m",
            )
        )
        return Result.success(id)
    }

    suspend fun togglePayoutRuleAutoSync(rule: PayoutRuleEntity, enabled: Boolean) {
        payoutDao.update(
            rule.copy(
                autoSyncEnabled = enabled,
                statusLabel = if (enabled) "Auto-sync aktif (${rule.syncIntervalMinutes}m)" else "Dijeda",
            )
        )
    }

    suspend fun deletePayoutRule(id: Long) {
        payoutDao.deleteById(id)
    }

    /**
     * Checks each payout rule's connected NIS1 supernode (via /heartbeat + /chain/height fallback)
     * and optional custom payout webhook endpoint in parallel, with failover for /account/harvests.
     */
    suspend fun syncAllPayoutRules(): Int = coroutineScope {
        val rules = payoutDao.getAll()
        if (rules.isEmpty()) return@coroutineScope 0
        val onlineFallbackNodes = nodeDao.getAll()
            .filter { it.online }
            .sortedWith(compareBy<NodeEntity> { !it.isTls }.thenBy { it.latencyMs })
        val jobs = rules.map { rule ->
            async {
                val usingCustomWebhook = rule.payoutEndpointUrl.isNotBlank()
                val targetUrl = rule.payoutEndpointUrl.ifBlank { rule.nodeUrl }
                val pingRes = nisClient.pingPayoutEndpoint(
                    endpointUrl = targetUrl,
                    isNisNode = !usingCustomWebhook,
                )
                val targetNet = NemAddressValidator.detectNetwork(rule.payoutAddress)?.name
                var harvestRes = nisClient.getHarvests(rule.nodeUrl, rule.payoutAddress)
                if (harvestRes.isFailure) {
                    val failoverNode = onlineFallbackNodes.firstOrNull {
                        it.url != rule.nodeUrl && (targetNet == null || it.network == targetNet)
                    }
                    if (failoverNode != null) {
                        harvestRes = nisClient.getHarvests(failoverNode.url, rule.payoutAddress)
                    }
                }
                val totalReward = harvestRes.getOrNull()?.sumOf { it.totalFee } ?: rule.trackedRewardMicro
                val nowMs = System.currentTimeMillis()
                val updated = pingRes.fold(
                    onSuccess = { (code, latency) ->
                        val label = when {
                            code in 200..299 && !usingCustomWebhook -> "Supernode Aktif · HTTP $code (${latency} ms)"
                            code in 200..299 -> "Webhook Aktif · HTTP $code (${latency} ms)"
                            else -> "Respon HTTP $code"
                        }
                        rule.copy(
                            lastPingCode = code,
                            lastPingLatencyMs = latency,
                            lastCheckedMs = nowMs,
                            trackedRewardMicro = totalReward,
                            statusLabel = label,
                        )
                    },
                    onFailure = { err ->
                        rule.copy(
                            lastPingCode = 0,
                            lastPingLatencyMs = 0L,
                            lastCheckedMs = nowMs,
                            trackedRewardMicro = totalReward,
                            statusLabel = "Tidak terjangkau: ${err.message?.take(36) ?: "timeout"}",
                        )
                    },
                )
                payoutDao.update(updated)
            }
        }
        jobs.awaitAll()
        rules.size
    }

    suspend fun saveServiceFeeConfig(
        enabled: Boolean,
        rawAddress: String,
        mode: String,
        percentValue: Double,
        fixedXem: Double,
        minXem: Double,
        maxXem: Double,
    ): Result<Unit> {
        val cleanAddr = NemAddressValidator.normalizeAddress(rawAddress)
        if (enabled && !NemAddressValidator.isValidAddress(cleanAddr)) {
            return Result.failure(
                IllegalArgumentException("Alamat penerima fee tidak valid. Harus 40 karakter Base32 diawali 'N' atau 'T'.")
            )
        }
        if (cleanAddr.isNotEmpty() && !NemAddressValidator.isValidAddress(cleanAddr)) {
            return Result.failure(
                IllegalArgumentException("Format alamat penerima fee NEM tidak valid.")
            )
        }
        val cleanMode = if (mode == "FIXED") "FIXED" else "PERCENT"
        if (cleanMode == "PERCENT" && (percentValue <= 0.0 || percentValue > 5.0)) {
            return Result.failure(
                IllegalArgumentException("Persentase fee harus antara 0.01% hingga 5.0%.")
            )
        }
        if (cleanMode == "FIXED" && (fixedXem < 0.01 || fixedXem > 1000.0)) {
            return Result.failure(
                IllegalArgumentException("Fee tetap harus antara 0.01 hingga 1000 XEM.")
            )
        }
        if (minXem < 0.0 || maxXem < minXem) {
            return Result.failure(
                IllegalArgumentException("Batas maksimal fee harus >= batas minimal.")
            )
        }

        val fixedMicro = (fixedXem * NemAddressValidator.MICRO_XEM_PER_XEM).toLong()
        val minMicro = (minXem * NemAddressValidator.MICRO_XEM_PER_XEM).toLong()
        val maxMicro = (maxXem * NemAddressValidator.MICRO_XEM_PER_XEM).toLong()
        prefs.updateServiceFeeConfig(
            enabled = enabled,
            address = cleanAddr,
            mode = cleanMode,
            percent = percentValue,
            fixedMicro = fixedMicro,
            minMicro = minMicro,
            maxMicro = maxMicro,
        )
        if (enabled && cleanAddr.isNotEmpty()) {
            syncFeeCollectorReceipts()
        }
        return Result.success(Unit)
    }

    suspend fun recordServiceFeeDraft(
        recipientAddress: String,
        txAmountMicro: Long,
        serviceFeeMicro: Long,
        nisNetworkFeeMicro: Long,
        network: String,
        status: String = "DRAFT",
        txHash: String = "",
    ): Long {
        val currentPrefs = prefs.preferences.first()
        return feeLogDao.insert(
            ServiceFeeLogEntity(
                recipientAddress = NemAddressValidator.normalizeAddress(recipientAddress),
                feeCollectorAddress = currentPrefs.serviceFeeAddress,
                txAmountMicro = txAmountMicro,
                serviceFeeMicro = serviceFeeMicro,
                nisNetworkFeeMicro = nisNetworkFeeMicro,
                network = network,
                status = status,
                txHash = txHash,
            )
        )
    }

    suspend fun deleteServiceFeeLog(id: Long) {
        feeLogDao.deleteById(id)
    }

    /**
     * Queries real incoming transfers on the configured fee collector address
     * via the active NIS1 node to display verified on-chain fee revenue.
     */
    suspend fun syncFeeCollectorReceipts(): Result<Pair<Long, Int>> {
        val currentPrefs = prefs.preferences.first()
        val feeAddr = NemAddressValidator.normalizeAddress(currentPrefs.serviceFeeAddress)
        if (!NemAddressValidator.isValidAddress(feeAddr)) {
            return Result.failure(IllegalArgumentException("Alamat penerima fee belum diatur atau tidak valid."))
        }
        val activeUrl = currentPrefs.activeNodeUrl
        val res = nisClient.getTransfers(activeUrl, feeAddr)
        return res.map { pairs ->
            val incoming = pairs.mapNotNull { pair ->
                val tx = pair.transaction ?: return@mapNotNull null
                val inner = tx.otherTrans
                val recipient = NemAddressValidator.normalizeAddress(inner?.recipient ?: tx.recipient.orEmpty())
                if (recipient == feeAddr) (inner?.amount ?: tx.amount ?: 0L) else null
            }
            val totalMicro = incoming.sum()
            val count = incoming.size
            prefs.updateVerifiedFeeStats(totalMicro, count, System.currentTimeMillis())
            Pair(totalMicro, count)
        }
    }

    private suspend fun activeNodeUrl(): String = prefs.preferences.first().activeNodeUrl

    private suspend fun <T> withNodeFailover(
        maxAttempts: Int = 3,
        block: suspend (String) -> Result<T>,
    ): Result<T> {
        val currentPrefs = prefs.preferences.first()
        val candidates = nodeDao.getAll()
            .filter { it.network == currentPrefs.selectedNetwork }
            .sortedWith(
                compareByDescending<NodeEntity> { it.url == currentPrefs.activeNodeUrl }
                    .thenByDescending { it.online }
                    .thenBy { !it.isTls }
                    .thenBy { if (it.latencyMs > 0L) it.latencyMs else Long.MAX_VALUE }
            )
            .map { it.url }
            .ifEmpty { listOf(currentPrefs.activeNodeUrl) }
            .distinct()
            .take(maxAttempts)

        var lastError: Throwable? = null
        for (url in candidates) {
            val res = block(url)
            if (res.isSuccess) return res
            lastError = res.exceptionOrNull()
        }
        return Result.failure(lastError ?: IllegalStateException("Tidak ada node ${currentPrefs.selectedNetwork} yang merespon."))
    }

    suspend fun lookupNamespace(fqn: String) = withNodeFailover { nisClient.lookupNamespace(it, fqn) }

    suspend fun getAccountNamespaces(address: String) =
        withNodeFailover { nisClient.getAccountNamespaces(it, NemAddressValidator.normalizeAddress(address)) }

    suspend fun getOwnedMosaics(address: String) =
        withNodeFailover { nisClient.getOwnedMosaics(it, NemAddressValidator.normalizeAddress(address)) }

    suspend fun getMosaicSupply(namespaceId: String, name: String) =
        withNodeFailover { nisClient.getMosaicSupply(it, namespaceId, name) }

    suspend fun getAccountMosaicDefinitions(address: String) =
        withNodeFailover { nisClient.getAccountMosaicDefinitions(it, NemAddressValidator.normalizeAddress(address)) }

    suspend fun getAccountFull(address: String) =
        withNodeFailover { nisClient.getAccountFull(it, NemAddressValidator.normalizeAddress(address)) }

    suspend fun getUnconfirmedTransactions(address: String) =
        withNodeFailover { nisClient.getUnconfirmedTransactions(it, NemAddressValidator.normalizeAddress(address)) }

    suspend fun getBlockAtHeight(height: Long) = withNodeFailover { nisClient.getBlockAtHeight(it, height) }

    suspend fun getChainHeight() = withNodeFailover { nisClient.getChainHeight(it) }

    suspend fun getChainScore() = withNodeFailover { nisClient.getChainScore(it) }

    suspend fun getRecentBlocks(count: Int = 8) = withNodeFailover { nisClient.getRecentBlocks(it, count) }

    suspend fun getTransactionByHash(hash: String) = withNodeFailover { nisClient.getTransactionByHash(it, hash) }

    suspend fun getLocalTransaction(hash: String): TransactionEntity? = txDao.getByHash(hash)

    suspend fun setLanguageCode(code: String) = prefs.setLanguageCode(code)

    suspend fun setFiatCurrencyCode(code: String) = prefs.setFiatCurrencyCode(code)

    suspend fun setScreenShieldEnabled(enabled: Boolean) = prefs.setScreenShieldEnabled(enabled)

    suspend fun setContactSheetUrl(url: String) = prefs.setContactSheetUrl(url)

    suspend fun setThemeMode(mode: String) = prefs.setThemeMode(mode)

    suspend fun savePasswordLock(hash: String, salt: String, biometricEnabled: Boolean) =
        prefs.savePasswordLock(hash, salt, biometricEnabled)

    suspend fun savePatternLock(hash: String, salt: String, biometricEnabled: Boolean) =
        prefs.savePatternLock(hash, salt, biometricEnabled)

    suspend fun saveBiometricOnlyLock() = prefs.saveBiometricOnlyLock()

    suspend fun setLockBiometricEnabled(enabled: Boolean) = prefs.setLockBiometricEnabled(enabled)

    suspend fun setAutoLockOnBackground(enabled: Boolean) = prefs.setAutoLockOnBackground(enabled)

    suspend fun disableWalletLock() = prefs.disableWalletLock()

    suspend fun saveCachedMarketPrices(
        xemUsdPrice: Double,
        change24h: Double,
        fxRatesJson: String,
        syncedAtMs: Long,
    ) = prefs.updateCachedMarketPrices(xemUsdPrice, change24h, fxRatesJson, syncedAtMs)

    /**
     * Generates a real FIPS 203 ML-KEM-1024 + FIPS 204 ML-DSA-65 sealed backup envelope
     * for an existing wallet so the user can upgrade imported/legacy wallets to PQ protection.
     */
    suspend fun preparePostQuantumBackup(address: String): Result<PostQuantumBackupBundle> = runCatching {
        val wallet = walletDao.getByAddress(address)
            ?: throw IllegalArgumentException("Wallet tidak ditemukan.")
        val enc = wallet.encryptedPrivateKey
        if (!wallet.hasEncryptedKey || enc.isNullOrBlank()) {
            throw IllegalStateException("Wallet ini mode pantau (watch-only) dan tidak menyimpan kunci privat.")
        }
        val privHex = keystoreVault.decrypt(enc).getOrThrow()
        val network = NemNetwork.entries.firstOrNull { it.name == wallet.network } ?: NemNetwork.MAINNET
        val derived = NemCryptoEngine.deriveFromPrivateKeyHex(privHex, network).getOrThrow()
        if (!derived.address.equals(wallet.address, ignoreCase = true)) {
            throw IllegalStateException("Kunci privat di Keystore tidak cocok dengan alamat wallet ini.")
        }
        val payload = "xemvault-pq-backup|${wallet.network}|${wallet.address}|$privHex"
        val (pqFingerprint, envelope) = QuantumVaultEngine.sealWithFreshHybridBundle(payload)
        PostQuantumBackupBundle(
            address = wallet.address,
            label = wallet.label,
            privateKeyHex = privHex,
            pqFingerprint = pqFingerprint,
            sealedEnvelope = envelope.serialize(),
        )
    }

    suspend fun confirmPostQuantumBackup(address: String, pqFingerprint: String): Result<Unit> = runCatching {
        val wallet = walletDao.getByAddress(address)
            ?: throw IllegalArgumentException("Wallet tidak ditemukan.")
        walletDao.upsert(
            wallet.copy(
                pqProtected = true,
                hasMnemonicBackup = true,
                pqFingerprint = pqFingerprint.ifBlank { wallet.pqFingerprint },
            )
        )
    }

    /**
     * Removes the locally encrypted private key from a wallet so it becomes Watch-Only,
     * preserving balance & transaction history monitoring while eliminating local exposure
     * for addresses whose public key is already revealed on-chain.
     */
    suspend fun convertWalletToWatchOnly(address: String): Result<Unit> = runCatching {
        val wallet = walletDao.getByAddress(address)
            ?: throw IllegalArgumentException("Wallet tidak ditemukan.")
        walletDao.upsert(
            wallet.copy(
                hasEncryptedKey = false,
                encryptedPrivateKey = null,
            )
        )
    }

    suspend fun runDeepSecurityAudit(): com.example.core.security.SecurityAuditReport {
        val currentPrefs = prefs.preferences.first()
        val allNodes = nodeDao.getAll()
        val allWallets = walletDao.getAll()
        val activeNode = allNodes.firstOrNull { it.url == currentPrefs.activeNodeUrl }
        return com.example.core.security.WalletSecurityAuditor.runDeepAudit(
            keystoreVault = keystoreVault,
            prefs = currentPrefs,
            nodes = allNodes,
            wallets = allWallets,
            activeNode = activeNode,
            allowBackupDisabled = true,
        )
    }
}
