package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.PostQuantumBackupBundle
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.AuditSeverity
import com.example.core.security.NemAddressValidator
import com.example.core.security.SecurityCheckItem
import com.example.ui.XemUiState
import com.example.ui.components.ExposedKeyHygieneSheetContent
import com.example.ui.components.InfoTag
import com.example.ui.components.PostQuantumBackupSheetContent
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
import com.example.ui.theme.StatusErrorDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityAuditScreen(
    uiState: XemUiState,
    isAutoGate: Boolean = false,
    onBack: () -> Unit,
    onRunAudit: () -> Unit,
    onPreparePqBackup: (address: String, onResult: (Result<PostQuantumBackupBundle>) -> Unit) -> Unit,
    onConfirmPqBackup: (address: String, pqFingerprint: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onConvertToWatchOnly: (address: String, onDone: (Boolean, String) -> Unit) -> Unit,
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
    val strings = LocalAppStrings.current
    val report = uiState.auditReport
    var showBackupSheet by remember { mutableStateOf(false) }
    var showHygieneSheet by remember { mutableStateOf(false) }
    var showAddPqWalletSheet by remember { mutableStateOf(false) }

    val exposedWallets = remember(uiState.wallets) {
        uiState.wallets.filter { !it.publicKey.isNullOrBlank() && it.hasEncryptedKey }
    }
    val unbackedWallets = remember(uiState.wallets) {
        uiState.wallets.filter { it.hasEncryptedKey && (!it.hasMnemonicBackup || !it.pqProtected) }
    }

    LaunchedEffect(Unit) {
        if (!uiState.isAuditing) {
            onRunAudit()
        }
    }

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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("audit_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                    Text(
                        text = strings.securityAudit,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                if (isAutoGate) {
                    InfoTag("Otomatis", NemCyanDark, NemCyan)
                }
            }
        }

        if (isAutoGate) {
            item {
                Button(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("audit_continue_to_wallet_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
                ) {
                    Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Lanjut ke Wallet")
                }
            }
        }

        // Score overview card
        item {
            val score = report?.score ?: 0
            val scoreColor = when {
                score >= 85 -> NemTeal
                score >= 65 -> NemGold
                else -> StatusError
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Skor Ketahanan Wallet",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (uiState.isAuditing) "Menguji…" else "$score / 100",
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                color = scoreColor,
                            )
                        }
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = scoreColor, modifier = Modifier.size(44.dp))
                    }

                    LinearProgressIndicator(
                        progress = { (score / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = scoreColor,
                        trackColor = SlateBorder,
                    )

                    if (report != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            InfoTag("${report.passCount} Lolos", NemTealDark, NemTeal)
                            InfoTag("${report.warnCount} Peringatan", NemGoldDark, NemGold)
                            InfoTag("${report.failCount} Gagal", StatusErrorDark, StatusError)
                        }
                        Text(
                            text = "Terakhir diuji: ${NemAddressValidator.formatUnixMs(report.testedAtMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Button(
                        onClick = onRunAudit,
                        enabled = !uiState.isAuditing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("run_deep_audit_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
                    ) {
                        if (uiState.isAuditing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianBackground)
                            Spacer(Modifier.width(8.dp))
                            Text("Menjalankan Uji Kriptografi…")
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Jalankan Ulang Tes Keamanan Mendalam")
                        }
                    }
                }
            }
        }

        // Honest Post-Quantum advisory
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NemCyanDark.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Catatan Keamanan Kuantum: Brankas lokal, cadangan frasa, dan API key exchange menggunakan pertahanan pasca-kuantum CRYSTALS-Kyber-1024 + Dilithium-3 + SHA3-512 + AES-256-GCM. Di blockchain NEM NIS1 sendiri, tanda tangan on-chain masih menggunakan Ed25519; menjaga alamat penerima tetap baru membantu menyembunyikan kunci publik.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NemCyan,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        if (report != null) {
            items(report.checks, key = { it.id }) { check ->
                val actionLabel: String?
                val onAction: (() -> Unit)?
                when {
                    check.id == "quantum_address_exposure" && check.severity == AuditSeverity.WARN -> {
                        actionLabel = "Perbaiki Higiene Alamat"
                        onAction = { showHygieneSheet = true }
                    }
                    check.id == "pq_wallet_backup" && check.severity == AuditSeverity.WARN -> {
                        actionLabel = "Cadangkan & Segel PQ"
                        onAction = { showBackupSheet = true }
                    }
                    else -> {
                        actionLabel = null
                        onAction = null
                    }
                }
                AuditCheckCard(
                    check = check,
                    actionLabel = actionLabel,
                    onAction = onAction,
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showBackupSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBackupSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            PostQuantumBackupSheetContent(
                walletsNeedingBackup = unbackedWallets,
                onPrepareBackup = onPreparePqBackup,
                onConfirmBackup = onConfirmPqBackup,
                onNotify = onNotify,
                onClose = { showBackupSheet = false },
            )
        }
    }

    if (showHygieneSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHygieneSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ExposedKeyHygieneSheetContent(
                exposedWallets = exposedWallets,
                onCreateFreshPqWallet = {
                    showHygieneSheet = false
                    showAddPqWalletSheet = true
                },
                onConvertToWatchOnly = onConvertToWatchOnly,
                onClose = { showHygieneSheet = false },
            )
        }
    }

    if (showAddPqWalletSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAddPqWalletSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            AddWalletSheetContent(
                onCancel = { showAddPqWalletSheet = false },
                onSubmit = { label, addr, privHex, pqProtected, hasMnemonic, pqFp, idx, setError ->
                    onAddWalletWithSecurity(label, addr, privHex, pqProtected, hasMnemonic, pqFp, idx) { ok, msg ->
                        if (ok) showAddPqWalletSheet = false else setError(msg)
                    }
                },
                onNotify = onNotify,
            )
        }
    }
}

@Composable
private fun AuditCheckCard(
    check: SecurityCheckItem,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val (accent, bg, icon) = when (check.severity) {
        AuditSeverity.PASS -> Triple(NemTeal, NemTealDark, Icons.Rounded.CheckCircle)
        AuditSeverity.WARN -> Triple(NemGold, NemGoldDark, Icons.Rounded.WarningAmber)
        AuditSeverity.FAIL -> Triple(StatusError, StatusErrorDark, Icons.Rounded.ErrorOutline)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = check.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    InfoTag(check.category, bg, accent)
                }
                Text(
                    text = check.summary,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = accent,
                )
                Text(
                    text = check.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onAction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("audit_fix_${check.id}_btn"),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(actionLabel, color = accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

