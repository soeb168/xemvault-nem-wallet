package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.NodeEntity
import com.example.core.network.NemScanNodeFetcher
import com.example.ui.SyncState
import com.example.ui.XemUiState
import com.example.ui.components.InfoTag
import com.example.ui.components.LatencyPill
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SecurityBadge
import com.example.ui.components.StatusPulseDot
import com.example.ui.components.VaultCard
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemCyanDark
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StatusError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NodesScreen(
    uiState: XemUiState,
    onToggleAutoNode: (Boolean) -> Unit,
    onScanNodes: () -> Unit,
    onDiscoverFromNemScan: () -> Unit,
    onSelectNetwork: (String) -> Unit,
    onSelectNode: (url: String, setAsDefault: Boolean) -> Unit,
    onAddCustomNode: (
        name: String,
        url: String,
        region: String,
        network: String,
        setAsDefault: Boolean,
        onDone: (Boolean, String) -> Unit,
    ) -> Unit,
    onDeleteCustomNode: (String) -> Unit,
    onPingNode: (String) -> Unit = {},
) {
    var selectedFilter by remember { mutableStateOf("SEMUA") }
    var showAddNodeSheet by remember { mutableStateOf(false) }
    var autoFetchedNemScan by rememberSaveable { mutableStateOf(false) }
    val isScanning = uiState.syncState is SyncState.Scanning

    // Automatically discover nodes from https://nemscan.io/ when entering Nodes menu
    LaunchedEffect(Unit) {
        if (!autoFetchedNemScan && !isScanning) {
            autoFetchedNemScan = true
            onDiscoverFromNemScan()
        }
    }

    val filteredNodes = remember(uiState.nodes, selectedFilter) {
        val base = when (selectedFilter) {
            "MAINNET" -> uiState.nodes.filter { it.network == "MAINNET" }
            "TESTNET" -> uiState.nodes.filter { it.network == "TESTNET" }
            "KUSTOM" -> uiState.nodes.filter { it.isCustom }
            "AKTIF" -> uiState.nodes.filter { it.online }
            else -> uiState.nodes
        }
        base.sortedWith(
            compareByDescending<NodeEntity> { it.isDefault }
                .thenByDescending { it.online }
                .thenBy { !it.isTls }
                .thenBy { if (it.latencyMs > 0L) it.latencyMs else Long.MAX_VALUE }
        )
    }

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
                    title = "Manajer Node NIS1",
                    subtitle = "Pilih node otomatis tercepat atau tetapkan node default Anda",
                    trailing = {
                        Row {
                            IconButton(
                                onClick = { showAddNodeSheet = true },
                                modifier = Modifier.testTag("add_custom_node_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Tambah node kustom",
                                    tint = NemTeal,
                                )
                            }
                            IconButton(
                                onClick = onScanNodes,
                                enabled = !isScanning,
                                modifier = Modifier.testTag("scan_nodes_button"),
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = NemTeal,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Pindai ulang semua node",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    },
                )
            }

            item {
                VaultCard(borderColor = if (uiState.preferences.autoNodeEnabled) NemTeal.copy(alpha = 0.4f) else SlateBorder) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoMode,
                                contentDescription = null,
                                tint = if (uiState.preferences.autoNodeEnabled) NemTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                OnlineStatusBadge(
                                    online = uiState.activeNode?.online == true,
                                    isScanning = isScanning,
                                    latencyMs = uiState.activeNode?.latencyMs ?: 0L,
                                )
                                Text(
                                    text = "Auto-Node Cepat & Aman",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Sumber nemscan.io • Otomatis pilih node HTTPS tercepat. Saldo & kunci tetap aman di HP.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = uiState.preferences.autoNodeEnabled,
                                onCheckedChange = onToggleAutoNode,
                                modifier = Modifier.testTag("auto_node_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBackground,
                                    checkedTrackColor = NemTeal,
                                ),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MetricMiniCard(
                                label = "Node Aktif",
                                value = "${uiState.onlineNetworkNodesCount}/${uiState.networkNodes.size}",
                                valueColor = NemTeal,
                                modifier = Modifier.weight(1f),
                            )
                            MetricMiniCard(
                                label = "Tinggi Blok",
                                value = if (uiState.highestBlockHeight > 0L) "#${uiState.highestBlockHeight}" else "—",
                                valueColor = NemGold,
                                modifier = Modifier.weight(1f),
                            )
                            MetricMiniCard(
                                label = "Jaringan",
                                value = uiState.preferences.selectedNetwork,
                                valueColor = NemCyan,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val next = if (uiState.preferences.selectedNetwork == "MAINNET") "TESTNET" else "MAINNET"
                                        onSelectNetwork(next)
                                    },
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("SEMUA" to "Semua", "MAINNET" to "Mainnet", "TESTNET" to "Testnet", "AKTIF" to "Aktif", "KUSTOM" to "Kustom").forEach { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NemTealDark,
                                selectedLabelColor = NemTeal,
                            ),
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDiscoverFromNemScan,
                        enabled = !isScanning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("discover_nemscan_nodes_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Rounded.AutoMode, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Ambil Otomatis Node (nemscan.io)")
                    }
                    Text(
                        text = "Sumber otomatis: ${NemScanNodeFetcher.NEMSCAN_BASE_URL}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    OutlinedButton(
                        onClick = onScanNodes,
                        enabled = !isScanning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("add_default_node_cta"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pindai Ulang Semua Node Tersimpan")
                    }
                }
            }

            if (filteredNodes.isEmpty()) {
                item {
                    VaultCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Tidak ada node di filter ini",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Tambahkan URL node NIS1 pribadi Anda (HTTPS:7891 atau HTTP:7890) atau tekan Pindai Ulang.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredNodes, key = { it.url }) { node ->
                    val isActive = node.url == uiState.preferences.activeNodeUrl
                    NodeCard(
                        node = node,
                        isActive = isActive,
                        highestHeight = uiState.highestBlockHeight,
                        isScanning = isScanning,
                        onConnect = { onSelectNode(node.url, false) },
                        onSetDefault = { onSelectNode(node.url, true) },
                        onPing = { onPingNode(node.url) },
                        onDelete = if (node.isCustom) ({ onDeleteCustomNode(node.url) }) else null,
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddNodeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddNodeSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            AddCustomNodeSheet(
                defaultNetwork = uiState.preferences.selectedNetwork,
                onCancel = { showAddNodeSheet = false },
                onSave = { name, url, region, network, setDefault, setError ->
                    onAddCustomNode(name, url, region, network, setDefault) { ok, msg ->
                        if (ok) showAddNodeSheet = false else setError(msg)
                    }
                },
            )
        }
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NodeCard(
    node: NodeEntity,
    isActive: Boolean,
    highestHeight: Long,
    isScanning: Boolean,
    onConnect: () -> Unit,
    onSetDefault: () -> Unit,
    onPing: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val blockLag = if (node.online && highestHeight > 0L && node.blockHeight > 0L) {
        highestHeight - node.blockHeight
    } else {
        -1L
    }

    VaultCard(
        borderColor = when {
            isActive -> NemTeal
            node.isDefault -> NemGold.copy(alpha = 0.6f)
            else -> SlateBorder
        },
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onConnect),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPulseDot(online = node.online, isScanning = isScanning, sizeDp = 9)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = node.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isActive) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Node aktif",
                                tint = NemTeal,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    Text(
                        text = node.url,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onPing, modifier = Modifier.testTag("ping_node_btn")) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Uji koneksi supernode",
                        tint = NemCyan,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onSetDefault) {
                    Icon(
                        imageVector = if (node.isDefault) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = "Jadikan node default",
                        tint = if (node.isDefault) NemGold else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus node kustom",
                            tint = StatusError,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SecurityBadge(isTls = node.isTls)
                LatencyPill(latencyMs = node.latencyMs, online = node.online)
                InfoTag(
                    text = node.network,
                    containerColor = if (node.network == "MAINNET") NemCyanDark else NemGoldDark,
                    contentColor = if (node.network == "MAINNET") NemCyan else NemGold,
                )
                if (node.isDefault) {
                    InfoTag(text = "DEFAULT", containerColor = NemGoldDark, contentColor = NemGold)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = when {
                        !node.online -> node.statusMessage
                        blockLag == 0L -> "#${node.blockHeight} (Sinkron)"
                        blockLag > 0L -> "#${node.blockHeight} (-$blockLag)"
                        else -> node.region
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (node.online && blockLag <= 1L) NemTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AddCustomNodeSheet(
    defaultNetwork: String,
    onCancel: () -> Unit,
    onSave: (
        name: String,
        url: String,
        region: String,
        network: String,
        setDefault: Boolean,
        setError: (String) -> Unit,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("Pribadi") }
    var network by remember { mutableStateOf(defaultNetwork) }
    var setAsDefault by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Tambah Node NIS1 Kustom",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Gunakan https://host:7891 untuk koneksi TLS aman, atau http://host:7890 untuk server NIS1 standar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Node") },
            placeholder = { Text("Misal: Supernode Jakarta") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_node_name_input"),
        )

        OutlinedTextField(
            value = url,
            onValueChange = {
                url = it
                errorText = null
            },
            label = { Text("URL Endpoint Supernode / NIS1") },
            placeholder = { Text("https://node-anda.com:7891") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("custom_node_url_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = url.trim().startsWith("https://", true) && url.trim().endsWith(":7891"),
                onClick = {
                    val cleanHost = url.trim()
                        .removePrefix("https://").removePrefix("http://")
                        .substringBefore('/').substringBefore(':')
                    if (cleanHost.isNotBlank()) {
                        url = "https://$cleanHost:7891"
                    } else {
                        url = "https://:7891"
                    }
                    errorText = null
                },
                label = { Text("HTTPS :7891 (SSL)") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
            FilterChip(
                selected = url.trim().startsWith("http://", true) && url.trim().endsWith(":7890"),
                onClick = {
                    val cleanHost = url.trim()
                        .removePrefix("https://").removePrefix("http://")
                        .substringBefore('/').substringBefore(':')
                    if (cleanHost.isNotBlank()) {
                        url = "http://$cleanHost:7890"
                    } else {
                        url = "http://:7890"
                    }
                    errorText = null
                },
                label = { Text("HTTP :7890") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
        }

        OutlinedTextField(
            value = region,
            onValueChange = { region = it },
            label = { Text("Lokasi / Label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("MAINNET", "TESTNET").forEach { net ->
                FilterChip(
                    selected = network == net,
                    onClick = { network = net },
                    label = { Text(net) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { setAsDefault = !setAsDefault },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = setAsDefault,
                onCheckedChange = { setAsDefault = it },
            )
            Text(
                text = "Tetapkan sebagai Node Default & hubungkan sekarang",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (errorText != null) {
            Text(
                text = errorText.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = StatusError,
            )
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
                    onSave(name, url, region, network, setAsDefault) { err -> errorText = err }
                },
                modifier = Modifier
                    .weight(1.6f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_custom_node_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NemTeal,
                    contentColor = ObsidianBackground,
                ),
            ) {
                Text("Simpan & Uji Node")
            }
        }
    }
}
