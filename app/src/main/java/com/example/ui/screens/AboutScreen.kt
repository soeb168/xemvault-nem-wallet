package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.core.security.NemAddressValidator
import com.example.ui.XemUiState
import com.example.ui.components.AboutNemSheetContent
import com.example.ui.components.InfoTag
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultCard
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemCyanDark
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated

private enum class BrandBadgeKind {
    NEM_IO,
    NEM_NODES,
    SUPERNODE,
    NEM_FYI,
    GITHUB,
    DISCORD,
    X_TWITTER,
    SYMBOL,
}

private data class AboutLinkItem(
    val title: String,
    val subtitle: String,
    val url: String,
    val accent: Color,
    val bg: Color,
    val badge: BrandBadgeKind,
    val tag: String,
)

private val ALLOWED_ABOUT_HOSTS = setOf(
    "nem.io",
    "nemnodes.org",
    "nem.fyi",
    "nemscan.io",
    "github.com",
    "discord.com",
    "x.com",
    "docs.symbolplatform.com",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    uiState: XemUiState,
    onOpenSecurityAudit: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var showProtocolSheet by remember { mutableStateOf(false) }

    val resources = remember {
        listOf(
            AboutLinkItem(
                title = "nem.io",
                subtitle = "Portal resmi & dokumentasi blockchain NEM",
                url = "https://nem.io/",
                accent = NemTeal,
                bg = NemTealDark,
                badge = BrandBadgeKind.NEM_IO,
                tag = "about_link_nem_io",
            ),
            AboutLinkItem(
                title = "nemnodes.org",
                subtitle = "Direktori node aktif & statistik jaringan NIS1",
                url = "https://nemnodes.org/",
                accent = NemCyan,
                bg = NemCyanDark,
                badge = BrandBadgeKind.NEM_NODES,
                tag = "about_link_nemnodes",
            ),
            AboutLinkItem(
                title = "Supernode",
                subtitle = "Daftar Supernode terverifikasi & performa global",
                url = "https://nemnodes.org/supernodes/",
                accent = NemGold,
                bg = NemGoldDark,
                badge = BrandBadgeKind.SUPERNODE,
                tag = "about_link_supernode",
            ),
            AboutLinkItem(
                title = "nem.fyi",
                subtitle = "Pusat referensi komunitas & aplikasi ekosistem NEM",
                url = "https://nem.fyi/",
                accent = NemTeal,
                bg = NemTealDark,
                badge = BrandBadgeKind.NEM_FYI,
                tag = "about_link_nem_fyi",
            ),
        )
    }

    val communities = remember {
        listOf(
            AboutLinkItem(
                title = "GitHub",
                subtitle = "Kode sumber terbuka & repositori resmi NemProject",
                url = "https://github.com/NemProject",
                accent = Color(0xFFE6EDF3),
                bg = Color(0xFF24292F),
                badge = BrandBadgeKind.GITHUB,
                tag = "about_link_github",
            ),
            AboutLinkItem(
                title = "Discord",
                subtitle = "Forum diskusi langsung XYM City & komunitas NEM",
                url = "https://discord.com/invite/xymcity",
                accent = Color(0xFF8C9EFF),
                bg = Color(0xFF222A57),
                badge = BrandBadgeKind.DISCORD,
                tag = "about_link_discord",
            ),
            AboutLinkItem(
                title = "X (Twitter)",
                subtitle = "Pengumuman resmi & pembaruan @nemofficial",
                url = "https://x.com/nemofficial",
                accent = Color(0xFFEAECEF),
                bg = Color(0xFF1A1F26),
                badge = BrandBadgeKind.X_TWITTER,
                tag = "about_link_x",
            ),
            AboutLinkItem(
                title = "Komunitas Simbol",
                subtitle = "Ekosistem generasi penerus Symbol (XYM) & panduan",
                url = "https://docs.symbolplatform.com/",
                accent = Color(0xFFB388FF),
                bg = Color(0xFF2A184A),
                badge = BrandBadgeKind.SYMBOL,
                tag = "about_link_symbol",
            ),
        )
    }

    fun openSafeLink(item: AboutLinkItem) {
        val validated = NemAddressValidator.validateTrustedExternalUrl(item.url, ALLOWED_ABOUT_HOSTS)
        validated.fold(
            onSuccess = { safeUrl ->
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                        addCategory(Intent.CATEGORY_BROWSABLE)
                    }
                    context.startActivity(intent)
                }.onFailure {
                    onNotify("Tidak ada browser tersedia untuk membuka ${item.title}")
                }
            },
            onFailure = {
                onNotify("Tautan ${item.title} tidak valid atau diblokir demi keamanan")
            },
        )
    }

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
                    title = "Tentang XemVault",
                    subtitle = "Sumber daya resmi, komunitas & jaminan keamanan",
                )
            }

            // Calm Hero Card
            item {
                VaultCard(borderColor = NemTeal.copy(alpha = 0.45f)) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = NemTealDark,
                                    border = BorderStroke(1.dp, NemTeal.copy(alpha = 0.6f)),
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Shield,
                                            contentDescription = "Keamanan XemVault",
                                            tint = NemTeal,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "XemVault Wallet",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Versi v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                        style = MonoDataText.copy(fontSize = 11.sp),
                                        color = NemCyan,
                                    )
                                }
                            }
                            OnlineStatusBadge(
                                online = uiState.activeNode?.online == true,
                                latencyMs = uiState.activeNode?.latencyMs ?: 0L,
                            )
                        }

                        Text(
                            text = "Tenang dan nyaman mengelola XEM Anda. XemVault bersifat 100% non-custodial: kunci privat dan frasa pemulihan disimpan terenkripsi lokal di Android Keystore dan tidak pernah dikirim ke server mana pun.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InfoTag("AES-256-GCM", NemTealDark, NemTeal)
                            InfoTag("HTTPS Ketat", NemCyanDark, NemCyan)
                            InfoTag("nemscan.io", NemGoldDark, NemGold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onOpenSecurityAudit,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("about_open_security_audit_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NemTeal,
                                    contentColor = ObsidianBackground,
                                ),
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Audit Aman", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showProtocolSheet = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("about_open_nem_info_btn"),
                                border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.6f)),
                            ) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = NemCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Protokol NEM", color = NemCyan, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Section: Sumber Daya
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = NemTeal, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Sumber Daya",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    resources.forEach { item ->
                        AboutResourceCard(item = item, onClick = { openSafeLink(item) })
                    }
                }
            }

            // Section: Komunitas
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = NemCyan, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Komunitas",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    communities.forEach { item ->
                        AboutResourceCard(item = item, onClick = { openSafeLink(item) })
                    }
                }
            }

            // Reassurance & Verification Footer
            item {
                VaultCard(borderColor = SlateBorder) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = NemGold,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Seluruh tautan di atas diverifikasi menggunakan protokol HTTPS dan daftar domain resmi. XemVault tidak pernah meminta seed phrase atau private key Anda melalui situs web mana pun.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showProtocolSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showProtocolSheet = false },
            sheetState = sheetState,
            containerColor = SlateCard,
        ) {
            AboutNemSheetContent(onClose = { showProtocolSheet = false })
        }
    }
}

@Composable
private fun AboutResourceCard(
    item: AboutLinkItem,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(item.tag),
        shape = RoundedCornerShape(16.dp),
        color = SlateElevated,
        border = BorderStroke(1.dp, item.accent.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BrandLogoBadge(kind = item.badge, accent = item.accent, bg = item.bg)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.url.removePrefix("https://").trimEnd('/'),
                    style = MonoDataText.copy(fontSize = 10.sp),
                    color = item.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Buka ${item.title}",
                tint = item.accent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun BrandLogoBadge(
    kind: BrandBadgeKind,
    accent: Color,
    bg: Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.size(46.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (kind) {
                BrandBadgeKind.NEM_IO -> {
                    // Stylized 3-part NEM shield emblem
                    Canvas(modifier = Modifier.size(24.dp)) {
                        val w = size.width
                        val h = size.height
                        val shield = Path().apply {
                            moveTo(w * 0.5f, h * 0.08f)
                            lineTo(w * 0.90f, h * 0.28f)
                            lineTo(w * 0.80f, h * 0.72f)
                            lineTo(w * 0.5f, h * 0.94f)
                            lineTo(w * 0.20f, h * 0.72f)
                            lineTo(w * 0.10f, h * 0.28f)
                            close()
                        }
                        drawPath(shield, color = NemTeal, style = Stroke(width = 2.6f))
                        drawLine(NemGold, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.52f), strokeWidth = 2.4f, cap = StrokeCap.Round)
                        drawLine(NemCyan, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.18f, h * 0.34f), strokeWidth = 2.4f, cap = StrokeCap.Round)
                        drawLine(NemTeal, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.82f, h * 0.34f), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    }
                }
                BrandBadgeKind.NEM_NODES -> Icon(Icons.Rounded.Hub, contentDescription = "Logo nemnodes.org", tint = accent, modifier = Modifier.size(24.dp))
                BrandBadgeKind.SUPERNODE -> Icon(Icons.Rounded.Dns, contentDescription = "Logo Supernode", tint = accent, modifier = Modifier.size(24.dp))
                BrandBadgeKind.NEM_FYI -> Icon(Icons.Rounded.MenuBook, contentDescription = "Logo nem.fyi", tint = accent, modifier = Modifier.size(24.dp))
                BrandBadgeKind.GITHUB -> Icon(Icons.Rounded.Code, contentDescription = "Logo GitHub", tint = accent, modifier = Modifier.size(24.dp))
                BrandBadgeKind.DISCORD -> Icon(Icons.Rounded.Forum, contentDescription = "Logo Discord", tint = accent, modifier = Modifier.size(24.dp))
                BrandBadgeKind.X_TWITTER -> {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        drawLine(accent, Offset(3f, 3f), Offset(size.width - 3f, size.height - 3f), strokeWidth = 3.2f, cap = StrokeCap.Round)
                        drawLine(accent, Offset(size.width - 3f, 3f), Offset(3f, size.height - 3f), strokeWidth = 2.4f, cap = StrokeCap.Round)
                    }
                }
                BrandBadgeKind.SYMBOL -> {
                    // Symbol concentric geometric mark
                    Canvas(modifier = Modifier.size(24.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        drawCircle(color = accent, radius = size.minDimension * 0.42f, center = c, style = Stroke(width = 2.5f))
                        drawCircle(color = accent.copy(alpha = 0.7f), radius = size.minDimension * 0.18f, center = c, style = Stroke(width = 2.2f))
                        drawLine(accent, Offset(size.width * 0.15f, size.height * 0.5f), Offset(size.width * 0.85f, size.height * 0.5f), strokeWidth = 1.8f, cap = StrokeCap.Round)
                    }
                }
            }
        }
    }
}
