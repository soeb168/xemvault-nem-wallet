package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.TransactionEntity
import com.example.core.network.NisBlockResponse
import com.example.core.network.NisTransaction
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.ui.EcosystemUiState
import com.example.ui.components.InfoTag
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.TxStatusBadge
import com.example.ui.components.VaultCard
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemCyanDark
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorDark
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val LIVE_REFRESH_INTERVAL_MS = 20_000L

@Composable
fun ExplorerModulePanel(
    ecoState: EcosystemUiState,
    activeNodeLabel: String,
    networkCode: String,
    walletTransactions: List<TransactionEntity> = emptyList(),
    targetTxHash: String? = null,
    onTargetTxConsumed: () -> Unit = {},
    isNodeOnline: Boolean = true,
    activeNodeLatencyMs: Long = 0L,
    onRefreshLiveFeed: (silent: Boolean) -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onToggleBlock: (Long) -> Unit,
    onLookupAddress: (String) -> Unit,
    onLookupBlock: (String) -> Unit,
    onLookupTx: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val nemNetwork = remember(networkCode) {
        if (networkCode.equals("TESTNET", ignoreCase = true)) NemNetwork.TESTNET else NemNetwork.MAINNET
    }
    var mode by remember { mutableStateOf("AKUN") }
    var input by remember { mutableStateOf("") }

    // Deep-link from Dashboard / Transfer directly into TX HASH lookup
    LaunchedEffect(targetTxHash) {
        val hash = targetTxHash?.trim().orEmpty()
        if (hash.isNotBlank()) {
            mode = "TX HASH"
            input = hash
            onLookupTx(hash)
            onTargetTxConsumed()
        }
    }

    // Fetch live NEM network activity immediately when entering Explorer and optionally auto-refresh
    LaunchedEffect(activeNodeLabel, networkCode) {
        onRefreshLiveFeed(false)
    }
    LaunchedEffect(ecoState.autoRefreshEnabled, activeNodeLabel) {
        while (ecoState.autoRefreshEnabled) {
            delay(LIVE_REFRESH_INTERVAL_MS)
            onRefreshLiveFeed(true)
        }
    }

    val recentBlocks = ecoState.recentBlocks
    val totalRecentTxs = remember(recentBlocks) { recentBlocks.sumOf { it.transactions.size } }
    val totalRecentFees = remember(recentBlocks) {
        recentBlocks.sumOf { blk -> blk.transactions.sumOf { it.fee } }
    }
    val totalRecentVolume = remember(recentBlocks) {
        recentBlocks.sumOf { blk ->
            blk.transactions.sumOf { tx ->
                tx.otherTrans?.amount ?: tx.amount ?: 0L
            }
        }
    }
    val avgBlockTimeSec = remember(recentBlocks) {
        if (recentBlocks.size < 2) {
            0L
        } else {
            val newest = recentBlocks.first().timeStamp
            val oldest = recentBlocks.last().timeStamp
            ((newest - oldest).coerceAtLeast(0L)) / (recentBlocks.size - 1)
        }
    }
    val uniqueHarvesters = remember(recentBlocks) {
        recentBlocks.mapNotNull { it.signer }.toSet().size
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Live NEM Network Activity Monitor Card
        VaultCard(borderColor = NemTeal.copy(alpha = 0.45f)) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Explorer NEMSCAN",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "$activeNodeLabel • ${nemNetwork.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            OnlineStatusBadge(
                                online = isNodeOnline && ecoState.liveFeedError == null,
                                isScanning = ecoState.isLoadingLiveFeed,
                                latencyMs = activeNodeLatencyMs,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = ecoState.autoRefreshEnabled,
                            onClick = { onToggleAutoRefresh(!ecoState.autoRefreshEnabled) },
                            label = { Text(if (ecoState.autoRefreshEnabled) "LIVE" else "PAUSA") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Autorenew,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("explorer_auto_refresh_chip"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NemTealDark,
                                selectedLabelColor = NemTeal,
                                selectedLeadingIconColor = NemTeal,
                            ),
                        )
                        IconButton(
                            onClick = { onRefreshLiveFeed(false) },
                            enabled = !ecoState.isLoadingLiveFeed,
                            modifier = Modifier.testTag("explorer_live_refresh_btn"),
                        ) {
                            if (ecoState.isLoadingLiveFeed) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = NemTeal,
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Muat ulang aktivitas jaringan NEM",
                                    tint = NemTeal,
                                )
                            }
                        }
                    }
                }

                // 2x2 Real Network Metrics Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NetworkStatTile(
                        label = "Tinggi Blok Real",
                        value = if (ecoState.liveBlockHeight > 0L) "#${ecoState.liveBlockHeight}" else "—",
                        sub = if (avgBlockTimeSec > 0L) "Rata-rata ${avgBlockTimeSec}d/blok" else "Menunggu blok…",
                        accent = NemTeal,
                        modifier = Modifier.weight(1f),
                    )
                    NetworkStatTile(
                        label = "Tx (${recentBlocks.size} Blok Terakhir)",
                        value = "$totalRecentTxs Tx",
                        sub = "$uniqueHarvesters harvester aktif",
                        accent = NemCyan,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NetworkStatTile(
                        label = "Volume XEM (8 Blok)",
                        value = NemAddressValidator.formatMicroXem(totalRecentVolume, 2, true),
                        sub = "Real on-chain NIS1",
                        accent = NemGold,
                        modifier = Modifier.weight(1f),
                    )
                    NetworkStatTile(
                        label = "Total Fee Jaringan",
                        value = NemAddressValidator.formatMicroXem(totalRecentFees, 4, true),
                        sub = if (ecoState.liveFeedUpdatedAtMs > 0L) {
                            "Update ${formatClock(ecoState.liveFeedUpdatedAtMs)}"
                        } else {
                            "Belum disinkronkan"
                        },
                        accent = NemTeal,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (ecoState.liveChainScore.isNotBlank()) {
                    Text(
                        text = "Skor Rantai (Chain Score): ${ecoState.liveChainScore.take(22)}${if (ecoState.liveChainScore.length > 22) "…" else ""}",
                        style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Verified nemscan.io source banner & open link
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (ecoState.explorerSourceReachable) NemTealDark.copy(alpha = 0.5f) else SlateElevated,
                    border = BorderStroke(
                        1.dp,
                        if (ecoState.explorerSourceReachable) NemTeal.copy(alpha = 0.45f) else SlateBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            InfoTag(
                                text = "nemscan.io",
                                containerColor = if (ecoState.explorerSourceReachable) NemTealDark else NemCyanDark,
                                contentColor = if (ecoState.explorerSourceReachable) NemTeal else NemCyan,
                            )
                            Text(
                                text = if (ecoState.explorerSourceReachable) "HTTPS Aktif" else "Sinkron Node",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (ecoState.explorerSourceReachable) NemTeal else NemCyan,
                            )
                        }
                        Text(
                            text = "Sumber: ${ecoState.explorerSourceUrl}",
                            style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (ecoState.explorerSourceStatus.isNotBlank()) {
                            Text(
                                text = ecoState.explorerSourceStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val validated = NemAddressValidator.validateNemScanUrl(ecoState.explorerSourceUrl)
                                validated.fold(
                                    onSuccess = { safeUrl ->
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                                                addCategory(Intent.CATEGORY_BROWSABLE)
                                            }
                                            context.startActivity(intent)
                                        }.onFailure {
                                            onNotify("Tidak ada browser tersedia untuk membuka nemscan.io")
                                        }
                                    },
                                    onFailure = {
                                        onNotify("URL sumber nemscan.io tidak valid")
                                    },
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("open_nemscan_btn"),
                            border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.6f)),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = NemTeal,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Buka nemscan.io", color = NemTeal)
                        }
                    }
                }

                if (!ecoState.liveFeedError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusErrorDark,
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Koneksi blok sedang terganggu (${ecoState.liveFeedError}). Saldo & kunci Anda tetap aman di perangkat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError,
                            )
                            OutlinedButton(
                                onClick = { onRefreshLiveFeed(false) },
                                enabled = !ecoState.isLoadingLiveFeed,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("explorer_retry_feed_btn"),
                                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.65f)),
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = StatusError,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Coba Muat Ulang", color = StatusError)
                            }
                        }
                    }
                }
            }
        }

        // 2. Search Account / Block / Transaction Hash
        VaultCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Cari Akun, Blok & Transaksi On-Chain",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AKUN", "BLOK", "TX HASH").forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = {
                                mode = m
                                input = ""
                            },
                            label = { Text(m) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = {
                        Text(
                            when (mode) {
                                "AKUN" -> "Alamat NEM (N… / T…)"
                                "BLOK" -> "Tinggi Blok (contoh: ${if (ecoState.liveBlockHeight > 0) ecoState.liveBlockHeight else "5000000"})"
                                else -> "Hash Transaksi (hex)"
                            },
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (input.isNotEmpty()) {
                                IconButton(
                                    onClick = { input = "" },
                                    modifier = Modifier.testTag("explorer_clear_input_btn"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Clear,
                                        contentDescription = "Hapus teks pencarian",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                                        if (pasted.isNotBlank()) {
                                            input = pasted
                                            onNotify("Teks ditempel dari clipboard")
                                        } else {
                                            onNotify("Clipboard kosong")
                                        }
                                    },
                                    modifier = Modifier.testTag("explorer_paste_input_btn"),
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentPaste,
                                        contentDescription = "Tempel dari clipboard",
                                        tint = NemCyan,
                                    )
                                }
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (mode == "BLOK") KeyboardType.Number else KeyboardType.Text,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("explorer_input"),
                )
                Button(
                    onClick = {
                        when (mode) {
                            "AKUN" -> onLookupAddress(input)
                            "BLOK" -> onLookupBlock(input)
                            else -> onLookupTx(input)
                        }
                    },
                    enabled = input.isNotBlank() && !ecoState.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("explorer_search_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NemTeal,
                        contentColor = ObsidianBackground,
                    ),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cari via nemscan.io / Node Aktif")
                }

                if (mode == "AKUN") {
                    ecoState.explorerAccount?.account?.let { a ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    "Saldo: ${NemAddressValidator.formatMicroXem(a.balance, 4, true)}",
                                    style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                                    color = NemTeal,
                                )
                                Text(
                                    "Vested: ${NemAddressValidator.formatMicroXem(a.vestedBalance, 4, true)}",
                                    style = MonoDataText,
                                    color = NemGold,
                                )
                                Text(
                                    "Importance: ${NemAddressValidator.formatImportance(a.importance)}",
                                    style = MonoDataText,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    "Blok Dipanen: ${a.harvestedBlocks}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else if (mode == "BLOK") {
                    val blk = ecoState.explorerBlock
                    if (blk != null) {
                        LiveBlockCard(
                            block = blk,
                            network = nemNetwork,
                            expanded = true,
                            onToggleExpand = {},
                            onNotify = onNotify,
                        )
                    } else if (ecoState.statusMessage?.contains("Gagal memuat blok", ignoreCase = true) == true) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Nomor blok belum ditemukan di node aktif. Pastikan tinggi blok tidak melebihi blok terbaru (#${if (ecoState.liveBlockHeight > 0) ecoState.liveBlockHeight else "—"}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                } else {
                    if (walletTransactions.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Transaksi Wallet Anda (ketuk untuk cek status):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                walletTransactions.take(5).forEach { wtx ->
                                    val isPending = wtx.txStatus.equals("PENDING", true) || wtx.txStatus.equals("BROADCASTING", true)
                                    val isFailed = wtx.txStatus.equals("FAILED", true)
                                    val chipAccent = when {
                                        isFailed -> StatusError
                                        isPending -> NemGold
                                        else -> NemTeal
                                    }
                                    val chipBg = when {
                                        isFailed -> StatusErrorDark
                                        isPending -> NemGoldDark
                                        else -> NemTealDark
                                    }
                                    val dirLabel = when (wtx.direction) {
                                        "IN" -> "+"
                                        "SELF" -> "⇄"
                                        else -> "-"
                                    }
                                    FilterChip(
                                        selected = input.equals(wtx.txHash, ignoreCase = true),
                                        onClick = {
                                            input = wtx.txHash
                                            onLookupTx(wtx.txHash)
                                        },
                                        label = {
                                            Text(
                                                text = "$dirLabel${NemAddressValidator.formatMicroXem(wtx.amountMicro, 2)} • ${wtx.txHash.take(8)}…",
                                                style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                                maxLines = 1,
                                            )
                                        },
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("explorer_recent_tx_chip"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = chipBg,
                                            selectedLabelColor = chipAccent,
                                            containerColor = SlateElevated,
                                            labelColor = chipAccent,
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = input.equals(wtx.txHash, ignoreCase = true),
                                            borderColor = chipAccent.copy(alpha = 0.45f),
                                            selectedBorderColor = chipAccent,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    if (ecoState.explorerTxStatus.isNotBlank() || ecoState.explorerTxNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated,
                            border = BorderStroke(
                                1.dp,
                                when (ecoState.explorerTxStatus.uppercase()) {
                                    "CONFIRMED" -> NemTeal.copy(alpha = 0.55f)
                                    "PENDING", "BROADCASTING", "UNCONFIRMED" -> NemGold.copy(alpha = 0.55f)
                                    "FAILED" -> StatusError.copy(alpha = 0.55f)
                                    else -> SlateBorder
                                },
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (ecoState.explorerTxStatus.isNotBlank() && ecoState.explorerTxStatus != "NOT_FOUND") {
                                        TxStatusBadge(txStatus = ecoState.explorerTxStatus)
                                    } else if (ecoState.explorerTxStatus == "NOT_FOUND") {
                                        InfoTag("BELUM TERINDEKS", NemGoldDark, NemGold)
                                    }
                                    val pairHeight = ecoState.explorerTx?.meta?.height ?: 0L
                                    if (pairHeight > 0L) {
                                        InfoTag(
                                            text = "BLOK #$pairHeight",
                                            containerColor = NemTealDark,
                                            contentColor = NemTeal,
                                        )
                                    }
                                }
                                if (ecoState.explorerTxNote.isNotBlank()) {
                                    Text(
                                        text = ecoState.explorerTxNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    val pair = ecoState.explorerTx
                    val tx = pair?.transaction
                    val localTx = ecoState.explorerLocalTx
                    if (tx != null) {
                        BlockTransactionItem(
                            index = 1,
                            tx = tx,
                            txHash = pair.meta?.hash?.data,
                            network = nemNetwork,
                            onNotify = onNotify,
                        )
                    } else if (localTx != null) {
                        LocalTxExplorerCard(
                            tx = localTx,
                            onNotify = onNotify,
                            onRetryLookup = { onLookupTx(localTx.txHash) },
                        )
                    } else if (ecoState.explorerTxStatus == "NOT_FOUND") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, NemGold.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Transaksi yang baru dikirim biasanya butuh 10–60 detik untuk muncul di semua node NIS1. Dana Anda tetap aman — coba cek kembali sebentar lagi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(
                                    onClick = { if (input.isNotBlank()) onLookupTx(input) },
                                    enabled = input.isNotBlank() && !ecoState.isBusy,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("explorer_retry_tx_btn"),
                                    border = BorderStroke(1.dp, NemGold.copy(alpha = 0.65f)),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cek Ulang Status", color = NemGold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Recent Live Blocks & Complete Transactions Inside Each Block
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = NemTeal, modifier = Modifier.size(18.dp))
                Text(
                    text = "Blok Terbaru & Transaksi Lengkap (${recentBlocks.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            if (recentBlocks.isNotEmpty()) {
                InfoTag("Real NIS1", NemCyanDark, NemCyan)
            }
        }

        if (recentBlocks.isEmpty() && ecoState.isLoadingLiveFeed) {
            VaultCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NemTeal)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Mengambil blok & transaksi real dari jaringan NEM…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else if (recentBlocks.isEmpty()) {
            VaultCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Belum ada blok terbaru yang dimuat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { onRefreshLiveFeed(false) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Muat Blok Live")
                    }
                }
            }
        } else {
            recentBlocks.forEach { block ->
                LiveBlockCard(
                    block = block,
                    network = nemNetwork,
                    expanded = ecoState.expandedBlockHeight == block.height,
                    onToggleExpand = { onToggleBlock(block.height) },
                    onNotify = onNotify,
                )
            }
        }
    }
}

@Composable
private fun NetworkStatTile(
    label: String,
    value: String,
    sub: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LiveBlockCard(
    block: NisBlockResponse,
    network: NemNetwork,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val harvesterAddr = remember(block.signer, network) {
        block.signer?.let { NemCryptoEngine.deriveAddressFromPublicKeyHex(it, network).getOrNull() }.orEmpty()
    }
    val totalFee = remember(block.transactions) { block.transactions.sumOf { it.fee } }
    val totalAmount = remember(block.transactions) {
        block.transactions.sumOf { it.otherTrans?.amount ?: it.amount ?: 0L }
    }
    val hasTxs = block.transactions.isNotEmpty()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateElevated,
        border = BorderStroke(
            1.dp,
            if (expanded) NemTeal.copy(alpha = 0.6f)
            else if (hasTxs) NemGold.copy(alpha = 0.35f)
            else SlateBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleExpand)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Blok #${block.height}",
                            style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                            color = NemTeal,
                        )
                        InfoTag(
                            text = if (hasTxs) "${block.transactions.size} Tx" else "Kosong",
                            containerColor = if (hasTxs) NemGoldDark else SlateBorder.copy(alpha = 0.4f),
                            contentColor = if (hasTxs) NemGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = NemAddressValidator.formatNemTimestamp(block.timeStamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (harvesterAddr.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = NemCyan,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Harvester: ${NemAddressValidator.shortenAddress(harvesterAddr)}",
                                style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = NemCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Tutup detail blok" else "Buka detail transaksi blok",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Volume: ${NemAddressValidator.formatMicroXem(totalAmount, 2, true)}",
                    style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Fee Blok: ${NemAddressValidator.formatMicroXem(totalFee, 4, true)}",
                    style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    color = NemGold,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = SlateBorder)

                    if (block.prevBlockHash?.data?.isNotBlank() == true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Prev Hash: ${block.prevBlockHash.data.take(18)}…",
                                style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, "Prev Hash Blok #${block.height}", block.prevBlockHash.data)
                                    onNotify("Hash blok sebelumnya disalin")
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin hash blok sebelumnya",
                                    tint = NemCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    if (harvesterAddr.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Alamat Harvester: ${NemAddressValidator.formatAddress(harvesterAddr)}",
                                style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, "Alamat Harvester", harvesterAddr)
                                    onNotify("Alamat harvester disalin")
                                },
                            ) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = "Salin alamat harvester",
                                    tint = NemCyan,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    if (block.transactions.isEmpty()) {
                        Text(
                            text = "Tidak ada transaksi pada blok ini (blok dipanen kosong).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "Daftar Transaksi Lengkap (${block.transactions.size}):",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = NemTeal,
                        )
                        block.transactions.forEachIndexed { idx, tx ->
                            BlockTransactionItem(
                                index = idx + 1,
                                tx = tx,
                                txHash = null,
                                network = network,
                                onNotify = onNotify,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockTransactionItem(
    index: Int,
    tx: NisTransaction,
    txHash: String?,
    network: NemNetwork,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val inner = tx.otherTrans
    val effectiveType = inner?.type?.takeIf { it != 0 } ?: tx.type
    val typeLabel = nisTxTypeLabel(effectiveType, isMultisigWrapped = inner != null)
    val senderHex = inner?.signer ?: tx.signer
    val senderAddr = remember(senderHex, network) {
        senderHex?.let { NemCryptoEngine.deriveAddressFromPublicKeyHex(it, network).getOrNull() }.orEmpty()
    }
    val recipientAddr = inner?.recipient ?: tx.recipient.orEmpty()
    val amountMicro = inner?.amount ?: tx.amount ?: 0L
    val mosaics = if (inner != null && inner.mosaics.isNotEmpty()) inner.mosaics else tx.mosaics
    val message = inner?.message ?: tx.message
    val decodedMsg = remember(message) {
        when (message?.type) {
            1 -> NemAddressValidator.decodeNemPlainMessage(message.payload)
            else -> ""
        }
    }
    val isEncryptedMsg = message?.type == 2 && !message.payload.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBackground.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "#$index",
                        style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    InfoTag(
                        text = typeLabel,
                        containerColor = if (inner != null) NemGoldDark else NemCyanDark,
                        contentColor = if (inner != null) NemGold else NemCyan,
                    )
                }
                Text(
                    text = NemAddressValidator.formatMicroXem(amountMicro, 4, true),
                    style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                    color = if (amountMicro > 0L) NemTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (senderAddr.isNotBlank() || recipientAddr.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (senderAddr.isNotBlank()) NemAddressValidator.shortenAddress(senderAddr) else "—",
                        style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "ke",
                        tint = NemTeal,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (recipientAddr.isNotBlank()) NemAddressValidator.shortenAddress(recipientAddr) else "Protokol NIS1",
                        style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = NemGold,
                    )
                }
            }

            if (mosaics.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    mosaics.forEach { m ->
                        Text(
                            text = "Mosaic: ${m.mosaicId?.fullName.orEmpty()} × ${m.quantity}",
                            style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                            color = NemCyan,
                        )
                    }
                }
            }

            if (decodedMsg.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = NemTealDark.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Pesan: $decodedMsg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            } else if (isEncryptedMsg) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = NemGold, modifier = Modifier.size(13.dp))
                    Text(
                        text = "Pesan terenkripsi on-chain",
                        style = MaterialTheme.typography.labelSmall,
                        color = NemGold,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Fee: ${NemAddressValidator.formatMicroXem(tx.fee, 4, true)} • ${NemAddressValidator.formatNemTimestamp(tx.timeStamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val copyVal = txHash?.takeIf { it.isNotBlank() } ?: tx.signature?.takeIf { it.isNotBlank() }
                if (copyVal != null) {
                    IconButton(
                        onClick = {
                            val label = if (txHash != null) "Hash Transaksi" else "Signature Transaksi"
                            copyToClipboard(context, label, copyVal)
                            onNotify("$label disalin")
                        },
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Salin hash atau signature transaksi",
                            tint = NemCyan,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }

            if (!txHash.isNullOrBlank()) {
                Text(
                    text = "TX Hash: ${txHash.take(26)}…",
                    style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    color = NemCyan,
                )
            }
        }
    }
}

@Composable
private fun LocalTxExplorerCard(
    tx: TransactionEntity,
    onNotify: (String) -> Unit,
    onRetryLookup: () -> Unit,
) {
    val context = LocalContext.current
    val isPending = tx.txStatus.equals("PENDING", true) || tx.txStatus.equals("BROADCASTING", true)
    val isFailed = tx.txStatus.equals("FAILED", true)
    val accent = when {
        isFailed -> StatusError
        isPending -> NemGold
        else -> NemTeal
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBackground.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TxStatusBadge(txStatus = tx.txStatus)
                Text(
                    text = NemAddressValidator.formatMicroXem(tx.amountMicro, 4, true),
                    style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                )
            }
            Text(
                text = "Catatan lokal wallet (otomatis disinkronkan ke on-chain)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (tx.senderAddress.isNotBlank() || tx.recipientAddress.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (tx.senderAddress.isNotBlank()) NemAddressValidator.shortenAddress(tx.senderAddress) else "—",
                        style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "ke",
                        tint = NemTeal,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (tx.recipientAddress.isNotBlank()) NemAddressValidator.shortenAddress(tx.recipientAddress) else tx.counterparty,
                        style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = NemGold,
                    )
                }
            }
            Text(
                text = "Fee: ${NemAddressValidator.formatMicroXem(tx.feeMicro, 4, true)} • ${if (tx.blockHeight > 0L) "Blok #${tx.blockHeight}" else "Menunggu masuk blok"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (tx.message.isNotBlank()) {
                Text(
                    text = "Memo / Catatan: ${tx.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "TX Hash: ${tx.txHash.take(24)}…",
                    style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    color = NemCyan,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(
                    onClick = {
                        copyToClipboard(context, "Hash Transaksi", tx.txHash)
                        onNotify("Hash transaksi disalin")
                    },
                ) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Salin hash transaksi",
                        tint = NemCyan,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (isPending && !tx.txHash.startsWith("pending-")) {
                OutlinedButton(
                    onClick = onRetryLookup,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    border = BorderStroke(1.dp, NemGold.copy(alpha = 0.65f)),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Periksa Konfirmasi Blok Sekarang", color = NemGold)
                }
            }
        }
    }
}

private fun nisTxTypeLabel(type: Int, isMultisigWrapped: Boolean): String {
    val base = when (type) {
        257 -> "TRANSFER"
        2049 -> "HARVEST DELEGASI"
        4097 -> "MODIF MULTISIG"
        4098 -> "TANDA TANGAN MSIG"
        4100 -> "MULTISIG"
        8193 -> "NAMESPACE"
        16385 -> "MOSAIC BARU"
        16386 -> "SUPPLY MOSAIC"
        else -> "TX #$type"
    }
    return if (isMultisigWrapped && !base.contains("MULTISIG")) "MSIG • $base" else base
}

private fun formatClock(timeMs: Long): String {
    return runCatching {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timeMs))
    }.getOrDefault("")
}
