package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddModerator
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.data.PostQuantumBackupBundle
import com.example.core.data.WalletAccountEntity
import com.example.core.security.NemAddressValidator
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemCyanDark
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.StatusError

@Composable
fun PostQuantumBackupSheetContent(
    walletsNeedingBackup: List<WalletAccountEntity>,
    onPrepareBackup: (address: String, onResult: (Result<PostQuantumBackupBundle>) -> Unit) -> Unit,
    onConfirmBackup: (address: String, pqFingerprint: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var selectedAddress by remember(walletsNeedingBackup) {
        mutableStateOf(walletsNeedingBackup.firstOrNull()?.address)
    }
    var bundle by remember(selectedAddress) { mutableStateOf<PostQuantumBackupBundle?>(null) }
    var isGenerating by remember { mutableStateOf(false) }
    var showPrivateKey by remember { mutableStateOf(false) }
    var acknowledged by remember(selectedAddress) { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = NemCyan, modifier = Modifier.size(24.dp))
            Text(
                text = "Cadangkan Wallet Pasca-Kuantum",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (walletsNeedingBackup.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NemTealDark.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NemTeal)
                    Text(
                        text = "Semua wallet Anda sudah terlindungi Perisai Pasca-Kuantum (ML-KEM-1024 + ML-DSA-65) dan sudah dikonfirmasi cadangannya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NemTeal,
                    )
                }
            }
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
            ) {
                Text("Selesai")
            }
            return@Column
        }

        Text(
            text = "Wallet impor lama (seperti dari Scan QR PC) belum memiliki segel ML-KEM-1024 + ML-DSA-65 dan konfirmasi cadangan offline. Buat segel pasca-kuantum nyata & simpan cadangan Anda di tempat aman:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        walletsNeedingBackup.forEach { w ->
            val isSelected = w.address == selectedAddress
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        selectedAddress = w.address
                        bundle = null
                        acknowledged = false
                        showPrivateKey = false
                        errorMsg = null
                    },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) NemCyanDark.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (isSelected) NemCyan else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = w.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = NemAddressValidator.shortenAddress(w.address),
                            style = MonoDataText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    InfoTag(
                        text = if (w.pqProtected) "Belum Backup" else "Perlu Segel PQ",
                        containerColor = NemGoldDark,
                        contentColor = NemGold,
                    )
                }
            }
        }

        if (bundle == null) {
            Button(
                onClick = {
                    val target = selectedAddress ?: return@Button
                    isGenerating = true
                    errorMsg = null
                    onPrepareBackup(target) { res ->
                        isGenerating = false
                        res.fold(
                            onSuccess = { bundle = it },
                            onFailure = { err -> errorMsg = err.message ?: "Gagal membuat segel pasca-kuantum." },
                        )
                    }
                },
                enabled = !isGenerating && selectedAddress != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 50.dp)
                    .testTag("generate_pq_backup_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = NemCyan, contentColor = ObsidianBackground),
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianBackground)
                    Spacer(Modifier.width(8.dp))
                    Text("Menghasilkan Kunci Kyber-1024 & Dilithium-3…")
                } else {
                    Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Buat Cadangan & Segel Pasca-Kuantum")
                }
            }
        } else {
            val activeBundle = bundle!!
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NemCyanDark.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Sidik Jari PQ: ${activeBundle.pqFingerprint}",
                        style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                        color = NemCyan,
                    )
                    Text(
                        text = "Envelope terenkripsi FIPS 203 ML-KEM-1024 + FIPS 204 ML-DSA-65 + AES-256-GCM berhasil dibuat:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Segel PQ ${activeBundle.label}", activeBundle.sealedEnvelope, sensitive = true)
                            onNotify("Envelope terenkripsi PQ disalin — simpan offline!")
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NemCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salin Segel Terenkripsi PQ", color = NemCyan)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = NemGoldDark.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, NemGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = NemGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Salinan Pemulihan Offline (Private Key Hex)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = NemGold,
                        )
                    }
                    OutlinedTextField(
                        value = activeBundle.privateKeyHex,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Private Key Hex (Catat Offline)") },
                        visualTransformation = if (showPrivateKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPrivateKey = !showPrivateKey }) {
                                Icon(
                                    imageVector = if (showPrivateKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Tampilkan atau sembunyikan private key",
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Private Key ${activeBundle.label}", activeBundle.privateKeyHex, sensitive = true)
                            onNotify("Private key disalin — tulis di kertas offline lalu bersihkan clipboard!")
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        border = BorderStroke(1.dp, NemGold.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salin Private Key untuk Cadangan", color = NemGold)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { acknowledged = !acknowledged },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = acknowledged,
                    onCheckedChange = { acknowledged = it },
                    modifier = Modifier.testTag("pq_backup_ack_checkbox"),
                )
                Text(
                    text = "Saya sudah mencatat cadangan wallet & segel pasca-kuantum ini secara offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Button(
                onClick = {
                    onConfirmBackup(activeBundle.address, activeBundle.pqFingerprint) { ok, msg ->
                        if (ok) {
                            bundle = null
                            acknowledged = false
                            showPrivateKey = false
                            val remaining = walletsNeedingBackup.filter { it.address != activeBundle.address }
                            if (remaining.isEmpty()) onClose() else selectedAddress = remaining.first().address
                        } else {
                            errorMsg = msg
                        }
                    }
                },
                enabled = acknowledged,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("confirm_pq_backup_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Konfirmasi Cadangan & Aktifkan Perisai PQ")
            }
        }

        if (errorMsg != null) {
            Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
        }

        TextButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        ) {
            Text("Tutup")
        }
    }
}

@Composable
fun ExposedKeyHygieneSheetContent(
    exposedWallets: List<WalletAccountEntity>,
    onCreateFreshPqWallet: () -> Unit,
    onConvertToWatchOnly: (address: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onClose: () -> Unit,
) {
    var pendingWatchOnly by remember { mutableStateOf<WalletAccountEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = NemGold, modifier = Modifier.size(24.dp))
            Text(
                text = "Perbaiki Higiene Alamat Kuantum",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Text(
            text = "Di blockchain NEM NIS1, setiap alamat yang pernah mengirim transaksi keluar otomatis menampilkan kunci publik Ed25519 di blockchain secara permanen. Tanda kuning bukan bug aplikasi, melainkan pengingat jujur agar saldo jangka panjang disimpan di alamat baru yang belum pernah mengirim transaksi keluar.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = onCreateFreshPqWallet,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .testTag("hygiene_create_fresh_pq_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            Icon(Icons.Rounded.AddModerator, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Buat Alamat Baru 24-Kata Pasca-Kuantum")
        }

        if (exposedWallets.isNotEmpty()) {
            Text(
                text = "Wallet dengan kunci publik terbuka (${exposedWallets.size}):",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = NemGold,
            )
            exposedWallets.forEach { w ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, NemGold.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = w.label,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = NemAddressValidator.formatAddress(w.address),
                            style = MonoDataText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { pendingWatchOnly = w },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                            border = BorderStroke(1.dp, NemGold.copy(alpha = 0.55f)),
                        ) {
                            Text("Ubah ke Pantau Saja (Hapus Kunci Lokal)", color = NemGold)
                        }
                    }
                }
            }
        }

        TextButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
        ) {
            Text("Tutup")
        }
    }

    pendingWatchOnly?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingWatchOnly = null },
            title = { Text("Ubah ke Pantau Saja?") },
            text = {
                Text(
                    "Pastikan Anda sudah memindahkan saldo ke alamat baru ATAU sudah mencatat cadangan private key \"${target.label}\" secara offline.\n\n" +
                        "Setelah diubah ke Pantau Saja, kunci privat lokal dihapus dari perangkat ini tetapi riwayat & saldo tetap dapat dipantau."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingWatchOnly = null
                        onConvertToWatchOnly(target.address) { ok, _ ->
                            if (ok && exposedWallets.size <= 1) onClose()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NemGold, contentColor = ObsidianBackground),
                ) {
                    Text("Ya, Hapus Kunci Lokal")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingWatchOnly = null }) { Text("Batal") }
            },
        )
    }
}
