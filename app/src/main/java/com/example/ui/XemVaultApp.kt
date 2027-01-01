package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.LocalizedStrings
import com.example.core.i18n.WorldCatalog
import com.example.ui.components.WalletLockGateScreen
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.NemHubScreen
import com.example.ui.screens.NodesScreen
import com.example.ui.screens.PayoutScreen
import com.example.ui.screens.SecurityAuditScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TradingScreen
import com.example.ui.screens.TransferScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.screens.WalletsScreen

private enum class VaultDestination(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    WALLET(Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet"),
    NODES(Icons.Rounded.Dns, Icons.Outlined.Dns, "nav_nodes"),
    TRADING(Icons.Rounded.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_trading"),
    TRANSFER(Icons.Rounded.SwapHoriz, Icons.Outlined.SwapHoriz, "nav_transfer"),
    ECOSYSTEM(Icons.Rounded.Widgets, Icons.Outlined.Widgets, "nav_ecosystem"),
    ABOUT(Icons.Rounded.Info, Icons.Outlined.Info, "nav_about"),
}

private fun VaultDestination.labelFor(s: AppStrings): String = when (this) {
    VaultDestination.WALLET -> s.navHome
    VaultDestination.NODES -> s.navNodes
    VaultDestination.TRADING -> s.navTrading
    VaultDestination.TRANSFER -> s.navSend
    VaultDestination.ECOSYSTEM -> s.navFeatures
    VaultDestination.ABOUT -> s.navAbout
}

private enum class VaultSubScreen { NONE, WALLETS, SETTINGS, SECURITY_AUDIT, PAYOUT }

@Composable
fun XemVaultApp(
    viewModel: XemViewModel,
    ecoViewModel: NemEcosystemViewModel,
    tradingViewModel: ExchangeTradingViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tradingUiState by tradingViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(VaultDestination.WALLET) }
    var subScreen by remember { mutableStateOf(VaultSubScreen.NONE) }
    var transferInitialTab by remember { mutableIntStateOf(0) }
    var isUnlocked by rememberSaveable { mutableStateOf(false) }
    var auditIsAutoGate by rememberSaveable { mutableStateOf(false) }
    var autoAuditRequestedAtMs by rememberSaveable { mutableLongStateOf(0L) }
    var pendingAutoAuditOnResume by rememberSaveable { mutableStateOf(false) }
    var initialAutoAuditShown by rememberSaveable { mutableStateOf(false) }
    var explorerTargetTxHash by remember { mutableStateOf<String?>(null) }
    var explorerOpenKey by remember { mutableLongStateOf(0L) }
    val openTxInExplorer: (String) -> Unit = { txHash ->
        explorerTargetTxHash = txHash
        explorerOpenKey += 1L
        subScreen = VaultSubScreen.NONE
        currentTab = VaultDestination.ECOSYSTEM
    }

    val langMeta = remember(uiState.preferences.languageCode) {
        WorldCatalog.findLanguage(uiState.preferences.languageCode)
    }
    val localizedStrings = remember(uiState.preferences.languageCode) {
        LocalizedStrings.forLanguage(uiState.preferences.languageCode)
    }
    val layoutDir = if (langMeta.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    var requestedNotifPermOnce by rememberSaveable { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            viewModel.emitMessage("Izin notifikasi ditolak. Aktifkan di Pengaturan HP untuk menerima notifikasi suara.")
        }
    }

    val testNotifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.sendTestNotification()
        } else {
            viewModel.emitMessage("Izin notifikasi diperlukan untuk menampilkan tes notifikasi.")
        }
    }

    LaunchedEffect(uiState.preferences.txNotificationsEnabled) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            uiState.preferences.txNotificationsEnabled &&
            !requestedNotifPermOnce
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestedNotifPermOnce = true
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var checkedUpdateOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(uiState.preferences.autoCheckUpdatesEnabled, isUnlocked, uiState.preferences.walletLockEnabled) {
        if (
            uiState.preferences.autoCheckUpdatesEnabled &&
            (!uiState.preferences.walletLockEnabled || isUnlocked) &&
            !checkedUpdateOnce
        ) {
            checkedUpdateOnce = true
            viewModel.checkForAppUpdate(silent = true)
        }
    }

    // Auto-run Security Audit on initial wallet open when unlocked (or lock disabled)
    LaunchedEffect(uiState.preferences.walletLockEnabled, isUnlocked) {
        if ((!uiState.preferences.walletLockEnabled || isUnlocked) && !initialAutoAuditShown) {
            initialAutoAuditShown = true
            auditIsAutoGate = true
            autoAuditRequestedAtMs = System.currentTimeMillis()
            subScreen = VaultSubScreen.SECURITY_AUDIT
            viewModel.runDeepSecurityAudit(silent = true)
        }
    }

    // Automatically enter Wallet (Dompet) when auto-gate security audit reaches 100/100 with zero failures
    LaunchedEffect(subScreen, auditIsAutoGate, uiState.isAuditing, uiState.auditReport, autoAuditRequestedAtMs) {
        val report = uiState.auditReport
        if (
            subScreen == VaultSubScreen.SECURITY_AUDIT &&
            auditIsAutoGate &&
            !uiState.isAuditing &&
            report != null &&
            report.testedAtMs >= autoAuditRequestedAtMs &&
            report.score >= 100 &&
            report.failCount == 0
        ) {
            auditIsAutoGate = false
            subScreen = VaultSubScreen.NONE
            currentTab = VaultDestination.WALLET
        }
    }

    // Auto-lock & flag Security Audit when app returns from background
    DisposableEffect(
        lifecycleOwner,
        uiState.preferences.walletLockEnabled,
        uiState.preferences.autoLockOnBackground,
        isUnlocked,
    ) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    pendingAutoAuditOnResume = true
                    if (uiState.preferences.walletLockEnabled && uiState.preferences.autoLockOnBackground) {
                        isUnlocked = false
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (pendingAutoAuditOnResume) {
                        pendingAutoAuditOnResume = false
                        if (!uiState.preferences.walletLockEnabled || isUnlocked) {
                            auditIsAutoGate = true
                            autoAuditRequestedAtMs = System.currentTimeMillis()
                            subScreen = VaultSubScreen.SECURITY_AUDIT
                            viewModel.runDeepSecurityAudit(silent = true)
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Dynamically apply FLAG_SECURE anti-screenshot shield based on user preference
    LaunchedEffect(uiState.preferences.screenShieldEnabled) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        if (uiState.preferences.screenShieldEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides localizedStrings,
        LocalLayoutDirection provides layoutDir,
    ) {
        if (uiState.preferences.walletLockEnabled && !isUnlocked) {
            WalletLockGateScreen(
                prefs = uiState.preferences,
                onUnlocked = {
                    isUnlocked = true
                    pendingAutoAuditOnResume = false
                    initialAutoAuditShown = true
                    auditIsAutoGate = true
                    autoAuditRequestedAtMs = System.currentTimeMillis()
                    subScreen = VaultSubScreen.SECURITY_AUDIT
                    viewModel.runDeepSecurityAudit(silent = true)
                },
            )
            return@CompositionLocalProvider
        }

        if (subScreen == VaultSubScreen.NONE && currentTab != VaultDestination.WALLET) {
            BackHandler { currentTab = VaultDestination.WALLET }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && subScreen == VaultSubScreen.NONE) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            VaultDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                val destLabel = dest.labelFor(localizedStrings)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = destLabel,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = destLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.tag),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                ) {
                    if (useRail && subScreen == VaultSubScreen.NONE) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            VaultDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                val destLabel = dest.labelFor(localizedStrings)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = destLabel,
                                        )
                                    },
                                    label = { Text(destLabel) },
                                    modifier = Modifier.testTag(dest.tag),
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }

                    when (subScreen) {
                        VaultSubScreen.WALLETS -> WalletsScreen(
                            uiState = uiState,
                            onBack = { subScreen = VaultSubScreen.NONE },
                            onSwitchWallet = { address ->
                                viewModel.switchWallet(address)
                                auditIsAutoGate = true
                                autoAuditRequestedAtMs = System.currentTimeMillis()
                                subScreen = VaultSubScreen.SECURITY_AUDIT
                            },
                            onRenameWallet = viewModel::renameWallet,
                            onDeleteWallet = viewModel::deleteWallet,
                            onAddWalletWithSecurity = viewModel::addWalletWithSecurity,
                            onNotify = viewModel::emitMessage,
                        )

                        VaultSubScreen.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            onBack = { subScreen = VaultSubScreen.NONE },
                            onSelectLanguage = viewModel::setLanguage,
                            onSelectCurrency = viewModel::setFiatCurrency,
                            onSelectThemeMode = viewModel::setThemeMode,
                            onToggleScreenShield = viewModel::setScreenShield,
                            onToggleTxNotifications = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                                viewModel.setTxNotificationsEnabled(enabled)
                            },
                            onToggleTxNotificationSound = viewModel::setTxNotificationSoundEnabled,
                            onSendTestNotification = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.sendTestNotification()
                                    } else {
                                        testNotifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    viewModel.sendTestNotification()
                                }
                            },
                            onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdatesEnabled,
                            onCheckForUpdate = { viewModel.checkForAppUpdate(silent = false) },
                            onSelectNetwork = viewModel::selectNetwork,
                            onSavePasswordLock = { password, bio, onDone ->
                                viewModel.enablePasswordLock(password, bio) { ok, msg ->
                                    if (ok) isUnlocked = true
                                    onDone(ok, msg)
                                }
                            },
                            onSavePatternLock = { dots, bio, onDone ->
                                viewModel.enablePatternLock(dots, bio) { ok, msg ->
                                    if (ok) isUnlocked = true
                                    onDone(ok, msg)
                                }
                            },
                            onSaveBiometricOnlyLock = { onDone ->
                                viewModel.enableBiometricOnlyLock { ok, msg ->
                                    if (ok) isUnlocked = true
                                    onDone(ok, msg)
                                }
                            },
                            onDisableWalletLock = {
                                viewModel.disableWalletLock()
                                isUnlocked = false
                            },
                            onToggleAutoLock = viewModel::setAutoLockOnBackground,
                            onLockNow = { isUnlocked = false },
                            onSaveContact = viewModel::saveContact,
                            onDeleteContact = viewModel::deleteContact,
                            onOpenSecurityAudit = {
                                auditIsAutoGate = false
                                subScreen = VaultSubScreen.SECURITY_AUDIT
                            },
                            onOpenPayout = { subScreen = VaultSubScreen.PAYOUT },
                            onOpenWalletsMenu = { subScreen = VaultSubScreen.WALLETS },
                            onSaveContactSheetUrl = viewModel::saveContactSheetUrl,
                            onSubmitContactMessage = viewModel::submitContactMessage,
                            onNotify = viewModel::emitMessage,
                        )

                        VaultSubScreen.SECURITY_AUDIT -> SecurityAuditScreen(
                            uiState = uiState,
                            isAutoGate = auditIsAutoGate,
                            onBack = {
                                auditIsAutoGate = false
                                subScreen = VaultSubScreen.NONE
                            },
                            onRunAudit = { viewModel.runDeepSecurityAudit(silent = false) },
                            onPreparePqBackup = viewModel::preparePostQuantumBackup,
                            onConfirmPqBackup = viewModel::confirmPostQuantumBackup,
                            onConvertToWatchOnly = viewModel::convertWalletToWatchOnly,
                            onAddWalletWithSecurity = viewModel::addWalletWithSecurity,
                            onNotify = viewModel::emitMessage,
                        )

                        VaultSubScreen.PAYOUT -> {
                            BackHandler { subScreen = VaultSubScreen.NONE }
                            PayoutScreen(
                                uiState = uiState,
                                onToggleParallelSync = viewModel::toggleParallelSync,
                                onSetSyncInterval = viewModel::setSyncIntervalSeconds,
                                onSyncPayoutsNow = viewModel::syncPayoutRulesNow,
                                onAddPayoutRule = viewModel::addPayoutRule,
                                onToggleRuleAutoSync = viewModel::togglePayoutAutoSync,
                                onDeleteRule = viewModel::deletePayoutRule,
                                onNotify = viewModel::emitMessage,
                            )
                        }

                        VaultSubScreen.NONE -> when (currentTab) {
                            VaultDestination.WALLET -> WalletScreen(
                                uiState = uiState,
                                onNavigateToNodes = { currentTab = VaultDestination.NODES },
                                onNavigateToTransfer = { tabIdx ->
                                    transferInitialTab = tabIdx
                                    currentTab = VaultDestination.TRANSFER
                                },
                                onNavigateToPayout = { subScreen = VaultSubScreen.PAYOUT },
                                onNavigateToSettings = { subScreen = VaultSubScreen.SETTINGS },
                                onNavigateToSecurityAudit = {
                                    auditIsAutoGate = false
                                    subScreen = VaultSubScreen.SECURITY_AUDIT
                                },
                                onRefreshSync = { viewModel.scanNodesAndSync(silent = false) },
                                onRefreshPrices = { viewModel.refreshMarketPrices(silent = false) },
                                onSelectCurrency = viewModel::setFiatCurrency,
                                onAddWalletWithSecurity = viewModel::addWalletWithSecurity,
                                onSwitchWallet = { address ->
                                    viewModel.switchWallet(address)
                                    auditIsAutoGate = true
                                    autoAuditRequestedAtMs = System.currentTimeMillis()
                                    subScreen = VaultSubScreen.SECURITY_AUDIT
                                },
                                onRenameWallet = viewModel::renameWallet,
                                onDeleteWallet = viewModel::deleteWallet,
                                onOpenWalletsMenu = { subScreen = VaultSubScreen.WALLETS },
                                onSaveContact = viewModel::saveContact,
                                onDeleteContact = viewModel::deleteContact,
                                onLockNow = { isUnlocked = false },
                                onCopyMessage = viewModel::emitMessage,
                                onOpenTxInExplorer = openTxInExplorer,
                            )

                            VaultDestination.NODES -> NodesScreen(
                                uiState = uiState,
                                onToggleAutoNode = viewModel::toggleAutoNode,
                                onScanNodes = { viewModel.scanNodesAndSync(silent = false) },
                                onDiscoverFromNemScan = viewModel::discoverNodesFromNemScan,
                                onSelectNetwork = viewModel::selectNetwork,
                                onSelectNode = viewModel::selectNode,
                                onAddCustomNode = viewModel::addCustomNode,
                                onDeleteCustomNode = viewModel::deleteCustomNode,
                                onPingNode = viewModel::pingNode,
                            )

                            VaultDestination.TRADING -> TradingScreen(
                                uiState = tradingUiState,
                                vaultPrefs = uiState.preferences,
                                onSelectExchange = tradingViewModel::selectExchange,
                                onSelectSymbol = tradingViewModel::selectSymbol,
                                onSelectTimeframe = tradingViewModel::selectTimeframe,
                                onRefreshMarket = { silent -> tradingViewModel.refreshMarket(silent = silent) },
                                onToggleAutoRefresh = tradingViewModel::toggleAutoRefresh,
                                onRefreshAccount = tradingViewModel::refreshAccountIfConnected,
                                onRefreshPublicIp = tradingViewModel::refreshPublicIp,
                                onSaveApiCredentials = tradingViewModel::saveApiCredentials,
                                onClearApiCredentials = tradingViewModel::clearApiCredentials,
                                onSubmitOrder = tradingViewModel::submitOrder,
                                onCancelOrder = tradingViewModel::cancelOrder,
                                onSaveQuickPassword = { password, onDone ->
                                    viewModel.enablePasswordLock(password, biometricEnabled = true) { ok, msg ->
                                        if (ok) isUnlocked = true
                                        onDone(ok, msg)
                                    }
                                },
                                onNotify = viewModel::emitMessage,
                            )

                            VaultDestination.TRANSFER -> TransferScreen(
                                uiState = uiState,
                                initialTab = transferInitialTab,
                                onSendXem = viewModel::sendXemTransfer,
                                onSignOffline = viewModel::signTransferOffline,
                                onBroadcastSignedTx = viewModel::broadcastSignedTransaction,
                                onFetchNetworkTime = viewModel::fetchNetworkTimeSeconds,
                                onSaveContact = viewModel::saveContact,
                                onDeleteContact = viewModel::deleteContact,
                                onSaveQuickPassword = { password, onDone ->
                                    viewModel.enablePasswordLock(password, biometricEnabled = true) { ok, msg ->
                                        if (ok) isUnlocked = true
                                        onDone(ok, msg)
                                    }
                                },
                                onNavigateToNodes = { currentTab = VaultDestination.NODES },
                                onNavigateToDashboardActivity = {
                                    subScreen = VaultSubScreen.NONE
                                    currentTab = VaultDestination.WALLET
                                },
                                onOpenTxInExplorer = openTxInExplorer,
                                onNotify = viewModel::emitMessage,
                            )

                            VaultDestination.ECOSYSTEM -> NemHubScreen(
                                uiState = uiState,
                                ecoViewModel = ecoViewModel,
                                openExplorerRequestKey = explorerOpenKey,
                                explorerTargetTxHash = explorerTargetTxHash,
                                onExplorerTxConsumed = { explorerTargetTxHash = null },
                                onNavigateToPayout = { subScreen = VaultSubScreen.PAYOUT },
                                onNotify = viewModel::emitMessage,
                            )

                            VaultDestination.ABOUT -> AboutScreen(
                                uiState = uiState,
                                onOpenSecurityAudit = {
                                    auditIsAutoGate = false
                                    subScreen = VaultSubScreen.SECURITY_AUDIT
                                },
                                onNotify = viewModel::emitMessage,
                            )
                        }
                    }
                }
            }
        }
    }
}
