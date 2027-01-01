package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemNetwork
import com.example.core.security.QrCodeGenerator
import com.example.core.security.SignedNemTransaction
import com.example.ui.XemUiState
import com.example.ui.components.ContactsSheetContent
import com.example.ui.components.LatencyPill
import com.example.ui.components.OfflineSigningCard
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.RecipientQrScannerSheetContent
import com.example.ui.components.RecipientScanMode
import com.example.ui.components.SectionHeader
import com.example.ui.components.SecurityBadge
import com.example.ui.components.SendAuthVerificationPanel
import com.example.ui.components.TxStatusBadge
import com.example.ui.components.VaultCard
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.StatusError
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferScreen(
    uiState: XemUiState,
    initialTab: Int,
    onSendXem: (recipient: String, amountMicro: Long, message: String, onDone: (Boolean, String, String) -> Unit) -> Unit,
    onSaveQuickPassword: (password: String, onDone: (Boolean, String) -> Unit) -> Unit = { _, cb ->
        cb(false, "Pengaturan password belum tersedia.")
    },
    onSignOffline: (
        recipient: String,
        amountMicro: Long,
        message: String,
        customNemTimestamp: Long?,
        deadlineSeconds: Long,
        onDone: (Result<SignedNemTransaction>) -> Unit,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onBroadcastSignedTx: (dataHex: String, signatureHex: String, onDone: (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    onFetchNetworkTime: (onDone: (Long?) -> Unit) -> Unit = { it(null) },
    onSaveContact: (id: Long, name: String, address: String, note: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onDeleteContact: (Long) -> Unit,
    onNavigateToNodes: () -> Unit,
    onNavigateToDashboardActivity: () -> Unit = {},
    onOpenTxInExplorer: (String) -> Unit = {},
    onNotify: (String) -> Unit,
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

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
                    title = "Kirim / Terima XEM",
                    subtitle = "Kirim, terima QR, tambah kontak & scan barcode aman",
                )
            }

            item {
                SegmentedTransferTabs(
                    selectedTab = selectedTab,
                    onSelect = { selectedTab = it },
                )
            }

            item {
                val node = uiState.activeNode
                val isOnline = node?.online == true
                VaultCard(
                    borderColor = when {
                        !isOnline -> StatusError.copy(alpha = 0.55f)
                        node.isTls -> NemTeal.copy(alpha = 0.55f)
                        else -> NemGold.copy(alpha = 0.55f)
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onNavigateToNodes),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            OnlineStatusBadge(
                                online = isOnline,
                                latencyMs = node?.latencyMs ?: 0L,
                            )
                            SecurityBadge(isTls = node?.isTls ?: false)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (isOnline && node?.isTls == true) NemTeal else NemGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Node: ${node?.name ?: "Belum dipilih"} • ${if (isOnline && node?.isTls == true) "Aman TLS/HTTPS" else if (isOnline) "HTTP (disarankan ganti HTTPS)" else "Sedang offline, ketuk untuk ganti node"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isOnline && node?.isTls == true) MaterialTheme.colorScheme.onSurfaceVariant else NemGold,
                            )
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                item {
                    SendAndAnnounceSection(
                        uiState = uiState,
                        onSaveContact = onSaveContact,
                        onDeleteContact = onDeleteContact,
                        onSendXem = onSendXem,
                        onSaveQuickPassword = onSaveQuickPassword,
                        onSignOffline = onSignOffline,
                        onBroadcastSignedTx = onBroadcastSignedTx,
                        onFetchNetworkTime = onFetchNetworkTime,
                        onNavigateToDashboardActivity = onNavigateToDashboardActivity,
                        onOpenTxInExplorer = onOpenTxInExplorer,
                        onNotify = onNotify,
                    )
                }
            } else {
                item {
                    ReceiveQrSection(
                        uiState = uiState,
                        onNotify = onNotify,
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SegmentedTransferTabs(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            listOf(0 to "Kirim", 1 to "Terima").forEach { (idx, title) ->
                val active = selectedTab == idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(idx) }
                        .testTag(if (idx == 0) "tab_send" else "tab_receive"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SendAndAnnounceSection(
    uiState: XemUiState,
    onSaveContact: (id: Long, name: String, address: String, note: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onDeleteContact: (Long) -> Unit,
    onSendXem: (recipient: String, amountMicro: Long, message: String, onDone: (Boolean, String, String) -> Unit) -> Unit,
    onSaveQuickPassword: (password: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onSignOffline: (
        recipient: String,
        amountMicro: Long,
        message: String,
        customNemTimestamp: Long?,
        deadlineSeconds: Long,
        onDone: (Result<SignedNemTransaction>) -> Unit,
    ) -> Unit,
    onBroadcastSignedTx: (dataHex: String, signatureHex: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onFetchNetworkTime: (onDone: (Long?) -> Unit) -> Unit,
    onNavigateToDashboardActivity: () -> Unit,
    onOpenTxInExplorer: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val prefs = uiState.preferences
    val activeWallet = uiState.activeWallet
    var recipient by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var pendingOfflineBroadcast by remember {
        mutableStateOf<Triple<String, String, (Boolean, String) -> Unit>?>(null)
    }
    var lastSentHash by remember { mutableStateOf("") }
    var lastSentMessage by remember { mutableStateOf("") }
    var lastSentSuccess by remember { mutableStateOf(false) }
    var showContactsSheet by remember { mutableStateOf(false) }
    var contactsStartAddMode by remember { mutableStateOf(false) }
    var contactsPrefillAddr by remember { mutableStateOf("") }
    var contactsPrefillName by remember { mutableStateOf("") }
    var showQrScannerSheet by remember { mutableStateOf(false) }
    var qrScanInitialMode by remember { mutableStateOf(RecipientScanMode.SEND) }

    val expectedNet = if (prefs.selectedNetwork == "TESTNET") {
        NemNetwork.TESTNET
    } else {
        NemNetwork.MAINNET
    }
    val addrValid = recipient.isBlank() || NemAddressValidator.isValidAddress(recipient, expectedNet)
    val normalizedRecipient = remember(recipient) { NemAddressValidator.normalizeAddress(recipient) }
    val matchingContact = remember(uiState.contacts, normalizedRecipient) {
        uiState.contacts.firstOrNull { it.address == normalizedRecipient }
    }
    val amountMicro = NemAddressValidator.parseXemToMicro(amountStr) ?: 0L
    val nisFeeMicro = if (amountMicro > 0L) NemAddressValidator.calculateNis1FeeMicro(amountMicro, message) else 0L
    val totalMicro = amountMicro + nisFeeMicro
    val walletHasKey = activeWallet?.hasEncryptedKey == true
    val availableMicro = activeWallet?.balanceMicro ?: 0L
    val hasEnoughBalance = activeWallet != null && (totalMicro <= availableMicro)

    val readyToSend = recipient.isNotBlank() &&
        addrValid &&
        amountMicro > 0L &&
        activeWallet != null &&
        walletHasKey &&
        hasEnoughBalance

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (lastSentMessage.isNotBlank()) {
            VaultCard(
                borderColor = if (lastSentSuccess) NemTeal.copy(alpha = 0.65f) else StatusError.copy(alpha = 0.65f),
                containerColor = if (lastSentSuccess) NemTealDark.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = if (lastSentSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (lastSentSuccess) NemTeal else StatusError,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (lastSentSuccess) "Transaksi Tercatat di Aktivitas On-Chain" else "Pengiriman Belum Berhasil",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = lastSentMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (lastSentSuccess) {
                            TxStatusBadge(txStatus = "PENDING")
                        }
                    }
                    if (lastSentSuccess) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onNavigateToDashboardActivity,
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("post_send_view_activity_btn"),
                                border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.6f)),
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp), tint = NemTeal)
                                Spacer(Modifier.width(6.dp))
                                Text("Aktivitas", color = NemTeal)
                            }
                            if (lastSentHash.isNotBlank()) {
                                Button(
                                    onClick = { onOpenTxInExplorer(lastSentHash) },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("post_send_open_explorer_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NemTeal,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Explorer")
                                }
                            }
                        }
                    }
                }
            }
        }

        VaultCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Verifikasi & Hitung Biaya Transfer",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                OutlinedTextField(
                    value = recipient,
                    onValueChange = { recipient = it },
                    label = { Text("Alamat Tujuan (${expectedNet.label})") },
                    placeholder = { Text(if (expectedNet == NemNetwork.MAINNET) "N… atau pilih dari kontak" else "T… atau pilih dari kontak") },
                    isError = recipient.isNotBlank() && !addrValid,
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    qrScanInitialMode = RecipientScanMode.SEND
                                    showQrScannerSheet = true
                                },
                                modifier = Modifier.testTag("scan_recipient_qr_icon_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = "Scan barcode alamat tujuan",
                                    tint = NemTeal,
                                )
                            }
                            IconButton(
                                onClick = {
                                    contactsStartAddMode = false
                                    contactsPrefillAddr = ""
                                    contactsPrefillName = ""
                                    showContactsSheet = true
                                },
                                modifier = Modifier.testTag("open_recipient_contacts_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Contacts,
                                    contentDescription = "Pilih dari kontak wallet",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    },
                    supportingText = {
                        when {
                            recipient.isNotBlank() && !addrValid ->
                                Text("Format alamat ${expectedNet.label} tidak valid (40 karakter Base32).")
                            matchingContact != null ->
                                Text("Kontak: ${matchingContact.name}", color = MaterialTheme.colorScheme.primary)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("send_recipient_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            contactsStartAddMode = false
                            contactsPrefillAddr = ""
                            contactsPrefillName = ""
                            showContactsSheet = true
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("pick_contact_btn"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kontak (${uiState.contacts.size})")
                    }
                    OutlinedButton(
                        onClick = {
                            contactsStartAddMode = true
                            contactsPrefillAddr = if (recipient.isNotBlank() && addrValid) normalizedRecipient else ""
                            contactsPrefillName = ""
                            showContactsSheet = true
                        },
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("add_new_contact_from_send_btn"),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Kontak")
                    }
                }

                OutlinedButton(
                    onClick = {
                        qrScanInitialMode = RecipientScanMode.SEND
                        showQrScannerSheet = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("scan_barcode_send_or_contact_btn"),
                    border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.65f)),
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = NemTeal, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kirim / Tambah Kontak via Scan Barcode", color = NemTeal)
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Jumlah XEM") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("send_amount_input"),
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = { if (it.toByteArray(Charsets.UTF_8).size <= 1024) message = it },
                    label = { Text("Pesan Transaksi (Opsional)") },
                    placeholder = { Text("Memo atau referensi transfer") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("send_message_input"),
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FeeRow("Nominal Penerima", NemAddressValidator.formatMicroXem(amountMicro, 4, true), MaterialTheme.colorScheme.onSurface)
                        FeeRow("Biaya Jaringan NIS1", NemAddressValidator.formatMicroXem(nisFeeMicro, 4, true), NemCyan)
                        FeeRow("Fee Layanan Aplikasi", "Gratis (0 XEM)", MaterialTheme.colorScheme.primary)
                        FeeRow("Total Debet", NemAddressValidator.formatMicroXem(totalMicro, 4, true), MaterialTheme.colorScheme.primary)
                        FeeRow(
                            "Panjang Payload Pesan",
                            "${message.toByteArray(Charsets.UTF_8).size} / 1024 byte",
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (activeWallet != null) {
                    Text(
                        text = "Saldo tersedia: ${NemAddressValidator.formatMicroXem(availableMicro, 6, true)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (amountMicro > 0L && !hasEnoughBalance) StatusError else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (activeWallet == null) {
                    Text(
                        text = "Tambahkan atau pilih wallet terlebih dahulu untuk mengirim XEM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NemGold,
                    )
                } else if (!walletHasKey) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = NemGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Wallet ini mode pantau (watch-only). Impor private key atau recovery phrase agar bisa mengirim XEM langsung.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NemGold,
                        )
                    }
                } else if (amountMicro > 0L && !hasEnoughBalance) {
                    Text(
                        text = "Saldo tidak cukup untuk jumlah dan biaya jaringan NIS1.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError,
                    )
                }

                Button(
                    onClick = { showConfirmSheet = true },
                    enabled = readyToSend && !uiState.isBroadcasting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("send_tx_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (uiState.isBroadcasting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Kirim XEM")
                    }
                }
            }
        }

        OfflineSigningCard(
            expectedNet = expectedNet,
            recipientNormalized = normalizedRecipient,
            recipientValid = addrValid,
            amountMicro = amountMicro,
            feeMicro = nisFeeMicro,
            plainMessage = message,
            walletHasKey = walletHasKey,
            hasActiveWallet = activeWallet != null,
            isBroadcasting = uiState.isBroadcasting,
            onSignOffline = onSignOffline,
            onBroadcastSignedTx = { dataHex, sigHex, onDone ->
                pendingOfflineBroadcast = Triple(dataHex, sigHex, onDone)
            },
            onFetchNetworkTime = onFetchNetworkTime,
            onNotify = onNotify,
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
                prefillAddress = contactsPrefillAddr,
                prefillName = contactsPrefillName,
                startInAddMode = contactsStartAddMode,
                onSaveContact = onSaveContact,
                onDeleteContact = onDeleteContact,
                onPickContact = { contact ->
                    recipient = contact.address
                    showContactsSheet = false
                    onNotify("Penerima diisi: ${contact.name}")
                },
                onScanForContact = {
                    showContactsSheet = false
                    qrScanInitialMode = RecipientScanMode.ADD_CONTACT
                    showQrScannerSheet = true
                },
                onNotify = onNotify,
            )
        }
    }

    if (showQrScannerSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQrScannerSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            RecipientQrScannerSheetContent(
                initialMode = qrScanInitialMode,
                onAddressForSend = { scannedAddr, scannedAmountMicro, scannedMessage, scannedLabel ->
                    recipient = scannedAddr
                    if (scannedAmountMicro > 0L) {
                        amountStr = NemAddressValidator.formatMicroXem(scannedAmountMicro, 6, false).replace(",", "")
                    }
                    if (scannedMessage.isNotBlank()) {
                        message = scannedMessage
                    }
                    showQrScannerSheet = false
                    val note = if (!scannedLabel.isNullOrBlank()) " ($scannedLabel)" else ""
                    onNotify("Alamat penerima$note diisi dari barcode")
                },
                onAddressForContact = { scannedAddr, scannedLabel ->
                    showQrScannerSheet = false
                    contactsPrefillAddr = scannedAddr
                    contactsPrefillName = scannedLabel.orEmpty()
                    contactsStartAddMode = true
                    showContactsSheet = true
                    onNotify("Alamat berhasil dipindai — lengkapi nama & simpan kontak")
                },
                onClose = { showQrScannerSheet = false },
            )
        }
    }

    if (showConfirmSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showConfirmSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Konfirmasi & Keamanan Kirim",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FeeRow(
                            "Penerima",
                            matchingContact?.name ?: NemAddressValidator.shortenAddress(normalizedRecipient),
                            MaterialTheme.colorScheme.onSurface,
                        )
                        FeeRow("Nominal", NemAddressValidator.formatMicroXem(amountMicro, 6, true), MaterialTheme.colorScheme.onSurface)
                        FeeRow("Biaya Jaringan NIS1", NemAddressValidator.formatMicroXem(nisFeeMicro, 6, true), NemCyan)
                        FeeRow("Fee Layanan Aplikasi", "Gratis (0 XEM)", MaterialTheme.colorScheme.primary)
                        FeeRow("Total Debet", NemAddressValidator.formatMicroXem(totalMicro, 6, true), MaterialTheme.colorScheme.primary)
                        if (message.isNotBlank()) {
                            FeeRow("Pesan", message.take(28), MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FeeRow("Node Tujuan", uiState.activeNode?.name ?: "—", MaterialTheme.colorScheme.primary)
                        FeeRow(
                            "Protokol",
                            if (uiState.activeNode?.isTls == true) "HTTPS (TLS)" else "HTTP (Non-TLS)",
                            if (uiState.activeNode?.isTls == true) NemTeal else NemGold,
                        )
                    }
                }
                Text(
                    text = "Kunci pribadi Anda tetap terenkripsi di HP. Setelah diverifikasi, transaksi langsung tercatat di Aktivitas On-Chain & dapat dilacak di Explorer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SendAuthVerificationPanel(
                    prefs = prefs,
                    isBusy = uiState.isBroadcasting,
                    onVerified = {
                        showConfirmSheet = false
                        onSendXem(normalizedRecipient, amountMicro, message) { ok, msg, txHash ->
                            lastSentSuccess = ok
                            lastSentMessage = msg
                            lastSentHash = txHash
                            if (ok) {
                                recipient = ""
                                amountStr = ""
                                message = ""
                            }
                        }
                    },
                    onCancel = { showConfirmSheet = false },
                    onSaveQuickPassword = onSaveQuickPassword,
                )
            }
        }
    }

    val pendingBroadcast = pendingOfflineBroadcast
    if (pendingBroadcast != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { pendingOfflineBroadcast = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Verifikasi Siaran Transaksi Offline",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Pilih sidik jari atau password HP Anda sebelum menyiarkan transaksi bertanda tangan ke jaringan NEM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SendAuthVerificationPanel(
                    prefs = prefs,
                    isBusy = uiState.isBroadcasting,
                    actionTitle = "Verifikasi Wajib Sebelum Siarkan",
                    confirmLabel = "Verifikasi & Siarkan",
                    onVerified = {
                        val (dHex, sHex, callback) = pendingBroadcast
                        pendingOfflineBroadcast = null
                        onBroadcastSignedTx(dHex, sHex, callback)
                    },
                    onCancel = { pendingOfflineBroadcast = null },
                    onSaveQuickPassword = onSaveQuickPassword,
                )
            }
        }
    }
}

@Composable
private fun FeeRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoDataText,
            color = valueColor,
        )
    }
}

@Composable
private fun ReceiveQrSection(
    uiState: XemUiState,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val activeAddress = uiState.activeWallet?.address.orEmpty()
    var requestAmountStr by remember { mutableStateOf("") }
    var requestMemo by remember { mutableStateOf("") }
    val amountMicro = NemAddressValidator.parseXemToMicro(requestAmountStr) ?: 0L

    var qrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val qrPayload = remember(activeAddress, amountMicro, requestMemo) {
        if (activeAddress.isBlank()) ""
        else QrCodeGenerator.buildNemInvoicePayload(activeAddress, amountMicro, requestMemo)
    }

    LaunchedEffect(qrPayload) {
        qrBitmap = if (qrPayload.isNotBlank()) QrCodeGenerator.generateQrBitmap(qrPayload, 512) else null
    }

    if (activeAddress.isBlank()) {
        VaultCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = NemCyan, modifier = Modifier.size(40.dp))
                Text(
                    text = "Tambahkan Wallet untuk Membuat QR",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Setelah alamat NEM ditambahkan di tab Beranda, kode QR penerima standar NanoWallet otomatis dibuat di sini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    VaultCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = uiState.activeWallet?.label ?: "Wallet NEM",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(3.dp, NemTeal),
                modifier = Modifier.size(220.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                    val bmp = qrBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Kode QR alamat NEM $activeAddress",
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        CircularProgressIndicator(color = NemTeal)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = NemAddressValidator.formatAddress(activeAddress),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(12.dp),
                )
            }

            OutlinedTextField(
                value = requestAmountStr,
                onValueChange = { requestAmountStr = it },
                label = { Text("Nominal Permintaan XEM (Opsional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = requestMemo,
                onValueChange = { if (it.length <= 100) requestMemo = it },
                label = { Text("Memo Permintaan (Opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        copyToClipboard(context, "Alamat NEM", activeAddress)
                        onNotify("Alamat NEM disalin ke clipboard")
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("copy_receive_addr_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Alamat")
                }
                OutlinedButton(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, activeAddress)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Bagikan Alamat NEM"))
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Bagikan alamat", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
