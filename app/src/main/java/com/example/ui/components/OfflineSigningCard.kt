package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.security.NemAddressValidator
import com.example.core.security.NemCryptoEngine
import com.example.core.security.NemNetwork
import com.example.core.security.ParsedTransferSummary
import com.example.core.security.QrCodeGenerator
import com.example.core.security.SignedNemTransaction
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemTeal
import com.example.ui.theme.StatusError
import org.json.JSONObject

@Composable
fun OfflineSigningCard(
    expectedNet: NemNetwork,
    recipientNormalized: String,
    recipientValid: Boolean,
    amountMicro: Long,
    feeMicro: Long,
    plainMessage: String,
    walletHasKey: Boolean,
    hasActiveWallet: Boolean,
    isBroadcasting: Boolean,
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
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(0) } // 0 = Sign Offline, 1 = Broadcast Offline Hex

    // Sign Offline state
    var customTimestampText by remember { mutableStateOf("") }
    var deadlineSeconds by remember { mutableLongStateOf(3600L) }
    var isFetchingTime by remember { mutableStateOf(false) }
    var isSigning by remember { mutableStateOf(false) }
    var signedTx by remember { mutableStateOf<SignedNemTransaction?>(null) }
    var qrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    // Broadcast Offline state
    var pasteDataHex by remember { mutableStateOf("") }
    var pasteSigHex by remember { mutableStateOf("") }
    var broadcastError by remember { mutableStateOf<String?>(null) }

    val announceJson = remember(signedTx) { signedTx?.toAnnounceJson().orEmpty() }
    LaunchedEffect(announceJson) {
        qrBitmap = if (announceJson.isNotBlank()) {
            QrCodeGenerator.generateQrBitmap(announceJson, 512)
        } else {
            null
        }
    }

    val verifiedTransfer: Result<ParsedTransferSummary>? = remember(pasteDataHex, pasteSigHex) {
        val d = pasteDataHex.trim()
        val s = pasteSigHex.trim()
        if (d.isEmpty() || s.isEmpty()) null else NemCryptoEngine.verifySignedTransfer(d, s)
    }

    VaultCard(
        borderColor = NemCyan.copy(alpha = 0.35f),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("toggle_offline_signing_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NemCyan.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = NemCyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Penandatanganan Offline (Air-Gapped)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Tanda tangani tanpa broadcast, buat QR, atau siarkan hex offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Tutup penandatanganan offline" else "Buka penandatanganan offline",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Sub-mode switcher
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            listOf(0 to "Tanda Tangani", 1 to "Siarkan Hex").forEach { (idx, label) ->
                                val active = mode == idx
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { mode = idx }
                                        .testTag(if (idx == 0) "offline_tab_sign" else "offline_tab_broadcast"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) NemCyan.copy(alpha = 0.2f) else Color.Transparent,
                                    border = if (active) BorderStroke(1.dp, NemCyan.copy(alpha = 0.6f)) else null,
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) NemCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (mode == 0) {
                        OfflineSignPanel(
                            expectedNet = expectedNet,
                            recipientNormalized = recipientNormalized,
                            recipientValid = recipientValid,
                            amountMicro = amountMicro,
                            feeMicro = feeMicro,
                            plainMessage = plainMessage,
                            walletHasKey = walletHasKey,
                            hasActiveWallet = hasActiveWallet,
                            customTimestampText = customTimestampText,
                            onTimestampChange = { raw ->
                                customTimestampText = raw.filter { it.isDigit() }
                            },
                            deadlineSeconds = deadlineSeconds,
                            onDeadlineSelect = { deadlineSeconds = it },
                            isFetchingTime = isFetchingTime,
                            onFetchTime = {
                                isFetchingTime = true
                                onFetchNetworkTime { ts ->
                                    isFetchingTime = false
                                    if (ts != null) customTimestampText = ts.toString()
                                }
                            },
                            isSigning = isSigning,
                            onSign = {
                                val manualTs = customTimestampText.toLongOrNull()
                                isSigning = true
                                onSignOffline(
                                    recipientNormalized,
                                    amountMicro,
                                    plainMessage,
                                    manualTs,
                                    deadlineSeconds,
                                ) { result ->
                                    isSigning = false
                                    result.onSuccess { signedTx = it }
                                }
                            },
                            signedTx = signedTx,
                            qrBitmap = qrBitmap,
                            onCopy = { label, value ->
                                copyToClipboard(context, label, value)
                                onNotify("$label disalin ke clipboard")
                            },
                            onShare = { text ->
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Bagikan Transaksi Offline NEM"))
                            },
                            onLoadIntoBroadcast = { tx ->
                                pasteDataHex = tx.dataHex
                                pasteSigHex = tx.signatureHex
                                broadcastError = null
                                mode = 1
                                onNotify("Payload offline dimuat ke tab Siarkan Hex")
                            },
                        )
                    } else {
                        OfflineBroadcastPanel(
                            dataHex = pasteDataHex,
                            sigHex = pasteSigHex,
                            onDataHexChange = { raw ->
                                val parsedJson = tryExtractAnnounceJson(raw)
                                if (parsedJson != null) {
                                    pasteDataHex = parsedJson.first
                                    pasteSigHex = parsedJson.second
                                    broadcastError = null
                                    onNotify("JSON transaksi offline otomatis dipisahkan")
                                } else {
                                    pasteDataHex = raw.trim()
                                    broadcastError = null
                                }
                            },
                            onSigHexChange = { raw ->
                                val parsedJson = tryExtractAnnounceJson(raw)
                                if (parsedJson != null) {
                                    pasteDataHex = parsedJson.first
                                    pasteSigHex = parsedJson.second
                                    broadcastError = null
                                    onNotify("JSON transaksi offline otomatis dipisahkan")
                                } else {
                                    pasteSigHex = raw.trim()
                                    broadcastError = null
                                }
                            },
                            verifiedTransfer = verifiedTransfer,
                            isBroadcasting = isBroadcasting,
                            errorText = broadcastError,
                            onClear = {
                                pasteDataHex = ""
                                pasteSigHex = ""
                                broadcastError = null
                            },
                            onBroadcast = {
                                broadcastError = null
                                onBroadcastSignedTx(pasteDataHex, pasteSigHex) { ok, msg ->
                                    if (ok) {
                                        pasteDataHex = ""
                                        pasteSigHex = ""
                                        broadcastError = null
                                    } else {
                                        broadcastError = msg
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineSignPanel(
    expectedNet: NemNetwork,
    recipientNormalized: String,
    recipientValid: Boolean,
    amountMicro: Long,
    feeMicro: Long,
    plainMessage: String,
    walletHasKey: Boolean,
    hasActiveWallet: Boolean,
    customTimestampText: String,
    onTimestampChange: (String) -> Unit,
    deadlineSeconds: Long,
    onDeadlineSelect: (Long) -> Unit,
    isFetchingTime: Boolean,
    onFetchTime: () -> Unit,
    isSigning: Boolean,
    onSign: () -> Unit,
    signedTx: SignedNemTransaction?,
    qrBitmap: android.graphics.Bitmap?,
    onCopy: (label: String, value: String) -> Unit,
    onShare: (String) -> Unit,
    onLoadIntoBroadcast: (SignedNemTransaction) -> Unit,
) {
    val formReady = recipientNormalized.isNotBlank() && recipientValid && amountMicro > 0L
    val canSign = formReady && hasActiveWallet && walletHasKey && !isSigning

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Isi alamat tujuan, jumlah XEM, dan pesan di form atas. Transaksi ditandatangani secara lokal di perangkat tanpa mengirim ke internet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Optional NEM Epoch timestamp + Fetch node time
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = customTimestampText,
                onValueChange = onTimestampChange,
                label = { Text("Timestamp NEM (Opsional)") },
                placeholder = { Text("Otomatis dari node") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("offline_timestamp_input"),
            )
            OutlinedButton(
                onClick = onFetchTime,
                enabled = !isFetchingTime,
                modifier = Modifier.defaultMinSize(minHeight = 52.dp).testTag("fetch_node_time_btn"),
                border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.5f)),
            ) {
                if (isFetchingTime) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NemCyan)
                } else {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = NemCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Waktu Node", color = NemCyan)
                }
            }
        }

        // Deadline selector
        Text(
            text = "Batas Waktu (Deadline)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                3600L to "1 Jam",
                10800L to "3 Jam",
                43200L to "12 Jam",
                86400L to "24 Jam",
            ).forEach { (sec, label) ->
                FilterChip(
                    selected = deadlineSeconds == sec,
                    onClick = { onDeadlineSelect(sec) },
                    label = { Text(label) },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }

        Button(
            onClick = onSign,
            enabled = canSign,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sign_offline_btn"),
            colors = ButtonDefaults.buttonColors(
                containerColor = NemCyan,
                contentColor = Color(0xFF06151B),
            ),
        ) {
            if (isSigning) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF06151B))
            } else {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Buat Tanda Tangan Offline")
            }
        }

        if (formReady && !walletHasKey) {
            OutlinedButton(
                onClick = {
                    val draft = """
                        NEM Transfer Draft (${expectedNet.label})
                        To: $recipientNormalized
                        Amount: ${NemAddressValidator.formatMicroXem(amountMicro, 6, true)}
                        Network Fee: ${NemAddressValidator.formatMicroXem(feeMicro, 6, true)}
                        Message: $plainMessage
                    """.trimIndent()
                    onCopy("Draft Transaksi NEM", draft)
                },
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("copy_draft_tx_btn"),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Salin Draft Teks (Watch-Only)")
            }
        }

        if (signedTx != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NemTeal, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Siap Disiarkan (${expectedNet.label})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = NemTeal,
                        )
                    }

                    if (qrBitmap != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(2.dp, NemCyan),
                            modifier = Modifier.size(192.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "QR transaksi NEM bertanda tangan offline",
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    } else {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = NemCyan, modifier = Modifier.size(32.dp))
                    }

                    Text(
                        text = "TS: ${signedTx.nemTimestamp} • Deadline: ${signedTx.deadline} • Fee: ${NemAddressValidator.formatMicroXem(signedTx.feeMicro, 4, true)}",
                        style = MonoDataText,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        text = "Data: ${signedTx.dataHex.take(40)}…",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Sig: ${signedTx.signatureHex.take(40)}…",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onCopy("JSON Transaksi Offline", signedTx.toAnnounceJson()) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("copy_offline_json_btn"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Salin JSON")
                        }
                        OutlinedButton(
                            onClick = { onShare(signedTx.toAnnounceJson()) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("share_offline_json_btn"),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Bagikan transaksi offline", modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onCopy("Data Hex", signedTx.dataHex) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Salin Data")
                        }
                        OutlinedButton(
                            onClick = { onCopy("Signature Hex", signedTx.signatureHex) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Salin Sig")
                        }
                    }

                    TextButton(
                        onClick = { onLoadIntoBroadcast(signedTx) },
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("load_to_broadcast_btn"),
                    ) {
                        Text("Muat ke Tab Siarkan Hex", color = NemCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineBroadcastPanel(
    dataHex: String,
    sigHex: String,
    onDataHexChange: (String) -> Unit,
    onSigHexChange: (String) -> Unit,
    verifiedTransfer: Result<ParsedTransferSummary>?,
    isBroadcasting: Boolean,
    errorText: String?,
    onClear: () -> Unit,
    onBroadcast: () -> Unit,
) {
    val parsedOk = verifiedTransfer?.getOrNull()
    val localInvalidSig = parsedOk != null && !parsedOk.signatureValid
    val hexReady = NemAddressValidator.isValidHexPayload(dataHex) &&
        NemAddressValidator.isValidHexPayload(sigHex) &&
        !localInvalidSig

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Tempel JSON {\"data\":\"...\",\"signature\":\"...\"} atau masukkan Data Hex & Signature Hex secara terpisah untuk menyiarkan transaksi yang ditandatangani offline.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = dataHex,
            onValueChange = onDataHexChange,
            label = { Text("Data Transaksi (Hex atau JSON Offline)") },
            placeholder = { Text("01010000... atau {\"data\":...,\"signature\":...}") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth().testTag("offline_data_hex_input"),
        )

        OutlinedTextField(
            value = sigHex,
            onValueChange = onSigHexChange,
            label = { Text("Signature (128 Hex)") },
            placeholder = { Text("Tempel signature hex 64 byte") },
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().testTag("offline_sig_hex_input"),
        )

        if (verifiedTransfer != null) {
            if (parsedOk != null) {
                val ok = parsedOk.signatureValid
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = (if (ok) NemTeal else StatusError).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, (if (ok) NemTeal else StatusError).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (ok) NemTeal else StatusError,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (ok) {
                                    "Tanda tangan Ed25519-Keccak valid (${parsedOk.network.label})"
                                } else {
                                    "Tanda tangan TIDAK cocok dengan data transaksi"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (ok) NemTeal else StatusError,
                            )
                        }
                        Text(
                            text = "Ke: ${NemAddressValidator.shortenAddress(parsedOk.recipientAddress)} • ${NemAddressValidator.formatMicroXem(parsedOk.amountMicro, 6, true)} (Fee ${NemAddressValidator.formatMicroXem(parsedOk.feeMicro, 4, true)})",
                            style = MonoDataText,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            } else {
                Text(
                    text = verifiedTransfer.exceptionOrNull()?.message ?: "Format hex belum dikenali",
                    style = MaterialTheme.typography.bodySmall,
                    color = NemGold,
                )
            }
        }

        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = StatusError,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (dataHex.isNotBlank() || sigHex.isNotBlank()) {
                OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text("Bersihkan")
                }
            }
            Button(
                onClick = onBroadcast,
                enabled = hexReady && !isBroadcasting,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("broadcast_offline_tx_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                if (isBroadcasting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Siarkan Transaksi Offline")
                }
            }
        }
    }
}

private fun tryExtractAnnounceJson(raw: String): Pair<String, String>? {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("{")) return null
    return runCatching {
        val obj = JSONObject(trimmed)
        val data = obj.optString("data").trim()
        val sig = obj.optString("signature").trim()
        if (data.isNotEmpty() && sig.isNotEmpty()) Pair(data, sig) else null
    }.getOrNull()
}
