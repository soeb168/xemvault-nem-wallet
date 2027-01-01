package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.network.AppUpdateChecker
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.WorldCatalog
import com.example.core.network.ContactSubmitResult
import com.example.ui.XemUiState
import com.example.ui.components.AboutNemSheetContent
import com.example.ui.components.AllCurrenciesSheetContent
import com.example.ui.components.CoffeeSupportBannerCard
import com.example.ui.components.CoffeeSupportSheetContent
import com.example.ui.components.ContactUsSheetContent
import com.example.ui.components.ContactsSheetContent
import com.example.ui.components.InfoTag
import com.example.ui.components.LockSetupSheetContent
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: XemUiState,
    onBack: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectCurrency: (String) -> Unit,
    onSelectThemeMode: (String) -> Unit,
    onToggleScreenShield: (Boolean) -> Unit,
    onToggleTxNotifications: (Boolean) -> Unit,
    onToggleTxNotificationSound: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onCheckForUpdate: () -> Unit,
    onSelectNetwork: (String) -> Unit,
    onSavePasswordLock: (password: String, biometricEnabled: Boolean, onDone: (Boolean, String) -> Unit) -> Unit,
    onSavePatternLock: (dots: List<Int>, biometricEnabled: Boolean, onDone: (Boolean, String) -> Unit) -> Unit,
    onSaveBiometricOnlyLock: (onDone: (Boolean, String) -> Unit) -> Unit,
    onDisableWalletLock: () -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onSaveContact: (id: Long, name: String, address: String, note: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onDeleteContact: (Long) -> Unit,
    onOpenSecurityAudit: () -> Unit,
    onOpenPayout: () -> Unit,
    onOpenWalletsMenu: () -> Unit,
    onSaveContactSheetUrl: (String, (Boolean, String) -> Unit) -> Unit,
    onSubmitContactMessage: (
        sheetUrl: String,
        name: String,
        contact: String,
        message: String,
        onResult: (Result<ContactSubmitResult>) -> Unit,
    ) -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showCurrencySheet by remember { mutableStateOf(false) }
    var showLockSetupSheet by remember { mutableStateOf(false) }
    var showContactsSheet by remember { mutableStateOf(false) }
    var showCoffeeSheet by remember { mutableStateOf(false) }
    var showAboutNemSheet by remember { mutableStateOf(false) }
    var showContactUsSheet by remember { mutableStateOf(false) }

    val currentLang = remember(uiState.preferences.languageCode) {
        WorldCatalog.findLanguage(uiState.preferences.languageCode)
    }
    val currentCurrency = remember(uiState.preferences.fiatCurrencyCode) {
        WorldCatalog.buildCurrency(uiState.preferences.fiatCurrencyCode)
    }
    val balanceXem = (uiState.activeWallet?.balanceMicro ?: 0L) / 1_000_000.0
    val lockPrefs = uiState.preferences
    val lockStatusLabel = remember(lockPrefs.walletLockEnabled, lockPrefs.walletLockType, lockPrefs.lockBiometricEnabled) {
        if (!lockPrefs.walletLockEnabled) {
            "Nonaktif • Ketuk untuk aktifkan Pola, Sidik Jari, atau Password"
        } else {
            val base = when (lockPrefs.walletLockType) {
                "PATTERN" -> "Pola"
                "BIOMETRIC" -> "Sidik Jari"
                else -> "Password"
            }
            val bioExtra = if (lockPrefs.lockBiometricEnabled && lockPrefs.walletLockType != "BIOMETRIC") " + Sidik Jari" else ""
            "Aktif ($base$bioExtra)${if (lockPrefs.autoLockOnBackground) " • Kunci otomatis" else ""}"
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                }
                Text(
                    text = strings.settings,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Dedicated Wallet Menu card
        item {
            SettingsActionCard(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "Menu Wallet (${uiState.wallets.size})",
                subtitle = "Kelola daftar wallet, edit nama wallet, ganti aktif, atau tambah wallet baru",
                modifier = Modifier.testTag("settings_wallets_menu_card"),
                onClick = onOpenWalletsMenu,
            )
        }

        // Wallet Lock Card (Pattern / Fingerprint / Password)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_wallet_lock_card"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (lockPrefs.walletLockEnabled) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showLockSetupSheet = true }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (lockPrefs.walletLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (lockPrefs.walletLockEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Kunci Wallet",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                InfoTag(
                                    text = if (lockPrefs.walletLockEnabled) "AKTIF" else "MATI",
                                    containerColor = if (lockPrefs.walletLockEnabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (lockPrefs.walletLockEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            Text(
                                text = lockStatusLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showLockSetupSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_configure_lock_btn"),
                        ) {
                            Text(if (lockPrefs.walletLockEnabled) "Ubah Kunci" else "Atur Kunci")
                        }
                        if (lockPrefs.walletLockEnabled) {
                            OutlinedButton(
                                onClick = onLockNow,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("settings_lock_now_btn"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kunci Sekarang")
                            }
                        }
                    }
                }
            }
        }

        // Theme Mode Selector (Dark / Light / System)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Mode Tema Tampilan",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Pilih Mode Gelap, Mode Terang, atau ikuti tema perangkat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("DARK", "Gelap", Icons.Rounded.DarkMode),
                            Triple("LIGHT", "Terang", Icons.Rounded.LightMode),
                            Triple("SYSTEM", "Sistem", Icons.Rounded.BrightnessAuto),
                        ).forEach { (mode, label, icon) ->
                            val selected = uiState.preferences.themeMode.equals(mode, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectThemeMode(mode) },
                                label = { Text(label) },
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("theme_mode_chip_${mode.lowercase(Locale.US)}"),
                            )
                        }
                    }
                }
            }
        }

        // Contacts Card
        item {
            SettingsActionCard(
                icon = Icons.Rounded.Contacts,
                title = "Kontak Wallet (${uiState.contacts.size})",
                subtitle = "Simpan alamat pengirim atau penerima untuk kirim XEM lebih cepat & aman",
                modifier = Modifier.testTag("settings_contacts_card"),
                onClick = { showContactsSheet = true },
            )
        }

        item {
            val langSubtitle = if (uiState.preferences.followDeviceLanguage) {
                "${currentLang.nativeName} • ${strings.followDeviceLang}"
            } else {
                "${currentLang.nativeName} (${currentLang.englishName}) • ${WorldCatalog.languages.size}+ bahasa dunia"
            }
            SettingsActionCard(
                icon = Icons.Rounded.Language,
                title = strings.language,
                subtitle = langSubtitle,
                modifier = Modifier.testTag("settings_language_card"),
                onClick = { showLanguageSheet = true },
            )
        }

        item {
            SettingsActionCard(
                icon = Icons.Rounded.CurrencyExchange,
                title = strings.currency,
                subtitle = "${currentCurrency.code} (${currentCurrency.symbol}) — ${currentCurrency.name}",
                modifier = Modifier.testTag("settings_currency_card"),
                onClick = { showCurrencySheet = true },
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        Icons.Rounded.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.screenShield,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Blokir screenshot & perekaman layar pada frasa kata dan kunci rahasia",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.preferences.screenShieldEnabled,
                        onCheckedChange = onToggleScreenShield,
                        modifier = Modifier.testTag("screen_shield_switch"),
                    )
                }
            }
        }

        // Transaction Notifications Card (Incoming & Outgoing with Sound & Logo)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tx_notifications_card"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (uiState.preferences.txNotificationsEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(24.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notifikasi Koin Masuk & Kirim",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Tampilkan banner dengan logo NEM saat menerima atau mengirim XEM",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.preferences.txNotificationsEnabled,
                            onCheckedChange = onToggleTxNotifications,
                            modifier = Modifier.testTag("tx_notifications_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = if (uiState.preferences.txNotificationsEnabled && uiState.preferences.txNotificationSoundEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Suara Notifikasi",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Putar suara & getar untuk setiap transaksi baru",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.preferences.txNotificationSoundEnabled,
                            enabled = uiState.preferences.txNotificationsEnabled,
                            onCheckedChange = onToggleTxNotificationSound,
                            modifier = Modifier.testTag("tx_notification_sound_switch"),
                        )
                    }

                    OutlinedButton(
                        onClick = onSendTestNotification,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("test_tx_notification_btn"),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Tes Notifikasi dengan Suara & Logo")
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Jaringan Blockchain NEM",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("MAINNET", "TESTNET").forEach { net ->
                            FilterChip(
                                selected = uiState.preferences.selectedNetwork == net,
                                onClick = { onSelectNetwork(net) },
                                label = { Text(net) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            )
                        }
                    }
                }
            }
        }

        item {
            SettingsActionCard(
                icon = Icons.Rounded.Shield,
                title = strings.securityAudit,
                subtitle = "11 pengujian mendalam: Kyber-1024, Dilithium-3, Keystore, BIP-39, Higiene & Backup PQ",
                modifier = Modifier.testTag("settings_security_audit_card"),
                onClick = onOpenSecurityAudit,
            )
        }

        item {
            SettingsActionCard(
                icon = Icons.Rounded.Payments,
                title = "${strings.payout} & Reward Node",
                subtitle = "Kelola payout harvesting node & sinkronisasi paralel",
                modifier = Modifier.testTag("settings_payout_card"),
                onClick = onOpenPayout,
            )
        }

        item {
            SettingsActionCard(
                icon = Icons.Rounded.Info,
                title = strings.aboutNem,
                subtitle = "Smart Asset System (Namespaces, Mosaics, Multisig, Apostille), ketahanan kuantum & kelebihan XEM",
                modifier = Modifier.testTag("settings_about_nem_card"),
                onClick = { showAboutNemSheet = true },
            )
        }

        item {
            SettingsActionCard(
                icon = Icons.Rounded.Feedback,
                title = strings.contactUs,
                subtitle = "Kirim pesan, saran, atau laporan kendala langsung dari aplikasi",
                modifier = Modifier.testTag("settings_contact_us_card"),
                onClick = { showContactUsSheet = true },
            )
        }

        // App Auto-Update Checker Card (GitHub Releases HTTPS)
        item {
            val updateInfo = uiState.updateInfo
            val hasUpdate = updateInfo?.hasUpdate == true
            val badgeText = when {
                uiState.isCheckingUpdate -> "MEMERIKSA"
                hasUpdate -> "UPDATE BARU"
                updateInfo != null -> "TERBARU"
                else -> "v${BuildConfig.VERSION_NAME}"
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_app_update_card"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (hasUpdate) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Update Aplikasi",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                InfoTag(
                                    text = badgeText,
                                    containerColor = if (hasUpdate) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (hasUpdate) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            Text(
                                text = "Versi terpasang: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cek Update Otomatis",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Periksa rilis terbaru GitHub setiap kali wallet dibuka",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.preferences.autoCheckUpdatesEnabled,
                            onCheckedChange = onToggleAutoCheckUpdates,
                            modifier = Modifier.testTag("auto_check_updates_switch"),
                        )
                    }

                    if (updateInfo != null && hasUpdate) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Tersedia: ${updateInfo.releaseTitle} (v${updateInfo.latestVersion})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (updateInfo.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = updateInfo.releaseNotes.take(260),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Button(
                                    onClick = {
                                        val targetUrl = updateInfo.apkDownloadUrl ?: updateInfo.releasePageUrl
                                        val valid = AppUpdateChecker.validateGithubHttpsUrl(targetUrl)
                                        valid.fold(
                                            onSuccess = { url ->
                                                runCatching {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                                        addCategory(Intent.CATEGORY_BROWSABLE)
                                                    }
                                                    context.startActivity(intent)
                                                }.onFailure {
                                                    onNotify("Tidak dapat membuka browser untuk mengunduh pembaruan.")
                                                }
                                            },
                                            onFailure = { err ->
                                                onNotify(err.message ?: "URL pembaruan tidak valid.")
                                            },
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("download_app_update_btn"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Unduh Update v${updateInfo.latestVersion}")
                                }
                            }
                        }
                    } else if (updateInfo != null) {
                        Text(
                            text = "Anda sudah memakai versi terbaru (v${updateInfo.currentVersion}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else if (!uiState.updateError.isNullOrBlank()) {
                        Text(
                            text = uiState.updateError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    OutlinedButton(
                        onClick = onCheckForUpdate,
                        enabled = !uiState.isCheckingUpdate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("check_app_update_btn"),
                    ) {
                        if (uiState.isCheckingUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Memeriksa Pembaruan…")
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Cek Update Sekarang")
                        }
                    }

                    Text(
                        text = "Cara update di HP: Aktifkan Cek Update Otomatis. Saat rilis baru tersedia di GitHub, ketuk tombol Unduh Update → buka file APK yang selesai diunduh (izinkan install dari browser jika diminta Android). Data wallet tetap aman selama APK memakai kunci yang sama.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Voluntary Coffee Support (replaces mandatory service fee)
        item {
            CoffeeSupportBannerCard(onClick = { showCoffeeSheet = true })
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showLockSetupSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLockSetupSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            LockSetupSheetContent(
                prefs = uiState.preferences,
                onSavePassword = onSavePasswordLock,
                onSavePattern = onSavePatternLock,
                onSaveBiometricOnly = onSaveBiometricOnlyLock,
                onDisableLock = onDisableWalletLock,
                onToggleAutoLock = onToggleAutoLock,
                onClose = { showLockSetupSheet = false },
            )
        }
    }

    if (showContactsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showContactsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ContactsSheetContent(
                contacts = uiState.contacts,
                onSaveContact = onSaveContact,
                onDeleteContact = onDeleteContact,
                onNotify = onNotify,
            )
        }
    }

    if (showCoffeeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCoffeeSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            CoffeeSupportSheetContent(
                onNotify = onNotify,
                onClose = { showCoffeeSheet = false },
            )
        }
    }

    if (showAboutNemSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAboutNemSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            AboutNemSheetContent(onClose = { showAboutNemSheet = false })
        }
    }

    if (showContactUsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showContactUsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            ContactUsSheetContent(
                savedSheetUrl = uiState.preferences.contactSheetUrl,
                onSaveSheetUrl = onSaveContactSheetUrl,
                onSubmitMessage = onSubmitContactMessage,
                onNotify = onNotify,
                onClose = { showContactUsSheet = false },
            )
        }
    }

    if (showLanguageSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLanguageSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            WorldLanguagePickerSheet(
                selectedCode = uiState.preferences.languageCode,
                followDeviceLanguage = uiState.preferences.followDeviceLanguage,
                onSelect = { code ->
                    onSelectLanguage(code)
                    showLanguageSheet = false
                },
            )
        }
    }

    if (showCurrencySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCurrencySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            AllCurrenciesSheetContent(
                market = uiState.market,
                selectedCurrencyCode = uiState.preferences.fiatCurrencyCode,
                balanceXem = balanceXem,
                onSelectCurrency = { code ->
                    onSelectCurrency(code)
                    showCurrencySheet = false
                },
            )
        }
    }
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WorldLanguagePickerSheet(
    selectedCode: String,
    followDeviceLanguage: Boolean,
    onSelect: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    val deviceLang = remember { WorldCatalog.findLanguage(WorldCatalog.resolveDeviceLanguageCode()) }
    val filtered = remember(query) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) WorldCatalog.languages
        else WorldCatalog.languages.filter {
            it.nativeName.lowercase(Locale.US).contains(q) ||
                it.englishName.lowercase(Locale.US).contains(q) ||
                it.code.lowercase(Locale.US).contains(q) ||
                it.region.lowercase(Locale.US).contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "${strings.language} (${WorldCatalog.languages.size}+)",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Cari Indonesia, English, العربية, 日本語, Español…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("language_search_input"),
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (query.isBlank()) {
                item(key = "SYSTEM") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect("SYSTEM") }
                            .testTag("language_option_system"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (followDeviceLanguage) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (followDeviceLanguage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.followDeviceLang,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (followDeviceLanguage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Terdeteksi: ${deviceLang.nativeName} (${deviceLang.englishName})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (followDeviceLanguage) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            items(filtered, key = { it.code }) { lang ->
                val selected = !followDeviceLanguage && lang.code.equals(selectedCode, ignoreCase = true)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(lang.code) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${lang.englishName} • ${lang.region}${if (lang.isRtl) " • RTL" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selected) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
