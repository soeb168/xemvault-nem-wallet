package com.example.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.network.ContactSheetClient
import com.example.core.network.ContactSubmitResult
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemCyanDark
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.StatusError

@Composable
fun AboutNemSheetContent(onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = NemTeal, modifier = Modifier.size(26.dp))
            Column {
                Text(
                    text = "Tentang NEM (XEM)",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Smart Asset System • Arsitektur NIS1 • Perisai Pasca-Kuantum",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AboutFeatureCard(
            icon = Icons.Rounded.AutoAwesome,
            accent = NemTeal,
            bg = NemTealDark,
            title = "Aset Smart Contract Nyata (Berbeda dari Blockchain Lain)",
            body = "Berbeda dari blockchain berbasis skrip kode rumit (yang rawan bug kontrak pintar, re-entrancy, dan eksploitasi), NEM (XEM) menyediakan Smart Asset System langsung di tingkat protokol inti:\n\n" +
                "• Namespaces — Nama domain identitas unik on-chain untuk proyek atau organisasi.\n" +
                "• Mosaics — Aset digital/token kustom dengan aturan supply, desimal, dan pajak transfer (levy) bawaan tanpa perlu menulis kode smart contract rawan bug.\n" +
                "• Multisig Native M-of-N — Akun multi-tanda tangan langsung di konsensus inti, ideal untuk brankas bersama dan institusi.\n" +
                "• Apostille — Notarisasi & sertifikasi keaslian dokumen digital berbasis hash SHA-256 langsung di blockchain.",
        )

        AboutFeatureCard(
            icon = Icons.Rounded.Shield,
            accent = NemCyan,
            bg = NemCyanDark,
            title = "Ketahanan Serangan Kuantum (Fakta & Strategi Berlapis)",
            body = "XemVault menerapkan dua lapis pertahanan terhadap ancaman komputasi kuantum masa depan:\n\n" +
                "1. Lapisan Protokol NEM NIS1 — Alamat NEM dibentuk dari hash RIPEMD160(Keccak256(publicKey)). Selama sebuah alamat belum pernah mengirim transaksi keluar, kunci publiknya tetap tersembunyi sehingga lebih tahan terhadap serangan algoritma Shor pada kunci publik terbuka.\n" +
                "2. Lapisan Brankas XemVault — Kunci privat, cadangan terenkripsi, dan API key exchange diamankan dengan kriptografi pasca-kuantum standar NIST: FIPS 203 ML-KEM-1024 (Kyber-1024), FIPS 204 ML-DSA-65 (Dilithium-3), SHA3-512, serta AES-256-GCM di Android Keystore.\n\n" +
                "Catatan Jujur: Di jaringan NIS1 on-chain saat ini, transaksi masih ditandatangani dengan Ed25519. Untuk keamanan maksimal, simpan aset jangka panjang di alamat baru yang belum pernah mengirim transaksi keluar.",
        )

        AboutFeatureCard(
            icon = Icons.Rounded.VerifiedUser,
            accent = NemGold,
            bg = NemGoldDark,
            title = "Proof of Importance (PoI) & Harvesting Hemat Energi",
            body = "NEM tidak bergantung pada tambang listrik boros (PoW) maupun semata-mata besarnya modal (PoS). Konsensus Proof of Importance menilai kontribusi nyata melalui saldo vested, grafik transaksi, dan aktivitas jaringan. Pengguna juga dapat melakukan Delegated Harvesting tanpa menaruh kunci privat utama di node.",
        )

        AboutFeatureCard(
            icon = Icons.Rounded.Hub,
            accent = NemCyan,
            bg = NemCyanDark,
            title = "Eigentrust++ & Jaringan P2P Andal",
            body = "NEM dilengkapi sistem reputasi node bawaan (Eigentrust++) yang secara otomatis mengevaluasi kualitas node di jaringan untuk mencegah node palsu atau serangan Sybil, menjaga konsistensi blok dan ketahanan jaringan.",
        )

        AboutFeatureCard(
            icon = Icons.Rounded.Speed,
            accent = NemTeal,
            bg = NemTealDark,
            title = "Keunggulan Lainnya",
            body = "• Waktu blok cepat (~60 detik) dengan biaya transaksi transparan & prediktif.\n" +
                "• Pesan terenkripsi native langsung di dalam transaksi.\n" +
                "• REST API NIS1 terbuka (HTTP/HTTPS) dengan failover node otomatis di XemVault.\n" +
                "• Kompatibel penuh dengan format ekspor QR NanoWallet PC.\n" +
                "• Ekosistem terhubung dengan generasi penerus Symbol (XYM).",
        )

        AboutFeatureCard(
            icon = Icons.Rounded.Lock,
            accent = NemGold,
            bg = NemGoldDark,
            title = "Non-Custodial 100%",
            body = "XemVault tidak pernah mengunggah private key atau frasa pemulihan Anda ke server mana pun. Seluruh tanda tangan transaksi dibuat secara lokal di perangkat Anda.",
        )

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("about_nem_close_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            Text("Tutup")
        }
    }
}

@Composable
private fun AboutFeatureCard(
    icon: ImageVector,
    accent: Color,
    bg: Color,
    title: String,
    body: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(shape = RoundedCornerShape(10.dp), color = bg) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp),
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun ContactUsSheetContent(
    savedSheetUrl: String,
    onSaveSheetUrl: (String, (Boolean, String) -> Unit) -> Unit,
    onSubmitMessage: (
        sheetUrl: String,
        name: String,
        contact: String,
        message: String,
        onResult: (Result<ContactSubmitResult>) -> Unit,
    ) -> Unit,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    var nameInput by remember { mutableStateOf("") }
    var contactInput by remember { mutableStateOf("") }
    var messageInput by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    // Keep parameter referenced without exposing the configured destination URL in UI
    @Suppress("UNUSED_VARIABLE")
    val ignoredSaveCallback = onSaveSheetUrl

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Hubungi Kami",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Tulis pesan, saran, atau laporan kendala di kotak di bawah. Pesan Anda akan diteruskan secara aman melalui HTTPS.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it },
            label = { Text("Nama (Opsional)") },
            placeholder = { Text("Nama Anda") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_name_input"),
        )

        OutlinedTextField(
            value = contactInput,
            onValueChange = { contactInput = it },
            label = { Text("Email / WhatsApp / Telegram (Opsional)") },
            placeholder = { Text("Untuk balasan") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_reply_input"),
        )

        OutlinedTextField(
            value = messageInput,
            onValueChange = {
                messageInput = it
                statusMessage = null
            },
            label = { Text("Kotak Pesan / Masukan") },
            placeholder = { Text("Tulis pesan, pertanyaan, atau kendala Anda di sini…") },
            minLines = 4,
            maxLines = 7,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_message_input"),
        )

        if (statusMessage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (statusIsError) MaterialTheme.colorScheme.errorContainer else NemTealDark.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, if (statusIsError) StatusError.copy(alpha = 0.5f) else NemTeal.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!statusIsError) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NemTeal, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (statusIsError) StatusError else NemTeal,
                    )
                }
            }
        }

        Button(
            onClick = {
                if (savedSheetUrl.isBlank()) {
                    statusIsError = true
                    statusMessage = "Layanan pesan sedang tidak tersedia saat ini. Silakan coba lagi nanti."
                    return@Button
                }
                isSending = true
                statusMessage = null
                onSubmitMessage(savedSheetUrl, nameInput, contactInput, messageInput) { res ->
                    isSending = false
                    res.fold(
                        onSuccess = { out ->
                            when (out) {
                                is ContactSubmitResult.SentToWebhook -> {
                                    statusIsError = false
                                    val okMsg = "Pesan Anda berhasil terkirim. Terima kasih!"
                                    statusMessage = okMsg
                                    messageInput = ""
                                    onNotify(okMsg)
                                }
                                is ContactSubmitResult.BrowserLinkOnly -> {
                                    copyToClipboard(context, "Pesan Hubungi Kami", messageInput.trim())
                                    statusIsError = false
                                    statusMessage = "Pesan disalin ke clipboard."
                                    ContactSheetClient.validateHttpsUrl(out.url).onSuccess { safeUrl ->
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                                                addCategory(Intent.CATEGORY_BROWSABLE)
                                            }
                                            context.startActivity(intent)
                                        }.onFailure {
                                            onNotify("Pesan disalin ke clipboard.")
                                        }
                                    }
                                }
                            }
                        },
                        onFailure = {
                            statusIsError = true
                            statusMessage = "Gagal mengirim pesan. Periksa koneksi internet dan coba lagi."
                        },
                    )
                }
            },
            enabled = !isSending && messageInput.trim().length >= 3,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .testTag("contact_submit_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            if (isSending) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianBackground)
                Spacer(Modifier.width(8.dp))
                Text("Mengirim pesan…")
            } else {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Kirim Pesan")
            }
        }

        TextButton(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            Text("Tutup")
        }
    }
}
