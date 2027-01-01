package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.data.TransactionEntity
import com.example.core.security.NemAddressValidator
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemTeal
import com.example.ui.theme.StatusError

@Composable
fun TransactionDetailSheetContent(
    tx: TransactionEntity,
    onSaveSenderAsContact: (address: String) -> Unit,
    onOpenInExplorer: (txHash: String) -> Unit = {},
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val isIncoming = tx.direction == "IN"
    val accent = when (tx.direction) {
        "IN" -> NemTeal
        "SELF" -> NemGold
        else -> StatusError
    }
    val senderDisplay = tx.senderAddress.ifBlank {
        if (isIncoming) tx.counterparty else tx.walletAddress
    }
    val recipientDisplay = tx.recipientAddress.ifBlank {
        if (isIncoming) tx.walletAddress else tx.counterparty
    }
    val saveableAddress = if (isIncoming) senderDisplay else recipientDisplay
    val txTypeLabel = when (tx.txType) {
        257 -> "Transfer (257)"
        2049 -> "Importance Transfer (2049)"
        4097 -> "Multisig Aggregate Mod (4097)"
        4100 -> "Multisig Transaction (4100)"
        8193 -> "Provision Namespace (8193)"
        16385 -> "Mosaic Definition (16385)"
        16386 -> "Mosaic Supply Change (16386)"
        else -> "Tipe NIS1 (${tx.txType})"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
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
                text = "Detail Transaksi On-Chain",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                TxStatusBadge(txStatus = tx.txStatus)
                InfoTag(
                    text = when (tx.direction) {
                        "IN" -> "MASUK"
                        "SELF" -> "DIRI SENDIRI"
                        else -> "KELUAR"
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = accent,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "${if (isIncoming) "+" else if (tx.direction == "OUT") "-" else ""}${NemAddressValidator.formatMicroXem(tx.amountMicro, maxDecimals = 6, showUnit = true)}",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = accent,
                )
                Text(
                    text = "Biaya Jaringan: ${NemAddressValidator.formatMicroXem(tx.feeMicro, 6, true)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DetailFieldCard(
            label = "TXID / Hash Transaksi",
            value = tx.txHash,
            monospace = true,
            onCopy = {
                copyToClipboard(context, "TXID NEM", tx.txHash)
                onNotify("TXID / Hash transaksi disalin")
            },
        )

        DetailFieldCard(
            label = "Alamat Pengirim (Sender)",
            value = NemAddressValidator.formatAddress(senderDisplay),
            monospace = true,
            onCopy = {
                copyToClipboard(context, "Alamat Pengirim", senderDisplay)
                onNotify("Alamat pengirim disalin")
            },
        )

        DetailFieldCard(
            label = "Alamat Penerima (Recipient)",
            value = NemAddressValidator.formatAddress(recipientDisplay),
            monospace = true,
            onCopy = {
                copyToClipboard(context, "Alamat Penerima", recipientDisplay)
                onNotify("Alamat penerima disalin")
            },
        )

        if (tx.signerPublicKey.isNotBlank()) {
            DetailFieldCard(
                label = "Public Key Penandatangan",
                value = tx.signerPublicKey,
                monospace = true,
                onCopy = {
                    copyToClipboard(context, "Public Key", tx.signerPublicKey)
                    onNotify("Public key disalin")
                },
            )
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DetailRow("Tinggi Blok", "#${tx.blockHeight}")
                DetailRow("Waktu On-Chain", NemAddressValidator.formatNemTimestamp(tx.nemTimestamp))
                DetailRow("Jenis Transaksi", txTypeLabel)
                if (tx.deadline > 0L) {
                    DetailRow("Batas Waktu", NemAddressValidator.formatNemTimestamp(tx.deadline))
                }
                DetailRow("Pesan / Memo", tx.message.ifBlank { "—" })
            }
        }

        if (tx.txHash.isNotBlank()) {
            Button(
                onClick = { onOpenInExplorer(tx.txHash) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_tx_explorer_from_detail_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
                Icon(Icons.Rounded.TravelExplore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Lacak Status di Menu Explorer")
            }
        }

        if (NemAddressValidator.isValidAddress(saveableAddress)) {
            OutlinedButton(
                onClick = { onSaveSenderAsContact(NemAddressValidator.normalizeAddress(saveableAddress)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_sender_contact_btn"),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isIncoming) "Simpan Pengirim ke Kontak" else "Simpan Penerima ke Kontak")
            }
        }

        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Text("Tutup")
        }
    }
}

@Composable
private fun DetailFieldCard(
    label: String,
    value: String,
    monospace: Boolean = false,
    onCopy: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value.ifBlank { "—" },
                    style = if (monospace) {
                        MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily)
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Salin $label",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
