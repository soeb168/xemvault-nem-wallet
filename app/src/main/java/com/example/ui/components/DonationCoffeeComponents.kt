package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.security.QrCodeGenerator
import com.example.core.security.SupportDonationConfig
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemTeal

@Composable
fun CoffeeSupportBannerCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.secondary
    VaultCard(
        borderColor = accent.copy(alpha = 0.4f),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("coffee_support_banner_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val isPreview = LocalInspectionMode.current
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.size(36.dp),
            ) {
                AsyncImage(
                    model = R.drawable.img_warm_coffee_1798458383082,
                    contentDescription = "Secangkir kopi hangat",
                    contentScale = ContentScale.Crop,
                    placeholder = if (isPreview) painterResource(R.drawable.img_warm_coffee_1798458383082) else null,
                    error = painterResource(R.drawable.img_warm_coffee_1798458383082),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Traktir Kopi",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                    maxLines = 1,
                )
                Text(
                    text = "Dukungan sukarela • 0% fee aplikasi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            TextButton(
                onClick = onClick,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_coffee_support_btn"),
            ) {
                Text("Dukung", color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun CoffeeSupportSheetContent(
    onNotify: (String) -> Unit,
    onFillXemRecipient: ((String) -> Unit)? = null,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val isPreview = LocalInspectionMode.current
    var showUsdtQr by remember { mutableStateOf(true) }
    var showXemQr by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = R.drawable.img_warm_coffee_1798458383082,
                    contentDescription = "Ilustrasi secangkir kopi hangat",
                    contentScale = ContentScale.Crop,
                    placeholder = if (isPreview) painterResource(R.drawable.img_warm_coffee_1798458383082) else null,
                    error = painterResource(R.drawable.img_warm_coffee_1798458383082),
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Black.copy(alpha = 0.82f),
                                ),
                            ),
                        ),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Coffee,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Traktir Kopi Hangat",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = "Dukungan sukarela • tanpa potongan fee transaksi",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }

        // USDT BEP-20 card
        DonationAddressCard(
            title = SupportDonationConfig.USDT_NETWORK_LABEL,
            address = SupportDonationConfig.USDT_BEP20_ADDRESS,
            accentColor = MaterialTheme.colorScheme.secondary,
            warningText = "Pastikan hanya mengirim USDT melalui jaringan BEP-20 (BNB Smart Chain).",
            qrExpanded = showUsdtQr,
            qrPayload = SupportDonationConfig.USDT_BEP20_ADDRESS,
            copyTag = "copy_coffee_usdt_btn",
            onToggleQr = { showUsdtQr = !showUsdtQr },
            onCopy = {
                copyToClipboard(context, "USDT BEP-20", SupportDonationConfig.USDT_BEP20_ADDRESS)
                onNotify("Alamat USDT (BEP-20) disalin")
            },
            onFillRecipient = null,
        )

        // XEM NEM Mainnet card
        DonationAddressCard(
            title = SupportDonationConfig.XEM_NETWORK_LABEL,
            address = SupportDonationConfig.XEM_MAINNET_ADDRESS,
            accentColor = MaterialTheme.colorScheme.primary,
            warningText = "Hanya untuk koin XEM di jaringan NEM Mainnet (NIS1).",
            qrExpanded = showXemQr,
            qrPayload = QrCodeGenerator.buildNemInvoicePayload(
                address = SupportDonationConfig.XEM_MAINNET_ADDRESS,
                amountMicro = 0L,
                message = "Traktir Kopi XemVault",
            ),
            copyTag = "copy_coffee_xem_btn",
            onToggleQr = { showXemQr = !showXemQr },
            onCopy = {
                copyToClipboard(context, "Alamat XEM Traktir Kopi", SupportDonationConfig.XEM_MAINNET_ADDRESS)
                onNotify("Alamat XEM disalin")
            },
            onFillRecipient = onFillXemRecipient?.let { fill ->
                { fill(SupportDonationConfig.XEM_MAINNET_ADDRESS) }
            },
        )

        Button(
            onClick = onClose,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("close_coffee_sheet_btn"),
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
private fun DonationAddressCard(
    title: String,
    address: String,
    accentColor: Color,
    warningText: String,
    qrExpanded: Boolean,
    qrPayload: String,
    copyTag: String,
    onToggleQr: () -> Unit,
    onCopy: () -> Unit,
    onFillRecipient: (() -> Unit)?,
) {
    var qrBitmap by remember(qrPayload) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(qrExpanded, qrPayload) {
        if (qrExpanded && qrBitmap == null) {
            qrBitmap = QrCodeGenerator.generateQrBitmap(qrPayload, 440)
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = address,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = NemGold,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = warningText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (qrExpanded) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(2.dp, accentColor),
                        modifier = Modifier.size(196.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                            val bmp = qrBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Kode QR $title",
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                CircularProgressIndicator(color = NemTeal)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(copyTag),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f)),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin", color = accentColor)
                }
                OutlinedButton(
                    onClick = onToggleQr,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = "Tampilkan QR", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (qrExpanded) "Tutup QR" else "QR")
                }
            }

            if (onFillRecipient != null) {
                Button(
                    onClick = onFillRecipient,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("fill_coffee_xem_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Text("Isi Alamat XEM ke Kolom Kirim", textAlign = TextAlign.Center)
                }
            }
        }
    }
}
