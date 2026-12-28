package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.security.MnemonicWalletEngine
import com.example.core.security.MnemonicWalletResult
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemNetwork
import com.example.core.security.QuantumVaultEngine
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

@Composable
fun CreateQuantumMnemonicStep(
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    onSave: (
        label: String,
        address: String,
        privKeyHex: String,
        pqFingerprint: String,
        derivationIndex: Int,
        setError: (String) -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    var label by remember { mutableStateOf("") }
    var network by remember { mutableStateOf(NemNetwork.MAINNET) }
    var use24Words by remember { mutableStateOf(true) }
    var passphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
    var seedWords by remember(use24Words) {
        mutableStateOf(MnemonicWalletEngine.generateMnemonicWords(use24Words = use24Words))
    }
    var revealWords by remember { mutableStateOf(false) }
    var inQuizPhase by remember { mutableStateOf(false) }
    var acknowledgedRisks by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val derivedResult = remember(seedWords, passphrase, network) {
        MnemonicWalletEngine.deriveWalletFromMnemonic(
            rawPhrase = seedWords.joinToString(" "),
            passphrase = passphrase,
            network = network,
            derivationIndex = 0,
        ).getOrNull()
    }

    val quizPositions = remember(seedWords) {
        MnemonicWalletEngine.pickQuizPositions(seedWords.size, count = 3)
    }
    val quizAnswers = remember(seedWords) { mutableStateMapOf<Int, String>() }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = { if (inQuizPhase) inQuizPhase = false else onBack() }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
        }
        Text(
            text = if (inQuizPhase) "Verifikasi Frasa Kata" else "Wallet Baru Pasca-Kuantum",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    // Honest Post-Quantum security banner
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NemCyanDark.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = NemCyan, modifier = Modifier.size(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Perlindungan Kuantum Hibrida Aktif",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = NemCyan,
                )
                Text(
                    text = "Brankas lokal dilindungi CRYSTALS-Kyber-1024 + Dilithium-3 + AES-256-GCM + SHA3-512 (${if (use24Words) "256-bit" else "128-bit"}). Di jaringan NEM NIS1, kunci publik tetap tersembunyi di balik hash alamat hingga transaksi keluar pertama.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                )
            }
        }
    }

    if (!inQuizPhase) {
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Nama Wallet") },
            placeholder = { Text("Misal: Vault Kuantum Utama") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("pq_wallet_label_input"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = use24Words,
                    onClick = { use24Words = true; revealWords = false; quizAnswers.clear() },
                    label = { Text("24 Kata") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("mnemonic_24_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NemTealDark, selectedLabelColor = NemTeal),
                )
                FilterChip(
                    selected = !use24Words,
                    onClick = { use24Words = false; revealWords = false; quizAnswers.clear() },
                    label = { Text("12 Kata") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("mnemonic_12_chip"),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NemTealDark, selectedLabelColor = NemTeal),
                )
            }
            IconButton(
                onClick = {
                    seedWords = MnemonicWalletEngine.generateMnemonicWords(use24Words = use24Words)
                    quizAnswers.clear()
                    errorMsg = null
                },
                modifier = Modifier.testTag("regenerate_mnemonic_btn"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Acak ulang frasa kata", tint = NemCyan)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NemNetwork.entries.forEach { net ->
                FilterChip(
                    selected = network == net,
                    onClick = { network = net },
                    label = { Text(net.label) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NemCyanDark, selectedLabelColor = NemCyan),
                )
            }
        }

        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text("Kata Sandi Tambahan (Opsional / Kata #${if (use24Words) 25 else 13})") },
            placeholder = { Text("Kosongkan jika tidak dipakai") },
            visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassphrase = !showPassphrase }) {
                    Icon(
                        imageVector = if (showPassphrase) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "Tampilkan atau sembunyikan passphrase",
                    )
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("mnemonic_passphrase_input"),
        )

        // Seed phrase grid card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SlateElevated,
            border = BorderStroke(1.dp, NemGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = NemGold, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Frasa Pemulihan BIP-39 (${seedWords.size} Kata)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = NemGold,
                        )
                    }
                    IconButton(
                        onClick = { revealWords = !revealWords },
                        modifier = Modifier.testTag("toggle_reveal_mnemonic_btn"),
                    ) {
                        Icon(
                            imageVector = if (revealWords) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (revealWords) "Sembunyikan frasa" else "Tampilkan frasa",
                            tint = NemGold,
                        )
                    }
                }

                if (!revealWords) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianBackground.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { revealWords = true },
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 22.dp, horizontal = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = NemGold)
                            Text(
                                text = "Ketuk untuk menampilkan ${seedWords.size} kata rahasia",
                                style = MaterialTheme.typography.labelLarge,
                                color = NemGold,
                            )
                            Text(
                                text = "Pastikan tidak ada orang lain atau kamera melihat layar",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    val rows = seedWords.chunked(3)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        rows.forEachIndexed { rowIdx, rowWords ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                rowWords.forEachIndexed { colIdx, word ->
                                    val num = rowIdx * 3 + colIdx + 1
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ObsidianBackground,
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = "$num.",
                                                style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = word,
                                                style = MonoDataText.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            copyToClipboard(context, "Frasa BIP-39", seedWords.joinToString(" "), sensitive = true)
                            onNotify("Frasa kata disalin — segera tulis di kertas offline & hapus clipboard!")
                        },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        border = BorderStroke(1.dp, NemGold.copy(alpha = 0.6f)),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = NemGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Salin Frasa Kata", color = NemGold)
                    }
                }
            }
        }

        if (derivedResult != null) {
            DerivedPreviewCard(derivedResult = derivedResult, network = network)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { acknowledgedRisks = !acknowledgedRisks },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = acknowledgedRisks,
                onCheckedChange = { acknowledgedRisks = it },
                modifier = Modifier.testTag("pq_ack_checkbox"),
            )
            Text(
                text = "Saya sudah mencatat frasa kata ini${if (passphrase.isNotEmpty()) " beserta kata sandi tambahannya" else ""} secara offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Button(
            onClick = {
                revealWords = true
                errorMsg = null
                inQuizPhase = true
            },
            enabled = acknowledgedRisks && derivedResult != null,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("proceed_quiz_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            Text("Lanjut Verifikasi 3 Kata")
        }
    } else {
        Text(
            text = "Untuk memastikan cadangan Anda benar, ketik kata yang sesuai pada posisi nomor berikut:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        quizPositions.forEach { pos ->
            OutlinedTextField(
                value = quizAnswers[pos].orEmpty(),
                onValueChange = {
                    quizAnswers[pos] = it.trim().lowercase()
                    errorMsg = null
                },
                label = { Text("Kata nomor #$pos") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("quiz_word_$pos"),
            )
        }

        if (errorMsg != null) {
            Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
        }

        Button(
            onClick = {
                val wrong = quizPositions.firstOrNull { pos ->
                    quizAnswers[pos]?.trim()?.lowercase() != seedWords[pos - 1].lowercase()
                }
                if (wrong != null) {
                    errorMsg = "Kata nomor #$wrong tidak cocok. Periksa kembali catatan frasa Anda."
                    return@Button
                }
                val res = derivedResult ?: return@Button
                onSave(
                    label.ifBlank { "Vault Kuantum ${network.label}" },
                    res.wallet.address,
                    res.wallet.privateKeyHex,
                    res.pqFingerprintHex,
                    res.derivationIndex,
                ) { err -> errorMsg = err }
            },
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("confirm_save_pq_wallet_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Verifikasi & Aktifkan Wallet")
        }
    }
}

@Composable
fun RestoreFromMnemonicStep(
    onBack: () -> Unit,
    onSave: (
        label: String,
        address: String,
        privKeyHex: String,
        pqFingerprint: String,
        derivationIndex: Int,
        setError: (String) -> Unit,
    ) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var label by remember { mutableStateOf("") }
    var wordCount by remember { mutableIntStateOf(24) }
    val wordInputs = remember { mutableStateListOf<String>().apply { repeat(24) { add("") } } }
    var passphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
    var network by remember { mutableStateOf(NemNetwork.MAINNET) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<MnemonicWalletResult?>(null) }

    val filledCount = (0 until wordCount).count { wordInputs[it].isNotBlank() }
    val combinedPhrase = (0 until wordCount).joinToString(" ") { wordInputs[it].trim().lowercase() }

    fun applyPastedPhrase(raw: String, startIndex: Int = 0) {
        val tokens = raw.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return
        val targetStart = if (tokens.size >= 12) 0 else startIndex
        if (tokens.size > 12) {
            wordCount = 24
        } else if (tokens.size == 12 && startIndex == 0) {
            wordCount = 12
        }
        tokens.forEachIndexed { offset, token ->
            val idx = targetStart + offset
            if (idx < 24) {
                wordInputs[idx] = token
            }
        }
        preview = null
        errorMsg = null
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
        }
        Text(
            text = "Pulihkan dari Frasa Kata",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    OutlinedTextField(
        value = label,
        onValueChange = { label = it },
        label = { Text("Nama Wallet") },
        placeholder = { Text("Misal: Wallet Pulihan") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("restore_wallet_label_input"),
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NemNetwork.entries.forEach { net ->
            FilterChip(
                selected = network == net,
                onClick = { network = net; preview = null },
                label = { Text(net.label) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
        }
    }

    // Word count toggle (12 vs 24 kata)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(12, 24).forEach { count ->
            FilterChip(
                selected = wordCount == count,
                onClick = {
                    wordCount = count
                    preview = null
                    errorMsg = null
                },
                label = { Text("$count Kata") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("restore_count_${count}_chip"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NemTeal.copy(alpha = 0.22f),
                    selectedLabelColor = NemTeal,
                ),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "$filledCount/$wordCount",
            style = MonoDataText,
            color = if (filledCount == wordCount) NemTeal else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clipText = cm?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                if (clipText.isBlank()) {
                    errorMsg = "Clipboard kosong."
                } else {
                    applyPastedPhrase(clipText, startIndex = 0)
                }
            },
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("restore_paste_all_btn"),
            border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.55f)),
        ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tempel Frasa")
        }
        OutlinedButton(
            onClick = {
                for (i in 0 until 24) wordInputs[i] = ""
                preview = null
                errorMsg = null
            },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("restore_clear_words_btn"),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Icon(Icons.Rounded.Clear, contentDescription = "Bersihkan semua kata", modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Bersihkan")
        }
    }

    // Individual numbered word input boxes (2 columns)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val rows = (0 until wordCount).chunked(2)
        rows.forEach { rowIndices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowIndices.forEach { idx ->
                    val isLast = idx == wordCount - 1
                    OutlinedTextField(
                        value = wordInputs[idx],
                        onValueChange = { raw ->
                            if (raw.contains(' ') || raw.contains('\n') || raw.contains('\t')) {
                                applyPastedPhrase(raw, startIndex = idx)
                            } else {
                                wordInputs[idx] = raw.lowercase()
                                preview = null
                                errorMsg = null
                            }
                        },
                        prefix = {
                            Text(
                                text = "${idx + 1}.",
                                style = MonoDataText,
                                color = NemTeal,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                        },
                        placeholder = { Text("kata") },
                        singleLine = true,
                        textStyle = MonoDataText.copy(color = MaterialTheme.colorScheme.onSurface),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Next) },
                            onDone = { focusManager.clearFocus() },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("restore_word_${idx + 1}"),
                    )
                }
                if (rowIndices.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    OutlinedTextField(
        value = passphrase,
        onValueChange = {
            passphrase = it
            preview = null
        },
        label = { Text("Kata Sandi Tambahan (Opsional)") },
        visualTransformation = if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { showPassphrase = !showPassphrase }) {
                Icon(
                    imageVector = if (showPassphrase) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = "Tampilkan atau sembunyikan passphrase",
                )
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    if (errorMsg != null) {
        Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
    }

    if (preview == null) {
        Button(
            onClick = {
                val res = MnemonicWalletEngine.deriveWalletFromMnemonic(combinedPhrase, passphrase, network)
                res.fold(
                    onSuccess = { preview = it; errorMsg = null },
                    onFailure = { err -> errorMsg = err.message ?: "Frasa kata tidak valid" },
                )
            },
            enabled = filledCount == wordCount,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("verify_restore_phrase_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            Text("Periksa & Turunkan Alamat NEM")
        }
    } else {
        DerivedPreviewCard(derivedResult = preview!!, network = network)
        Button(
            onClick = {
                val res = preview!!
                onSave(
                    label.ifBlank { "Wallet Pulihan ${network.label}" },
                    res.wallet.address,
                    res.wallet.privateKeyHex,
                    res.pqFingerprintHex,
                    res.derivationIndex,
                ) { err -> errorMsg = err }
            },
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("save_restored_wallet_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            Text("Pulihkan & Simpan ke Keystore")
        }
    }
}

@Composable
private fun DerivedPreviewCard(
    derivedResult: MnemonicWalletResult,
    network: NemNetwork,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NemTealDark.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Alamat NEM (${network.label}) • Siap Dienkripsi",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = NemAddressValidator.formatAddress(derivedResult.wallet.address),
                style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                color = NemTeal,
            )
            Text(
                text = "Sidik Jari PQ: ${derivedResult.pqFingerprintHex} • ${QuantumVaultEngine.ALGO_TAG}",
                style = MaterialTheme.typography.labelSmall,
                color = NemCyan,
            )
        }
    }
}
