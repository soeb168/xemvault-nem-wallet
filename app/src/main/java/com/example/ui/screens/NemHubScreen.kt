package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GroupWork
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Token
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.ApostilleHelper
import com.example.core.security.ApostilleProof
import com.example.core.security.NemAddressValidator
import com.example.ui.EcosystemUiState
import com.example.ui.NemEcosystemViewModel
import com.example.ui.XemUiState
import com.example.ui.components.InfoTag
import com.example.ui.components.SectionHeader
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

private enum class NemModule(val label: String, val icon: ImageVector, val tag: String) {
    NAMESPACE("Namespace", Icons.Rounded.AlternateEmail, "mod_namespace"),
    MOSAIC("Mosaic", Icons.Rounded.Token, "mod_mosaic"),
    MULTISIG("Multisig", Icons.Rounded.GroupWork, "mod_multisig"),
    APOSTILLE("Apostille", Icons.Rounded.Gavel, "mod_apostille"),
    EXPLORER("Explorer", Icons.Rounded.TravelExplore, "mod_explorer"),
    HARVESTING("Harvest", Icons.Rounded.Bolt, "mod_harvest"),
}

@Composable
fun NemHubScreen(
    uiState: XemUiState,
    ecoViewModel: NemEcosystemViewModel,
    onNavigateToPayout: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val ecoState by ecoViewModel.state.collectAsStateWithLifecycle()
    var selectedModule by remember { mutableStateOf(NemModule.NAMESPACE) }
    val activeAddr = uiState.activeWallet?.address.orEmpty()

    LaunchedEffect(activeAddr) {
        if (activeAddr.isNotBlank()) {
            ecoViewModel.loadForWallet(activeAddr)
        }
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
                    title = "Ekosistem & Fitur NEM",
                    subtitle = "Namespace, Mosaic, Smart Asset Multisig, Apostille & Explorer",
                    trailing = {
                        IconButton(
                            onClick = {
                                if (activeAddr.isNotBlank()) ecoViewModel.loadForWallet(activeAddr)
                                else onNotify("Tambahkan wallet NEM terlebih dahulu di Beranda")
                            },
                            enabled = !ecoState.isBusy,
                            modifier = Modifier.testTag("eco_refresh_btn"),
                        ) {
                            if (ecoState.isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NemTeal)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan data NEM", tint = NemTeal)
                            }
                        }
                    },
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NemModule.entries.forEach { mod ->
                        FilterChip(
                            selected = selectedModule == mod,
                            onClick = { selectedModule = mod },
                            label = { Text(mod.label) },
                            leadingIcon = { Icon(mod.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag(mod.tag),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NemTealDark,
                                selectedLabelColor = NemTeal,
                                selectedLeadingIconColor = NemTeal,
                            ),
                        )
                    }
                }
            }

            if (!ecoState.statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NemCyanDark,
                        border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = ecoState.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = NemCyan,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            when (selectedModule) {
                NemModule.NAMESPACE -> item {
                    NamespaceModulePanel(
                        ecoState = ecoState,
                        network = uiState.preferences.selectedNetwork,
                        onSearch = ecoViewModel::checkNamespaceAvailability,
                        onNotify = onNotify,
                    )
                }

                NemModule.MOSAIC -> item {
                    MosaicModulePanel(
                        ecoState = ecoState,
                        onLookupSupply = ecoViewModel::lookupMosaicSupply,
                        onNotify = onNotify,
                    )
                }

                NemModule.MULTISIG -> item {
                    MultisigModulePanel(
                        ecoState = ecoState,
                        defaultAddress = activeAddr,
                        onInspect = ecoViewModel::inspectMultisigAccount,
                        onNotify = onNotify,
                    )
                }

                NemModule.APOSTILLE -> item {
                    ApostilleModulePanel(onNotify = onNotify)
                }

                NemModule.EXPLORER -> item {
                    ExplorerModulePanel(
                        ecoState = ecoState,
                        onLookupAddress = ecoViewModel::exploreAddress,
                        onLookupBlock = ecoViewModel::exploreBlock,
                        onLookupTx = ecoViewModel::exploreTransaction,
                    )
                }

                NemModule.HARVESTING -> item {
                    HarvestingModulePanel(
                        uiState = uiState,
                        onOpenPayout = onNavigateToPayout,
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun NamespaceModulePanel(
    ecoState: EcosystemUiState,
    network: String,
    onSearch: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var parentNs by remember { mutableStateOf("") }
    var newPart by remember { mutableStateOf("") }
    val isSub = parentNs.isNotBlank()
    val rentalFee = if (isSub) 10L else 100L

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        VaultCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cek Ketersediaan Namespace", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Namespace adalah nama domain unik di blockchain NEM (contoh: perusahaan atau perusahaan.token).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Nama Namespace / Sub-namespace") },
                    placeholder = { Text("contoh: nemid atau nemid.pay") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("ns_search_input"),
                )
                Button(
                    onClick = { onSearch(query) },
                    enabled = query.isNotBlank() && !ecoState.isBusy,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("ns_search_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cek Live di Node NIS1")
                }

                if (ecoState.namespaceSearchDone) {
                    val info = ecoState.namespaceLookupResult
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (info == null) NemTealDark else NemGoldDark,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (info == null) "Tersedia untuk didaftarkan" else "Sudah Terdaftar: ${info.fqn}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (info == null) NemTeal else NemGold,
                            )
                            if (info != null) {
                                Text(
                                    text = "Pemilik: ${NemAddressValidator.shortenAddress(info.owner)} · Blok #${info.height}",
                                    style = MonoDataText,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }

        VaultCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Namespace Wallet Aktif (${ecoState.accountNamespaces.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (ecoState.accountNamespaces.isEmpty()) {
                    Text(
                        "Belum ada namespace pada alamat wallet aktif atau belum disinkronkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    ecoState.accountNamespaces.forEach { ns ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(ns.fqn, style = MonoDataText.copy(fontWeight = FontWeight.Bold), color = NemTeal)
                            Text("Blok #${ns.height}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        VaultCard(borderColor = NemGold.copy(alpha = 0.35f)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Buat Draft Pendaftaran Namespace", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                OutlinedTextField(
                    value = parentNs,
                    onValueChange = { parentNs = it },
                    label = { Text("Parent Namespace (Kosongkan untuk Root)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = newPart,
                    onValueChange = { newPart = it },
                    label = { Text("Nama Namespace Baru") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Biaya sewa NIS1: $rentalFee XEM (${if (isSub) "Sub-namespace" else "Root Namespace"}) + 0.15 XEM tx fee",
                    style = MaterialTheme.typography.labelSmall,
                    color = NemGold,
                )
                OutlinedButton(
                    onClick = {
                        val fqn = if (isSub) "${parentNs.trim()}.${newPart.trim()}".lowercase() else newPart.trim().lowercase()
                        val draft = """
                            NEM ProvisionNamespace Draft ($network)
                            Type: ${if (isSub) "Sub-namespace" else "Root Namespace"}
                            FQN: $fqn
                            Rental Fee: $rentalFee XEM
                            Tx Fee: 0.15 XEM
                        """.trimIndent()
                        copyToClipboard(context, "Draft Namespace NEM", draft)
                        onNotify("Draft pendaftaran namespace '$fqn' disalin")
                    },
                    enabled = newPart.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    border = BorderStroke(1.dp, NemGold.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Draft Namespace", color = NemGold)
                }
            }
        }
    }
}

@Composable
private fun MosaicModulePanel(
    ecoState: EcosystemUiState,
    onLookupSupply: (String, String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var lookupNs by remember { mutableStateOf("nem") }
    var lookupName by remember { mutableStateOf("xem") }
    var createNs by remember { mutableStateOf("") }
    var createName by remember { mutableStateOf("") }
    var createSupply by remember { mutableStateOf("1000000") }
    var createDiv by remember { mutableStateOf("2") }
    var supplyMutable by remember { mutableStateOf(true) }
    var transferable by remember { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        VaultCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cek Supply Mosaic On-Chain", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lookupNs,
                        onValueChange = { lookupNs = it },
                        label = { Text("Namespace") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = lookupName,
                        onValueChange = { lookupName = it },
                        label = { Text("Nama Mosaic") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Button(
                    onClick = { onLookupSupply(lookupNs, lookupName) },
                    enabled = !ecoState.isBusy,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("mosaic_lookup_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
                ) {
                    Text("Cek Supply Live")
                }
                ecoState.mosaicSupplyResult?.let { sup ->
                    Surface(shape = RoundedCornerShape(12.dp), color = NemTealDark, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(sup.mosaicId?.fullName.orEmpty(), style = MonoDataText.copy(fontWeight = FontWeight.Bold), color = NemTeal)
                            Text("Supply: ${sup.supply}", style = MonoDataText, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        VaultCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Mosaic Dimiliki (${ecoState.ownedMosaics.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (ecoState.ownedMosaics.isEmpty()) {
                    Text("Belum ada token mosaic pada wallet aktif.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    ecoState.ownedMosaics.forEach { m ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(m.mosaicId?.fullName.orEmpty(), style = MonoDataText, color = NemCyan, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("${m.quantity}", style = MonoDataText.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        VaultCard(borderColor = NemGold.copy(alpha = 0.35f)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Buat Draft Token / Mosaic Kustom", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Di NEM NIS1, Mosaic adalah Smart Asset token kustom dengan biaya sewa tetap 10 XEM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = createNs, onValueChange = { createNs = it }, label = { Text("Namespace") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = createName, onValueChange = { createName = it }, label = { Text("Nama Token") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = createSupply, onValueChange = { createSupply = it }, label = { Text("Initial Supply") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = createDiv, onValueChange = { createDiv = it }, label = { Text("Desimal (0-6)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = supplyMutable, onCheckedChange = { supplyMutable = it })
                    Text("Supply Mutable", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(12.dp))
                    Checkbox(checked = transferable, onCheckedChange = { transferable = it })
                    Text("Transferable", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(
                    onClick = {
                        val draft = """
                            NEM MosaicDefinitionCreation Draft
                            Mosaic ID: ${createNs.trim().lowercase()}:${createName.trim().lowercase()}
                            Initial Supply: $createSupply
                            Divisibility: $createDiv
                            Supply Mutable: $supplyMutable
                            Transferable: $transferable
                            Rental Fee: 10 XEM | Tx Fee: 0.15 XEM
                        """.trimIndent()
                        copyToClipboard(context, "Draft Mosaic NEM", draft)
                        onNotify("Draft pembuatan token Mosaic disalin")
                    },
                    enabled = createNs.isNotBlank() && createName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    border = BorderStroke(1.dp, NemGold.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Draft Token Mosaic", color = NemGold)
                }
            }
        }
    }
}

@Composable
private fun MultisigModulePanel(
    ecoState: EcosystemUiState,
    defaultAddress: String,
    onInspect: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var targetAddr by remember(defaultAddress) { mutableStateOf(defaultAddress) }
    var minCosig by remember { mutableStateOf("2") }
    var cosigList by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        VaultCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Kontrak Multisig (Smart Contract NEM)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "NEM menjalankan smart contract keamanan M-of-N langsung di level protokol tanpa risiko bug Solidity. Cek status multisig dan transaksi pending akun mana pun.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = targetAddr,
                    onValueChange = { targetAddr = it },
                    label = { Text("Alamat Akun NEM") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("multisig_addr_input"),
                )
                Button(
                    onClick = { onInspect(targetAddr) },
                    enabled = !ecoState.isBusy,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("multisig_inspect_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
                ) {
                    Text("Periksa Kontrak Multisig")
                }

                ecoState.multisigAccount?.let { acc ->
                    val cosigs = acc.meta?.cosignatories.orEmpty()
                    val minReq = acc.account?.multisigInfo?.minCosignatories ?: 0
                    Surface(shape = RoundedCornerShape(12.dp), color = SlateElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            InfoTag(
                                text = if (cosigs.isEmpty()) "AKUN STANDAR" else "MULTISIG $minReq-of-${cosigs.size}",
                                containerColor = if (cosigs.isEmpty()) NemCyanDark else NemGoldDark,
                                contentColor = if (cosigs.isEmpty()) NemCyan else NemGold,
                            )
                            if (cosigs.isNotEmpty()) {
                                cosigs.forEach { c ->
                                    Text("• ${NemAddressValidator.shortenAddress(c.address.orEmpty())}", style = MonoDataText, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            Text(
                                "Transaksi unconfirmed/pending: ${ecoState.unconfirmedTxs.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        VaultCard(borderColor = NemGold.copy(alpha = 0.35f)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Builder Draft Kontrak Multisig", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                OutlinedTextField(
                    value = minCosig,
                    onValueChange = { minCosig = it },
                    label = { Text("Minimal Tanda Tangan (M)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cosigList,
                    onValueChange = { cosigList = it },
                    label = { Text("Daftar Alamat Cosignatory (pisahkan koma)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        val draft = """
                            NEM MultisigAggregateModification Draft
                            Min Cosignatories (M): $minCosig
                            Cosignatories:
                            ${cosigList.split(",").map { it.trim() }.filter { it.isNotBlank() }.joinToString("\n") { "- $it" }}
                            Fee: 0.5 XEM
                        """.trimIndent()
                        copyToClipboard(context, "Draft Multisig NEM", draft)
                        onNotify("Draft kontrak Multisig disalin")
                    },
                    enabled = cosigList.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    border = BorderStroke(1.dp, NemGold.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Draft Kontrak Multisig", color = NemGold)
                }
            }
        }
    }
}

@Composable
private fun ApostilleModulePanel(onNotify: (String) -> Unit) {
    val context = LocalContext.current
    var docText by remember { mutableStateOf("") }
    var proof by remember { mutableStateOf<ApostilleProof?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.onSuccess { bytes ->
                if (bytes != null) {
                    proof = ApostilleHelper.createFromBytes(uri.lastPathSegment ?: "Dokumen", bytes)
                    onNotify("Hash SHA-256 Apostille berhasil dibuat dari dokumen")
                }
            }.onFailure {
                onNotify("Gagal membaca file dokumen")
            }
        }
    }

    VaultCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Apostille — Notarisasi Dokumen On-Chain", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Hitung sidik jari kriptografi SHA-256 secara lokal tanpa mengunggah file Anda. Hasil payload `fe4e545901...` adalah format resmi Apostille NEM NIS1.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = docText,
                onValueChange = { docText = it },
                label = { Text("Teks / Isi Kontrak yang Akan Dinotariskan") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("apostille_text_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        proof = ApostilleHelper.createFromText("Teks Kontrak", docText)
                        onNotify("Payload Apostille SHA-256 dibuat")
                    },
                    enabled = docText.isNotBlank(),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("apostille_hash_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
                ) {
                    Text("Buat Hash Teks")
                }
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("apostille_pick_file_btn"),
                    border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = NemCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pilih File", color = NemCyan)
                }
            }

            proof?.let { p ->
                Surface(shape = RoundedCornerShape(12.dp), color = SlateElevated, border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.4f))) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${p.label} (${p.byteLength} byte)", style = MaterialTheme.typography.labelMedium, color = NemTeal)
                        Text("SHA-256: ${p.sha256Hex}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Payload Apostille:\n${p.payloadHex}", style = MaterialTheme.typography.labelSmall, color = NemGold)
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "Apostille NEM Payload", p.payloadHex)
                                onNotify("Payload hex Apostille disalin")
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Salin Payload Notarisasi")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExplorerModulePanel(
    ecoState: EcosystemUiState,
    onLookupAddress: (String) -> Unit,
    onLookupBlock: (String) -> Unit,
    onLookupTx: (String) -> Unit,
) {
    var mode by remember { mutableStateOf("AKUN") }
    var input by remember { mutableStateOf("") }

    VaultCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("NEM Block & Account Explorer", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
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
                            "BLOK" -> "Tinggi Blok (angka)"
                            else -> "Hash Transaksi (hex)"
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (mode == "BLOK") KeyboardType.Number else KeyboardType.Text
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
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("explorer_search_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Cari di Node NIS1 Aktif")
            }

            if (mode == "AKUN") {
                ecoState.explorerAccount?.account?.let { a ->
                    Surface(shape = RoundedCornerShape(12.dp), color = SlateElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Saldo: ${NemAddressValidator.formatMicroXem(a.balance, 4, true)}", style = MonoDataText.copy(fontWeight = FontWeight.Bold), color = NemTeal)
                            Text("Vested: ${NemAddressValidator.formatMicroXem(a.vestedBalance, 4, true)}", style = MonoDataText, color = NemGold)
                            Text("Importance: ${NemAddressValidator.formatImportance(a.importance)}", style = MonoDataText, color = MaterialTheme.colorScheme.onSurface)
                            Text("Blok Dipanen: ${a.harvestedBlocks}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            } else if (mode == "BLOK") {
                ecoState.explorerBlock?.let { b ->
                    Surface(shape = RoundedCornerShape(12.dp), color = SlateElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Blok #${b.height}", style = MonoDataText.copy(fontWeight = FontWeight.Bold), color = NemTeal)
                            Text("Waktu: ${NemAddressValidator.formatNemTimestamp(b.timeStamp)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Jumlah Transaksi: ${b.transactions.size}", style = MaterialTheme.typography.labelSmall, color = NemGold)
                        }
                    }
                }
            } else {
                ecoState.explorerTx?.let { pair ->
                    val tx = pair.transaction
                    Surface(shape = RoundedCornerShape(12.dp), color = SlateElevated, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Blok #${pair.meta?.height ?: 0L}", style = MonoDataText.copy(fontWeight = FontWeight.Bold), color = NemTeal)
                            Text("Jumlah: ${NemAddressValidator.formatMicroXem(tx?.amount ?: 0L, 4, true)}", style = MonoDataText, color = NemGold)
                            Text("Biaya: ${NemAddressValidator.formatMicroXem(tx?.fee ?: 0L, 4, true)}", style = MonoDataText, color = MaterialTheme.colorScheme.onSurface)
                            Text("Penerima: ${NemAddressValidator.shortenAddress(tx?.recipient.orEmpty())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HarvestingModulePanel(
    uiState: XemUiState,
    onOpenPayout: () -> Unit,
) {
    val vestedXem = (uiState.activeWallet?.vestedBalanceMicro ?: 0L) / NemAddressValidator.MICRO_XEM_PER_XEM
    val eligible = vestedXem >= 10_000L
    VaultCard(borderColor = if (eligible) NemTeal.copy(alpha = 0.5f) else SlateBorder) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            InfoTag(
                text = if (eligible) "MEMENUHI SYARAT HARVEST" else "BUTUH 10,000 XEM VESTED",
                containerColor = if (eligible) NemTealDark else NemGoldDark,
                contentColor = if (eligible) NemTeal else NemGold,
            )
            Text("Delegated Harvesting NIS1", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "NEM menggunakan konsensus Proof-of-Importance (PoI). Saldo vested minimal 10,000 XEM memungkinkan akun Anda mendelegasikan harvesting ke node NIS1 aktif secara aman tanpa memindahkan dana.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Status Remote: ${uiState.activeWallet?.remoteHarvestStatus ?: "INACTIVE"} · Vested: $vestedXem XEM",
                style = MonoDataText,
                color = NemCyan,
            )
            Button(
                onClick = onOpenPayout,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NemGold, contentColor = ObsidianBackground),
            ) {
                Text("Buka Monitor Payout & Node Harvesting")
            }
        }
    }
}
