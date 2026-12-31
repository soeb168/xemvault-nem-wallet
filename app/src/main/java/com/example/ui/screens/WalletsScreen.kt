package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.data.WalletAccountEntity
import com.example.core.i18n.WorldCatalog
import com.example.core.security.NemAddressValidator
import com.example.ui.XemUiState
import com.example.ui.components.InfoTag
import com.example.ui.components.VaultCard
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemTeal
import com.example.ui.theme.StatusError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletsScreen(
    uiState: XemUiState,
    onBack: () -> Unit,
    onSwitchWallet: (String) -> Unit,
    onRenameWallet: (address: String, newLabel: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onDeleteWallet: (String) -> Unit,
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
    onNotify: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showAddWalletSheet by remember { mutableStateOf(false) }
    var walletToRename by remember { mutableStateOf<WalletAccountEntity?>(null) }
    var walletToDelete by remember { mutableStateOf<WalletAccountEntity?>(null) }

    val totalBalanceMicro = remember(uiState.wallets) {
        uiState.wallets.sumOf { it.balanceMicro }
    }
    val currencyCode = uiState.preferences.fiatCurrencyCode
    val unitPrice = uiState.activeXemUnitPriceInSelectedCurrency

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("wallets_back_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                        }
                        Text(
                            text = "Menu Wallet",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Button(
                        onClick = { showAddWalletSheet = true },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("wallets_add_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah")
                    }
                }
            }

            item {
                VaultCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Total Saldo Semua Wallet (${uiState.wallets.size})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = NemAddressValidator.formatMicroXem(totalBalanceMicro, maxDecimals = 4, showUnit = true),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (unitPrice > 0.0) {
                            val totalFiat = (totalBalanceMicro / 1_000_000.0) * unitPrice
                            Text(
                                text = "≈ ${WorldCatalog.formatFiatAmount(totalFiat, currencyCode)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (uiState.wallets.isEmpty()) {
                item {
                    VaultCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                text = "Belum ada wallet terdaftar",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Buat wallet baru tahan kuantum atau transfer wallet dari PC ke HP (.wlt / QR — BETA).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { showAddWalletSheet = true },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Buat / Tambah Wallet")
                            }
                        }
                    }
                }
            } else {
                items(uiState.wallets, key = { it.address }) { wallet ->
                    WalletManageCard(
                        wallet = wallet,
                        currencyCode = currencyCode,
                        unitPrice = unitPrice,
                        onSelect = {
                            if (!wallet.isActive) onSwitchWallet(wallet.address)
                        },
                        onRenameClick = { walletToRename = wallet },
                        onCopyAddress = {
                            copyToClipboard(context, "Alamat ${wallet.label}", wallet.address)
                            onNotify("Alamat \"${wallet.label}\" disalin")
                        },
                        onDeleteClick = { walletToDelete = wallet },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddWalletSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddWalletSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            AddWalletSheetContent(
                onCancel = { showAddWalletSheet = false },
                onSubmit = { label, addr, privHex, pqProtected, hasMnemonic, pqFp, idx, setError ->
                    onAddWalletWithSecurity(label, addr, privHex, pqProtected, hasMnemonic, pqFp, idx) { ok, msg ->
                        if (ok) showAddWalletSheet = false else setError(msg)
                    }
                },
                onNotify = onNotify,
            )
        }
    }

    walletToRename?.let { target ->
        RenameWalletDialog(
            currentName = target.label,
            onDismiss = { walletToRename = null },
            onSave = { newName, setError ->
                onRenameWallet(target.address, newName) { ok, msg ->
                    if (ok) walletToRename = null else setError(msg)
                }
            },
        )
    }

    walletToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { walletToDelete = null },
            title = { Text("Hapus Wallet?") },
            text = {
                Text("Wallet \"${target.label}\" (${NemAddressValidator.shortenAddress(target.address)}) akan dihapus dari perangkat ini. Pastikan Anda sudah menyimpan frasa kata atau kunci pribadi cadangan.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteWallet(target.address)
                        walletToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_wallet_btn"),
                ) {
                    Text("Hapus", color = StatusError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { walletToDelete = null }) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun WalletManageCard(
    wallet: WalletAccountEntity,
    currencyCode: String,
    unitPrice: Double,
    onSelect: () -> Unit,
    onRenameClick: () -> Unit,
    onCopyAddress: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val fiatVal = (wallet.balanceMicro / 1_000_000.0) * unitPrice
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (wallet.isActive) 1.5.dp else 1.dp,
            if (wallet.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    Icon(
                        imageVector = if (wallet.hasEncryptedKey) Icons.Rounded.Key else Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = if (wallet.hasEncryptedKey) NemTeal else NemCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = wallet.label,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (wallet.isActive) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Wallet aktif",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRenameClick,
                        modifier = Modifier.testTag("edit_wallet_name_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit nama wallet ${wallet.label}",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_wallet_item_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus wallet ${wallet.label}",
                            tint = StatusError,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoTag(
                    text = wallet.network,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                InfoTag(
                    text = when {
                        wallet.pqProtected -> "PQ Shield"
                        wallet.hasEncryptedKey -> "Keystore AES-256"
                        else -> "Watch-Only"
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                )
                if (wallet.hasEncryptedKey && (!wallet.pqProtected || !wallet.hasMnemonicBackup)) {
                    InfoTag(
                        text = "Perlu Backup PQ",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                if (wallet.isActive) {
                    InfoTag(
                        text = "AKTIF",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = NemAddressValidator.formatAddress(wallet.address),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onCopyAddress) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Salin alamat wallet",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = NemAddressValidator.formatMicroXem(wallet.balanceMicro, maxDecimals = 4, showUnit = true),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (unitPrice > 0.0) {
                        Text(
                            text = "≈ ${WorldCatalog.formatFiatAmount(fiatVal, currencyCode)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (!wallet.isActive) {
                    OutlinedButton(
                        onClick = onSelect,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Pakai Wallet")
                    }
                } else {
                    TextButton(
                        onClick = onRenameClick,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Edit Nama")
                    }
                }
            }
        }
    }
}

@Composable
fun RenameWalletDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (newName: String, setError: (String) -> Unit) -> Unit,
) {
    var name by remember(currentName) { mutableStateOf(currentName) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Nama Wallet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Nama Wallet") },
                    placeholder = { Text("Misal: Tabungan XEM Utama") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_wallet_input"),
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        errorMsg = "Nama wallet tidak boleh kosong."
                    } else {
                        onSave(trimmed) { err -> errorMsg = err }
                    }
                },
                modifier = Modifier.testTag("save_rename_wallet_btn"),
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}
