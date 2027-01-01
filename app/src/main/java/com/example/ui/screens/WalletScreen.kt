package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.data.TransactionEntity
import com.example.core.data.WalletAccountEntity
import com.example.core.security.NemAddressValidator
import com.example.ui.SyncState
import com.example.ui.XemUiState
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.WorldCatalog
import com.example.ui.components.AllCurrenciesSheetContent
import com.example.ui.components.ContactsSheetContent
import com.example.ui.components.CopyAddressChip
import com.example.ui.components.InfoTag
import com.example.ui.components.LatencyPill
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.SecurityBadge
import com.example.ui.components.StatusPulseDot
import com.example.ui.components.TransactionDetailSheetContent
import com.example.ui.components.TxStatusBadge
import com.example.ui.components.VaultCard
import com.example.ui.components.XemPriceBannerCard
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MonoBalanceLarge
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
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    uiState: XemUiState,
    onNavigateToNodes: () -> Unit,
    onNavigateToTransfer: (initialTab: Int) -> Unit,
    onNavigateToPayout: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSecurityAudit: () -> Unit,
    onRefreshSync: () -> Unit,
    onRefreshPrices: () -> Unit,
    onSelectCurrency: (String) -> Unit,
    onAddWalletWithSecurity: (
        label: String,
        address: String,
        privateKeyHex: String?,
        pqProtected: Boolean,
        hasMnemonicBackup: Boolean,
        pqFingerprint: String,
        derivationIndex: Int,
        onDone: (Boolean, String) -> Unit,
    ) -> Unit,
    onSwitchWallet: (String) -> Unit,
    onRenameWallet: (address: String, newLabel: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onDeleteWallet: (String) -> Unit,
    onOpenWalletsMenu: () -> Unit,
    onSaveContact: (id: Long, name: String, address: String, note: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onDeleteContact: (Long) -> Unit,
    onOpenTxInExplorer: (String) -> Unit = {},
    onLockNow: () -> Unit,
    onCopyMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var showAddWalletSheet by remember { mutableStateOf(false) }
    var showSwitchWalletSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showAllCurrenciesSheet by remember { mutableStateOf(false) }
    var selectedTxForDetail by remember { mutableStateOf<TransactionEntity?>(null) }
    var showContactsSheet by remember { mutableStateOf(false) }
    var prefillContactAddr by remember { mutableStateOf("") }
    val isScanning = uiState.syncState is SyncState.Scanning
    val balanceXem = (uiState.activeWallet?.balanceMicro ?: 0L) / 1_000_000.0
    val selectedCurrency = uiState.preferences.fiatCurrencyCode

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                WalletTopHeader(
                    network = uiState.preferences.selectedNetwork,
                    isScanning = isScanning,
                    online = uiState.activeNode?.online == true,
                    latencyMs = uiState.activeNode?.latencyMs ?: 0L,
                    walletCount = uiState.wallets.size,
                    lockEnabled = uiState.preferences.walletLockEnabled,
                    onOpenSwitcher = onOpenWalletsMenu,
                    onAddWallet = { showAddWalletSheet = true },
                    onSync = onRefreshSync,
                    onOpenAudit = onNavigateToSecurityAudit,
                    onOpenSettings = onNavigateToSettings,
                    onLockNow = onLockNow,
                )
            }

            item {
                ActiveNodeStrip(
                    nodeName = uiState.activeNode?.name ?: "Mencari node…",
                    latencyMs = uiState.activeNode?.latencyMs ?: 0L,
                    online = uiState.activeNode?.online == true,
                    onlineCount = uiState.onlineNetworkNodesCount,
                    totalCount = uiState.networkNodes.size,
                    isTls = uiState.activeNode?.isTls ?: true,
                    autoEnabled = uiState.preferences.autoNodeEnabled,
                    isScanning = isScanning,
                    onClick = onNavigateToNodes,
                )
            }

            item {
                val active = uiState.activeWallet
                if (active != null) {
                    HeroBalanceCard(
                        wallet = active,
                        highestHeight = uiState.highestBlockHeight,
                        totalHarvestMicro = uiState.totalHarvestRewardMicro,
                        fiatCurrencyCode = selectedCurrency,
                        unitPriceInFiat = uiState.activeXemUnitPriceInSelectedCurrency,
                        onCopyAddress = {
                            copyToClipboard(context, "Alamat NEM", active.address)
                            onCopyMessage("Alamat NEM disalin ke clipboard")
                        },
                        onSwitchWallet = onOpenWalletsMenu,
                        onEditWalletName = { showRenameDialog = true },
                    )
                } else {
                    OnboardingWalletCard(
                        onAddWallet = { showAddWalletSheet = true },
                        onExploreNodes = onNavigateToNodes,
                    )
                }
            }

            item {
                XemPriceBannerCard(
                    market = uiState.market,
                    currencyCode = selectedCurrency,
                    balanceXem = balanceXem,
                    onRefreshPrice = onRefreshPrices,
                    onOpenAllCurrencies = { showAllCurrenciesSheet = true },
                )
            }

            item {
                QuickActionBar(
                    onSend = { onNavigateToTransfer(0) },
                    onReceive = { onNavigateToTransfer(1) },
                    onContacts = {
                        prefillContactAddr = ""
                        showContactsSheet = true
                    },
                    onSync = onRefreshSync,
                )
            }

            if (uiState.activeWallet != null) {
                item {
                    AccountMetricsRow(
                        vestedMicro = uiState.activeWallet.vestedBalanceMicro,
                        importance = uiState.activeWallet.importance,
                        harvestedBlocks = uiState.activeWallet.harvestedBlocks,
                        remoteStatus = uiState.activeWallet.remoteHarvestStatus,
                    )
                }
            }

            item {
                SectionHeader(
                    title = strings.onChainActivity,
                    subtitle = if (uiState.preferences.lastGlobalSyncMs > 0L) {
                        "Sinkron terakhir pukul ${NemAddressValidator.formatUnixMs(uiState.preferences.lastGlobalSyncMs)}"
                    } else {
                        "Data langsung dari node NIS1 aktif"
                    },
                )
            }

            if (uiState.activeWallet == null) {
                item {
                    EmptyActivityCard(
                        title = "Belum ada wallet aktif",
                        body = "Buat wallet baru 24 kata tahan kuantum, pulihkan frasa kata, atau scan QR Wallet XEM PC Anda.",
                        actionLabel = strings.addWallet,
                        onAction = { showAddWalletSheet = true },
                    )
                }
            } else if (uiState.transactions.isEmpty()) {
                item {
                    EmptyActivityCard(
                        title = "Belum ada transaksi tersinkron",
                        body = "Pastikan node aktif sedang online lalu tekan Sinkron untuk memuat riwayat transfer terbaru dari alamat ini.",
                        actionLabel = "Sinkron Sekarang",
                        onAction = onRefreshSync,
                    )
                }
            } else {
                items(uiState.transactions, key = { it.txHash }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        onOpenDetail = { selectedTxForDetail = tx },
                        onOpenExplorer = { onOpenTxInExplorer(tx.txHash) },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    selectedTxForDetail?.let { tx ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedTxForDetail = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            TransactionDetailSheetContent(
                tx = tx,
                onSaveSenderAsContact = { addr ->
                    selectedTxForDetail = null
                    prefillContactAddr = addr
                    showContactsSheet = true
                },
                onOpenInExplorer = { hash ->
                    selectedTxForDetail = null
                    onOpenTxInExplorer(hash)
                },
                onNotify = onCopyMessage,
                onClose = { selectedTxForDetail = null },
            )
        }
    }

    if (showRenameDialog && uiState.activeWallet != null) {
        val active = uiState.activeWallet
        RenameWalletDialog(
            currentName = active.label,
            onDismiss = { showRenameDialog = false },
            onSave = { newName, setError ->
                onRenameWallet(active.address, newName) { ok, msg ->
                    if (ok) showRenameDialog = false else setError(msg)
                }
            },
        )
    }

    if (showContactsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showContactsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            ContactsSheetContent(
                contacts = uiState.contacts,
                prefillAddress = prefillContactAddr,
                startInAddMode = prefillContactAddr.isNotBlank(),
                onSaveContact = onSaveContact,
                onDeleteContact = onDeleteContact,
                onPickContact = null,
                onNotify = onCopyMessage,
            )
        }
    }

    if (showAllCurrenciesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAllCurrenciesSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            AllCurrenciesSheetContent(
                market = uiState.market,
                selectedCurrencyCode = selectedCurrency,
                balanceXem = balanceXem,
                onSelectCurrency = { code ->
                    onSelectCurrency(code)
                    showAllCurrenciesSheet = false
                },
            )
        }
    }

    if (showAddWalletSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddWalletSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            AddWalletSheetContent(
                onCancel = { showAddWalletSheet = false },
                onSubmit = { label, addr, privKey, pqProtected, hasMnemonicBackup, pqFp, idx, setError ->
                    onAddWalletWithSecurity(
                        label,
                        addr,
                        privKey,
                        pqProtected,
                        hasMnemonicBackup,
                        pqFp,
                        idx,
                    ) { ok, msg ->
                        if (ok) showAddWalletSheet = false else setError(msg)
                    }
                },
                onNotify = onCopyMessage,
            )
        }
    }

    if (showSwitchWalletSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSwitchWalletSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            SwitchWalletSheetContent(
                wallets = uiState.wallets,
                onSelect = { addr ->
                    onSwitchWallet(addr)
                    showSwitchWalletSheet = false
                },
                onDelete = onDeleteWallet,
                onAddNew = {
                    showSwitchWalletSheet = false
                    showAddWalletSheet = true
                },
            )
        }
    }
}

@Composable
private fun WalletTopHeader(
    network: String,
    isScanning: Boolean,
    online: Boolean,
    latencyMs: Long,
    walletCount: Int,
    lockEnabled: Boolean,
    onOpenSwitcher: () -> Unit,
    onAddWallet: () -> Unit,
    onSync: () -> Unit,
    onOpenAudit: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockNow: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "XemVault",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                OnlineStatusBadge(
                    online = online,
                    isScanning = isScanning,
                    latencyMs = 0L,
                    modifier = Modifier.testTag("header_online_status_badge"),
                )
            }
            Text(
                text = "$network • Kunci aman terenkripsi di HP",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (lockEnabled) {
                IconButton(
                    onClick = onLockNow,
                    modifier = Modifier.testTag("lock_wallet_now_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Kunci wallet sekarang",
                        tint = NemGold,
                    )
                }
            }
            IconButton(
                onClick = onOpenAudit,
                modifier = Modifier.testTag("open_security_audit_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Audit keamanan wallet",
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("open_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Pengaturan",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (walletCount > 0) {
                IconButton(
                    onClick = onOpenSwitcher,
                    modifier = Modifier.testTag("switch_wallet_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = "Menu Wallet",
                        tint = NemTeal,
                    )
                }
            }
            IconButton(
                onClick = onAddWallet,
                modifier = Modifier.testTag("add_wallet_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah wallet",
                    tint = NemTeal,
                )
            }
            IconButton(
                onClick = onSync,
                enabled = !isScanning,
                modifier = Modifier.testTag("sync_wallet_button"),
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
                        contentDescription = "Sinkronkan node dan saldo",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveNodeStrip(
    nodeName: String,
    latencyMs: Long,
    online: Boolean,
    onlineCount: Int,
    totalCount: Int,
    isTls: Boolean,
    autoEnabled: Boolean,
    isScanning: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("active_node_strip"),
        shape = RoundedCornerShape(16.dp),
        color = if (online) NemTealDark.copy(alpha = 0.45f) else StatusErrorDark.copy(alpha = 0.45f),
        border = BorderStroke(
            1.5.dp,
            if (online) NemTeal.copy(alpha = 0.65f) else StatusError.copy(alpha = 0.55f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatusPulseDot(online = online, isScanning = isScanning, sizeDp = 11)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = when {
                            isScanning -> "Menghubungkan node…"
                            online -> "ONLINE • $nodeName"
                            else -> "OFFLINE • Ketuk untuk sambungkan"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (online) NemTeal else if (isScanning) NemCyan else StatusError,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (autoEnabled) {
                        InfoTag(text = "AUTO", containerColor = NemCyanDark, contentColor = NemCyan)
                    }
                }
                Text(
                    text = when {
                        isScanning -> "Memilih node tercepat & terenkripsi…"
                        online -> "$onlineCount/$totalCount node siap • Dana aman terenkripsi lokal"
                        else -> "Tidak perlu panik — kunci aman di HP, ketuk cek node"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SecurityBadge(isTls = isTls)
            LatencyPill(latencyMs = latencyMs, online = online)
        }
    }
}

@Composable
private fun HeroBalanceCard(
    wallet: WalletAccountEntity,
    highestHeight: Long,
    totalHarvestMicro: Long,
    fiatCurrencyCode: String,
    unitPriceInFiat: Double,
    onCopyAddress: () -> Unit,
    onSwitchWallet: () -> Unit,
    onEditWalletName: () -> Unit,
) {
    val balanceFiat = (wallet.balanceMicro / 1_000_000.0) * unitPriceInFiat

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.35f)),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBackground,
                                SlateCard,
                                NemTealDark.copy(alpha = 0.45f),
                            )
                        )
                    )
            )
            Image(
                painter = painterResource(R.drawable.img_xem_balance_logo),
                contentDescription = "Logo NEM XEM",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .size(136.dp),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBackground.copy(alpha = 0.88f),
                                ObsidianBackground.copy(alpha = 0.50f),
                                Color.Transparent,
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onSwitchWallet)
                                .padding(vertical = 2.dp),
                        ) {
                            Icon(
                                imageVector = if (wallet.hasEncryptedKey) Icons.Rounded.Key else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = if (wallet.hasEncryptedKey) NemTeal else NemCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = wallet.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFF2F6FC),
                            )
                        }
                        IconButton(
                            onClick = onEditWalletName,
                            modifier = Modifier.testTag("edit_active_wallet_name_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit nama wallet",
                                tint = NemTeal,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                    InfoTag(
                        text = when {
                            wallet.pqProtected -> "PQ Shield • Kyber"
                            wallet.hasEncryptedKey -> "Keystore AES-256"
                            else -> "Watch-Only"
                        },
                        containerColor = when {
                            wallet.pqProtected -> NemCyanDark
                            wallet.hasEncryptedKey -> NemTealDark
                            else -> SlateElevated
                        },
                        contentColor = when {
                            wallet.pqProtected -> NemCyan
                            wallet.hasEncryptedKey -> NemTeal
                            else -> Color(0xFFCBD5E1)
                        },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Saldo Tersedia",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = NemAddressValidator.formatMicroXem(wallet.balanceMicro, maxDecimals = 4),
                            style = MonoBalanceLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Text(
                            text = "XEM",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                color = NemTeal,
                            ),
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    if (unitPriceInFiat > 0.0) {
                        Text(
                            text = "≈ ${WorldCatalog.formatFiatAmount(balanceFiat, fiatCurrencyCode)}",
                            style = MonoDataText.copy(fontWeight = FontWeight.SemiBold),
                            color = NemCyan,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CopyAddressChip(
                        label = NemAddressValidator.shortenAddress(wallet.address),
                        onClick = onCopyAddress,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "Tinggi Blok",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (highestHeight > 0L) "#$highestHeight" else "—",
                                style = MonoDataText,
                                color = NemGold,
                            )
                        }
                    }
                }

                if (totalHarvestMicro > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = NemGold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Reward harvesting terlacak: ${NemAddressValidator.formatMicroXem(totalHarvestMicro, showUnit = true)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NemGold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingWalletCard(
    onAddWallet: () -> Unit,
    onExploreNodes: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_vault_bg)
    } else null

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.30f)),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_vault_bg,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(ObsidianBackground.copy(alpha = 0.65f))
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = NemTealDark,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = NemTeal,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Text(
                    text = "Hubungkan Wallet NEM Anda",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Pantau saldo XEM asli secara real-time, impor private key terenkripsi Android Keystore AES-256, dan terhubung otomatis ke node NIS1 tercepat & teraman.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onAddWallet,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("onboarding_add_wallet_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NemTeal,
                            contentColor = ObsidianBackground,
                        ),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Wallet")
                    }
                    OutlinedButton(
                        onClick = onExploreNodes,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("onboarding_nodes_btn"),
                        border = BorderStroke(1.dp, SlateBorder),
                    ) {
                        Text("Cek Node", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionBar(
    onSend: () -> Unit,
    onReceive: () -> Unit,
    onContacts: () -> Unit,
    onSync: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickActionItem(
            icon = Icons.Rounded.ArrowUpward,
            label = "Kirim",
            tint = NemTeal,
            bgColor = NemTealDark,
            modifier = Modifier.weight(1f).testTag("quick_send_btn"),
            onClick = onSend,
        )
        QuickActionItem(
            icon = Icons.Rounded.ArrowDownward,
            label = "Terima",
            tint = NemCyan,
            bgColor = NemCyanDark,
            modifier = Modifier.weight(1f).testTag("quick_receive_btn"),
            onClick = onReceive,
        )
        QuickActionItem(
            icon = Icons.Rounded.Person,
            label = "Kontak",
            tint = NemGold,
            bgColor = NemGoldDark,
            modifier = Modifier.weight(1f).testTag("quick_contacts_btn"),
            onClick = onContacts,
        )
        QuickActionItem(
            icon = Icons.Rounded.Refresh,
            label = "Sinkron",
            tint = MaterialTheme.colorScheme.onSurface,
            bgColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.weight(1f).testTag("quick_sync_btn"),
            onClick = onSync,
        )
    }
}

@Composable
private fun QuickActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 76.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = bgColor,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AccountMetricsRow(
    vestedMicro: Long,
    importance: Double,
    harvestedBlocks: Long,
    remoteStatus: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        VaultCard(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Saldo Vested",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = NemAddressValidator.formatMicroXem(vestedMicro, maxDecimals = 2),
                    style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                    color = NemTeal,
                    maxLines = 1,
                )
                Text(
                    text = "XEM siap harvest",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        VaultCard(modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Importance & Blok",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = NemAddressValidator.formatImportance(importance),
                    style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                    color = NemGold,
                    maxLines = 1,
                )
                Text(
                    text = "$harvestedBlocks blok · $remoteStatus",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TransactionRowCard(
    tx: TransactionEntity,
    onOpenDetail: () -> Unit,
    onOpenExplorer: () -> Unit,
) {
    val isIncoming = tx.direction == "IN"
    val isPending = tx.txStatus.equals("PENDING", true) || tx.txStatus.equals("BROADCASTING", true)
    val isFailed = tx.txStatus.equals("FAILED", true)
    val accent = when {
        isFailed -> StatusError
        isPending -> NemGold
        isIncoming -> NemTeal
        else -> StatusError
    }
    val accentBg = when {
        isFailed -> StatusErrorDark
        isPending -> NemGoldDark
        isIncoming -> NemTealDark
        else -> StatusErrorDark
    }
    val displayParty = if (isIncoming) {
        tx.senderAddress.ifBlank { tx.counterparty }
    } else {
        tx.recipientAddress.ifBlank { tx.counterparty }
    }
    VaultCard(
        borderColor = when {
            isPending -> NemGold.copy(alpha = 0.55f)
            isFailed -> StatusError.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.outline
        },
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDetail)
            .testTag("tx_activity_row"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentBg,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isIncoming) {
                                Icons.AutoMirrored.Rounded.CallReceived
                            } else {
                                Icons.AutoMirrored.Rounded.CallMade
                            },
                            contentDescription = if (isIncoming) "Masuk" else "Keluar",
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isIncoming) "Diterima" else if (tx.direction == "SELF") "Transfer Diri" else "Terkirim",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        TxStatusBadge(txStatus = tx.txStatus)
                    }
                    Text(
                        text = "${if (isIncoming) "Dari" else "Ke"}: ${NemAddressValidator.shortenAddress(displayParty)} • ${if (tx.blockHeight > 0L) "Blok #${tx.blockHeight}" else "Belum masuk blok"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "TXID: ${tx.txHash.take(16)}… • ${NemAddressValidator.formatNemTimestamp(tx.nemTimestamp)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${if (isIncoming) "+" else "-"}${NemAddressValidator.formatMicroXem(tx.amountMicro, maxDecimals = 2)}",
                        style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                    Text(
                        text = "XEM",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        isPending -> "Sedang dikonfirmasi jaringan NEM (~1 mnt)"
                        isFailed -> "Ketuk untuk lihat alasan & coba lagi"
                        else -> "Tercatat permanen di blockchain"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPending) NemGold else if (isFailed) StatusError else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenExplorer)
                        .testTag("open_tx_in_explorer_btn"),
                    shape = RoundedCornerShape(10.dp),
                    color = NemCyanDark.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TravelExplore,
                            contentDescription = "Cek transaksi di menu Explorer",
                            tint = NemCyan,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Explorer",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = NemCyan,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyActivityCard(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    VaultCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = NemCyan,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.5f)),
            ) {
                Text(actionLabel, color = NemTeal)
            }
        }
    }
}

@Composable
private fun SwitchWalletSheetContent(
    wallets: List<WalletAccountEntity>,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAddNew: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Daftar Wallet (${wallets.size})",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(onClick = onAddNew) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Baru")
            }
        }

        if (wallets.isEmpty()) {
            Text(
                text = "Belum ada wallet tersimpan di perangkat ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            wallets.forEach { w ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(w.address) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (w.isActive) NemTealDark.copy(alpha = 0.65f) else SlateElevated,
                    border = BorderStroke(1.dp, if (w.isActive) NemTeal else SlateBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (w.isActive) Icons.Rounded.CheckCircle else Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = if (w.isActive) NemTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${w.label} · ${w.network}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = NemAddressValidator.shortenAddress(w.address),
                                style = MonoDataText,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = NemAddressValidator.formatMicroXem(w.balanceMicro, maxDecimals = 1, showUnit = true),
                            style = MaterialTheme.typography.labelSmall,
                            color = NemTeal,
                        )
                        IconButton(onClick = { onDelete(w.address) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus wallet ${w.label}",
                                tint = StatusError,
                            )
                        }
                    }
                }
            }
        }
    }
}
