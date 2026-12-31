package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.core.security.NanoWalletPcImporter
import com.example.core.security.NemAddressValidator
import com.example.core.security.ParsedNemQr
import com.example.core.security.ParsedPcWalletPayload
import com.example.core.security.PcWalletAccountEntry
import com.example.ui.components.InfoTag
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val MAX_WLT_BYTES = 500_000

private enum class PcImportSource {
    WLT_FILE,
    TEXT_OR_KEY,
}

@Composable
internal fun ImportPcWalletBetaStep(
    onBack: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onParsedQr: (ParsedNemQr, setError: (String) -> Unit) -> Unit,
    onImportedWallet: (label: String, address: String, privKeyHex: String, setError: (String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceMode by remember { mutableStateOf(PcImportSource.WLT_FILE) }
    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var pastedText by remember { mutableStateOf("") }
    var parsedWlt by remember { mutableStateOf<ParsedPcWalletPayload.WltFile?>(null) }
    var selectedAccountIdx by remember { mutableIntStateOf(0) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isReadingFile by remember { mutableStateOf(false) }
    var isUnlocking by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun handleRawPayload(raw: String, sourceLabel: String?) {
        errorMsg = null
        selectedAccountIdx = 0
        password = ""
        parsedWlt = null
        when (val result = NanoWalletPcImporter.parseInput(raw)) {
            is ParsedPcWalletPayload.WltFile -> {
                parsedWlt = result
                selectedFileName = sourceLabel ?: "${result.walletName}.wlt"
            }
            is ParsedPcWalletPayload.QrPayload -> {
                onParsedQr(result.parsed) { err -> errorMsg = err }
            }
            is ParsedPcWalletPayload.Invalid -> {
                errorMsg = result.reason
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isReadingFile = true
        errorMsg = null
        scope.launch {
            val readRes = withContext(Dispatchers.IO) {
                runCatching {
                    val displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "wallet_pc.wlt"
                    val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(4096)
                        var total = 0
                        while (true) {
                            val n = stream.read(buf)
                            if (n <= 0) break
                            total += n
                            if (total > MAX_WLT_BYTES) {
                                error("Ukuran file melebihi batas aman 500 KB.")
                            }
                            out.write(buf, 0, n)
                        }
                        String(out.toByteArray(), Charsets.UTF_8)
                    } ?: error("Tidak dapat membaca isi file .wlt yang dipilih.")
                    displayName to content
                }
            }
            isReadingFile = false
            readRes.fold(
                onSuccess = { (name, text) -> handleRawPayload(text, name) },
                onFailure = { err -> errorMsg = err.message ?: "Gagal membuka file wallet PC." },
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("pc_import_back_btn")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Wallet PC ke HP",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                InfoTag(
                    text = "BETA",
                    containerColor = NemGoldDark,
                    contentColor = NemGold,
                )
            }
            Text(
                text = "Impor NanoWallet PC offline ke Android Keystore",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    // Clear BETA notice & offline steps
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NemGoldDark.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, NemGold.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("pc_to_hp_beta_notice"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Science, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                Text(
                    text = "Fitur BETA • Dekripsi 100% Offline di HP",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = NemGold,
                )
            }
            Text(
                text = "1. Di NanoWallet PC, ekspor file .wlt atau tampilkan QR Export.\n" +
                    "2. Pilih file .wlt, scan QR, atau tempel teks backup / private key.\n" +
                    "3. Masukkan password PC untuk menyimpan kunci terenkripsi ke Keystore HP.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    // Source selector tabs
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = sourceMode == PcImportSource.WLT_FILE,
            onClick = {
                sourceMode = PcImportSource.WLT_FILE
                errorMsg = null
            },
            label = { Text("File .wlt") },
            leadingIcon = {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("pc_import_tab_wlt"),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = NemTealDark,
                selectedLabelColor = NemTeal,
                selectedLeadingIconColor = NemTeal,
            ),
        )
        FilterChip(
            selected = false,
            onClick = onOpenQrScanner,
            label = { Text("Scan QR") },
            leadingIcon = {
                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("pc_import_tab_qr"),
        )
        FilterChip(
            selected = sourceMode == PcImportSource.TEXT_OR_KEY,
            onClick = {
                sourceMode = PcImportSource.TEXT_OR_KEY
                errorMsg = null
            },
            label = { Text("Teks/Key") },
            leadingIcon = {
                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp))
            },
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("pc_import_tab_text"),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = NemTealDark,
                selectedLabelColor = NemTeal,
                selectedLeadingIconColor = NemTeal,
            ),
        )
    }

    when (sourceMode) {
        PcImportSource.WLT_FILE -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, if (parsedWlt != null) NemTeal.copy(alpha = 0.6f) else SlateBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (parsedWlt != null) Icons.Rounded.CheckCircle else Icons.Rounded.Computer,
                        contentDescription = null,
                        tint = if (parsedWlt != null) NemTeal else NemCyan,
                        modifier = Modifier.size(32.dp),
                    )
                    Text(
                        text = if (parsedWlt != null) {
                            "File dimuat: ${selectedFileName ?: parsedWlt?.walletName}"
                        } else {
                            "Pilih file backup .wlt dari NanoWallet PC"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Mendukung format .wlt Base64 standar NanoWallet & JSON multi-akun tanpa izin akses galeri/penyimpanan luas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { openDocumentLauncher.launch(arrayOf("*/*")) },
                        enabled = !isReadingFile && !isUnlocking,
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("pick_wlt_file_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NemCyanDark,
                            contentColor = NemCyan,
                        ),
                    ) {
                        if (isReadingFile) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NemCyan)
                            Spacer(Modifier.width(8.dp))
                            Text("Membaca file…")
                        } else {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (parsedWlt != null) "Ganti File .wlt" else "Pilih File .wlt PC")
                        }
                    }
                }
            }
        }

        PcImportSource.TEXT_OR_KEY -> {
            OutlinedTextField(
                value = pastedText,
                onValueChange = {
                    pastedText = it
                    errorMsg = null
                },
                label = { Text("Isi .wlt / Base64 / QR JSON / Private Key Hex") },
                placeholder = { Text("Tempel Base64 .wlt, JSON NanoWallet, atau 64/66-hex key…") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("pc_import_text_input"),
            )
            OutlinedButton(
                onClick = { handleRawPayload(pastedText, "Backup Teks PC") },
                enabled = pastedText.isNotBlank() && !isUnlocking,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("pc_import_parse_text_btn"),
            ) {
                Text("Baca & Periksa Wallet PC")
            }
        }
    }

    // If a NanoWallet .wlt file was parsed, show account selector + password unlock form
    val wlt = parsedWlt
    if (wlt != null) {
        val safeIdx = selectedAccountIdx.coerceIn(0, (wlt.accounts.size - 1).coerceAtLeast(0))
        val activeEntry = wlt.accounts.getOrNull(safeIdx)

        Text(
            text = "Akun dalam ${wlt.walletName} (${wlt.accounts.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (wlt.accounts.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                wlt.accounts.forEachIndexed { idx, entry ->
                    FilterChip(
                        selected = idx == safeIdx,
                        onClick = {
                            selectedAccountIdx = idx
                            errorMsg = null
                        },
                        label = { Text("#${idx + 1} ${entry.label.take(10)}") },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
        }

        if (activeEntry != null) {
            PcAccountPreviewCard(entry = activeEntry)

            if (activeEntry.isHardwareUnsupported) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NemGoldDark.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, NemGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = NemGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Akun hardware (${activeEntry.algo.uppercase()}) tidak menyimpan private key di file .wlt sehingga tidak bisa dipindahkan ke HP.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NemGold,
                        )
                    }
                }
            } else {
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMsg = null
                    },
                    label = { Text("Password NanoWallet PC") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    leadingIcon = {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = NemTeal, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Sembunyikan password" else "Tampilkan password",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("pc_wlt_password_input"),
                )

                Button(
                    onClick = {
                        isUnlocking = true
                        errorMsg = null
                        val chosen = activeEntry
                        val pwd = password
                        scope.launch {
                            val res = withContext(Dispatchers.Default) {
                                NanoWalletPcImporter.unlockWltAccount(chosen, pwd)
                            }
                            isUnlocking = false
                            res.fold(
                                onSuccess = { derived ->
                                    password = ""
                                    onImportedWallet(chosen.label, derived.address, derived.privateKeyHex) { err ->
                                        errorMsg = err
                                    }
                                },
                                onFailure = { err ->
                                    errorMsg = err.message ?: "Gagal membuka enkripsi wallet PC."
                                },
                            )
                        }
                    },
                    enabled = password.isNotEmpty() && !isUnlocking,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("pc_wlt_unlock_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NemTeal,
                        contentColor = ObsidianBackground,
                    ),
                ) {
                    if (isUnlocking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianBackground)
                        Spacer(Modifier.width(8.dp))
                        Text("Membuka Enkripsi (Keccak-6000)…")
                    } else {
                        Text("Buka & Simpan ke HP (BETA)")
                    }
                }
            }
        }
    }

    if (errorMsg != null) {
        Text(
            text = errorMsg.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = StatusError,
        )
    }
}

@Composable
private fun PcAccountPreviewCard(entry: PcWalletAccountEntry) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = false, onClick = {}),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoTag(
                        text = entry.network.label,
                        containerColor = NemCyanDark,
                        contentColor = NemCyan,
                    )
                    InfoTag(
                        text = entry.algo.uppercase(),
                        containerColor = NemGoldDark,
                        contentColor = NemGold,
                    )
                }
            }
            Text(
                text = entry.address?.let { NemAddressValidator.formatAddress(it) } ?: "Alamat akan diturunkan setelah password dibuka",
                style = MonoDataText,
                color = NemTeal,
            )
        }
    }
}
