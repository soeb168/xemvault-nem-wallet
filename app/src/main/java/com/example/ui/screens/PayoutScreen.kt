package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.data.HarvestRecordEntity
import com.example.core.data.NodeEntity
import com.example.core.data.PayoutRuleEntity
import com.example.core.security.NemAddressValidator
import com.example.ui.XemUiState
import com.example.ui.components.InfoTag
import com.example.ui.components.LatencyPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultCard
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemCyanDark
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.StatusError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayoutScreen(
    uiState: XemUiState,
    onToggleParallelSync: (Boolean) -> Unit,
    onSetSyncInterval: (Int) -> Unit,
    onSyncPayoutsNow: () -> Unit,
    onAddPayoutRule: (
        nodeUrl: String,
        nodeName: String,
        payoutAddress: String,
        minThresholdXem: Double,
        syncIntervalMinutes: Int,
        payoutEndpointUrl: String,
        onDone: (Boolean, String) -> Unit,
    ) -> Unit,
    onToggleRuleAutoSync: (PayoutRuleEntity, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onNotify: (String) -> Unit,
) {
    var showAddRuleSheet by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SectionHeader(
                    title = "Payout & Sinkronisasi Node",
                    subtitle = "Pantau reward harvesting & endpoint payout tiap node",
                    trailing = {
                        IconButton(
                            onClick = onSyncPayoutsNow,
                            modifier = Modifier.testTag("sync_payouts_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Sinkronkan semua node payout",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }

            item {
                PayoutHeroCard(
                    totalRewardMicro = uiState.totalHarvestRewardMicro,
                    rulesCount = uiState.payoutRules.size,
                    onlineNodesCount = uiState.onlineNetworkNodesCount,
                )
            }

            item {
                VaultCard(borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp).padding(top = 2.dp),
                        )
                        Text(
                            text = "Catatan transparan: Wallet ini bebas biaya layanan aplikasi (0% fee). Reward node berasal langsung dari NEM Delegated Harvesting (/account/harvests) atau distribusi Supernode pribadi Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                HighSpeedSyncCard(
                    parallelEnabled = uiState.preferences.highSpeedParallelSync,
                    intervalSeconds = uiState.preferences.syncIntervalSeconds,
                    onToggleParallel = onToggleParallelSync,
                    onSelectInterval = onSetSyncInterval,
                )
            }

            item {
                SectionHeader(
                    title = "Aturan Payout Per Node",
                    subtitle = "Pantau threshold XEM & status API node",
                    trailing = {
                        TextButton(
                            onClick = { showAddRuleSheet = true },
                            modifier = Modifier.testTag("add_payout_rule_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Tambah")
                        }
                    },
                )
            }

            if (uiState.payoutRules.isEmpty()) {
                item {
                    VaultCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(32.dp))
                            Text(
                                text = "Belum ada node payout terdaftar",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Daftarkan node NIS1 atau webhook supernode pribadi Anda untuk melacak payout XEM, ambang minimal, dan latensi sinkronisasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { showAddRuleSheet = true },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("empty_add_payout_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary,
                                ),
                            ) {
                                Text("Buat Aturan Payout Node")
                            }
                        }
                    }
                }
            } else {
                items(uiState.payoutRules, key = { it.id }) { rule ->
                    PayoutRuleCard(
                        rule = rule,
                        onToggleAuto = { onToggleRuleAutoSync(rule, it) },
                        onDelete = { onDeleteRule(rule.id) },
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Riwayat Harvesting On-Chain",
                    subtitle = "Fee blok langsung dari /account/harvests",
                )
            }

            if (uiState.harvests.isEmpty()) {
                item {
                    VaultCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Belum ada blok hasil harvesting",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Saat alamat NEM aktif memanen blok melalui delegated harvesting di node NIS1, total fee XEM tiap blok akan muncul otomatis di sini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(uiState.harvests, key = { it.harvestId }) { record ->
                    HarvestRecordCard(record)
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddRuleSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddRuleSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            AddPayoutRuleSheet(
                nodes = uiState.nodes,
                defaultAddress = uiState.activeWallet?.address.orEmpty(),
                onCancel = { showAddRuleSheet = false },
                onSave = { nodeUrl, nodeName, addr, threshold, interval, webhook, setError ->
                    onAddPayoutRule(nodeUrl, nodeName, addr, threshold, interval, webhook) { ok, msg ->
                        if (ok) showAddRuleSheet = false else setError(msg)
                    }
                },
            )
        }
    }

}

@Composable
private fun PayoutHeroCard(
    totalRewardMicro: Long,
    rulesCount: Int,
    onlineNodesCount: Int,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_node_prism)
    } else null
    val cardColor = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.secondary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = cardColor,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1.3f).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InfoTag(
                    text = "HARVEST & PAYOUT",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = accent,
                )
                Text(
                    text = NemAddressValidator.formatMicroXem(totalRewardMicro, maxDecimals = 4, showUnit = true),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$rulesCount aturan node · $onlineNodesCount node aktif",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .weight(0.95f)
                    .aspectRatio(4f / 3f),
            ) {
                AsyncImage(
                    model = R.drawable.img_node_prism,
                    contentDescription = "Ilustrasi klaster node sinkronisasi NEM",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(cardColor, Color.Transparent)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun HighSpeedSyncCard(
    parallelEnabled: Boolean,
    intervalSeconds: Int,
    onToggleParallel: (Boolean) -> Unit,
    onSelectInterval: (Int) -> Unit,
) {
    VaultCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sinkronisasi Paralel Berkecepatan Tinggi",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Coroutine failover otomatis berpindah ke node aktif tercepat bila node utama timeout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = parallelEnabled,
                    onCheckedChange = onToggleParallel,
                    modifier = Modifier.testTag("parallel_sync_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(30 to "30 dtk", 60 to "1 mnt", 180 to "3 mnt", 300 to "5 mnt").forEach { (sec, label) ->
                    FilterChip(
                        selected = intervalSeconds == sec,
                        onClick = { onSelectInterval(sec) },
                        label = { Text(label) },
                        leadingIcon = if (intervalSeconds == sec) {
                            { Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PayoutRuleCard(
    rule: PayoutRuleEntity,
    onToggleAuto: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val thresholdReached = rule.trackedRewardMicro >= rule.minThresholdMicro && rule.minThresholdMicro > 0L
    VaultCard(
        borderColor = if (thresholdReached) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.nodeName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = rule.nodeUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Payout ke: ${NemAddressValidator.shortenAddress(rule.payoutAddress)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = rule.autoSyncEnabled,
                    onCheckedChange = onToggleAuto,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus aturan payout ${rule.nodeName}",
                        tint = StatusError,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LatencyPill(
                    latencyMs = rule.lastPingLatencyMs,
                    online = rule.lastPingCode in 200..299,
                )
                InfoTag(
                    text = "Min ${NemAddressValidator.formatMicroXem(rule.minThresholdMicro, 1)} XEM",
                    containerColor = NemGoldDark,
                    contentColor = NemGold,
                )
                InfoTag(
                    text = "${rule.syncIntervalMinutes}m",
                    containerColor = NemCyanDark,
                    contentColor = NemCyan,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = rule.statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = NemAddressValidator.formatMicroXem(rule.trackedRewardMicro, 4, showUnit = true),
                    style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                    color = if (thresholdReached) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun HarvestRecordCard(record: HarvestRecordEntity) {
    VaultCard {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Blok #${record.height}",
                    style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = NemAddressValidator.formatNemTimestamp(record.nemTimestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "+${NemAddressValidator.formatMicroXem(record.totalFeeMicro, 4, showUnit = true)}",
                style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun AddPayoutRuleSheet(
    nodes: List<NodeEntity>,
    defaultAddress: String,
    onCancel: () -> Unit,
    onSave: (
        nodeUrl: String,
        nodeName: String,
        payoutAddress: String,
        minThresholdXem: Double,
        syncIntervalMinutes: Int,
        webhookUrl: String,
        setError: (String) -> Unit,
    ) -> Unit,
) {
    val firstNode = nodes.firstOrNull { it.online } ?: nodes.firstOrNull()
    var selectedNodeUrl by remember(nodes.isEmpty()) { mutableStateOf(firstNode?.url.orEmpty()) }
    var selectedNodeName by remember(nodes.isEmpty()) { mutableStateOf(firstNode?.name ?: "Supernode NIS1") }
    var payoutAddress by remember { mutableStateOf(defaultAddress) }
    var thresholdStr by remember { mutableStateOf("5") }
    var intervalMin by remember { mutableIntStateOf(15) }
    var webhookUrl by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Tambah Aturan Payout Node",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (nodes.isNotEmpty()) {
            Text(
                text = "Pilih Node / Supernode Tersimpan",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                nodes.forEach { n ->
                    FilterChip(
                        selected = selectedNodeUrl == n.url,
                        onClick = {
                            selectedNodeUrl = n.url
                            selectedNodeName = n.name
                            errorMsg = null
                        },
                        label = { Text(n.name) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
        }

        OutlinedTextField(
            value = selectedNodeUrl,
            onValueChange = {
                selectedNodeUrl = it
                errorMsg = null
            },
            label = { Text("URL Supernode / Node NIS1") },
            placeholder = { Text("https://supernode-anda.com:7891") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("payout_node_url_input"),
        )

        OutlinedTextField(
            value = payoutAddress,
            onValueChange = {
                payoutAddress = it
                errorMsg = null
            },
            label = { Text("Alamat Penerima Payout NEM") },
            placeholder = { Text("N… atau T…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("payout_addr_input"),
        )

        OutlinedTextField(
            value = thresholdStr,
            onValueChange = { thresholdStr = it },
            label = { Text("Ambang Batas Minimal Payout (XEM)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 15, 60).forEach { m ->
                FilterChip(
                    selected = intervalMin == m,
                    onClick = { intervalMin = m },
                    label = { Text("${m}m") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }

        OutlinedTextField(
            value = webhookUrl,
            onValueChange = {
                webhookUrl = it
                errorMsg = null
            },
            label = { Text("URL API Payout Kustom (Opsional)") },
            placeholder = { Text("https://supernode-anda.com/payout/status") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (errorMsg != null) {
            Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Batal")
            }
            Button(
                onClick = {
                    val threshold = thresholdStr.toDoubleOrNull() ?: 5.0
                    val derivedName = selectedNodeName.ifBlank {
                        selectedNodeUrl.removePrefix("https://").removePrefix("http://").substringBefore('/').take(28)
                    }
                    onSave(selectedNodeUrl.trim(), derivedName, payoutAddress, threshold, intervalMin, webhookUrl) { err ->
                        errorMsg = err
                    }
                },
                modifier = Modifier.weight(1.5f).defaultMinSize(minHeight = 48.dp).testTag("save_payout_rule_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text("Simpan Aturan")
            }
        }
    }
}
