package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.LocalAppStrings
import com.example.core.network.ExchangeId
import com.example.ui.TradingUiState
import com.example.ui.components.ExchangeCandlestickCard
import com.example.ui.components.ExchangeThemeSpec
import com.example.ui.components.ExchangeTickerHeader
import com.example.ui.components.GateIoVerticalOrderBook
import com.example.ui.components.InfoTag
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.PercentFillRow
import com.example.ui.components.PoloniexHorizontalOrderBook
import com.example.ui.components.RecentTradesPanel
import com.example.ui.components.copyToClipboard
import com.example.ui.components.exchangeThemeFor
import com.example.ui.components.formatPriceShort
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorDark
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradingScreen(
    uiState: TradingUiState,
    onSelectExchange: (ExchangeId) -> Unit,
    onSelectSymbol: (String) -> Unit,
    onSelectTimeframe: (String) -> Unit = {},
    onRefreshMarket: (silent: Boolean) -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit = {},
    onRefreshAccount: () -> Unit,
    onRefreshPublicIp: () -> Unit,
    onSaveApiCredentials: (ExchangeId, String, String, (Boolean, String) -> Unit) -> Unit,
    onClearApiCredentials: (ExchangeId) -> Unit,
    onSubmitOrder: (side: String, type: String, price: String?, quantity: String, (Boolean, String) -> Unit) -> Unit,
    onCancelOrder: (String) -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val exTheme = remember(uiState.selectedExchange) { exchangeThemeFor(uiState.selectedExchange) }
    val clockFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    var showApiSheet by remember { mutableStateOf(false) }
    var orderSide by remember { mutableStateOf("BUY") }
    var orderType by remember { mutableStateOf("LIMIT") }
    var priceInput by remember { mutableStateOf("") }
    var qtyInput by remember { mutableStateOf("") }
    var showConfirmOrder by remember { mutableStateOf(false) }
    var bottomTabIndex by remember { mutableIntStateOf(0) } // 0=Open Orders, 1=Balances, 2=Recent Trades

    // Live web-exchange-style polling while Trading screen is visible
    LaunchedEffect(uiState.autoRefreshEnabled, uiState.selectedExchange, uiState.selectedSymbol) {
        while (uiState.autoRefreshEnabled) {
            delay(10_000L)
            onRefreshMarket(true)
        }
    }

    val quickPairs = remember { listOf("XEM_USDT", "BTC_USDT", "ETH_USDT", "XEM_BTC") }
    val baseAsset = uiState.selectedSymbol.substringBefore("_")
    val quoteAsset = uiState.selectedSymbol.substringAfter("_")
    val availableBase = remember(uiState.balances, baseAsset) {
        uiState.balances.firstOrNull { it.currency.equals(baseAsset, ignoreCase = true) }?.available?.toDoubleOrNull() ?: 0.0
    }
    val availableQuote = remember(uiState.balances, quoteAsset) {
        uiState.balances.firstOrNull { it.currency.equals(quoteAsset, ignoreCase = true) }?.available?.toDoubleOrNull() ?: 0.0
    }
    val effectivePrice = priceInput.toDoubleOrNull() ?: uiState.ticker?.lastPrice?.toDoubleOrNull() ?: 0.0
    val estTotal = if (orderType == "LIMIT" && effectivePrice > 0.0) {
        (qtyInput.toDoubleOrNull() ?: 0.0) * effectivePrice
    } else 0.0

    fun applyPercent(pct: Double) {
        if (!uiState.isCurrentExchangeConnected) {
            onNotify("Hubungkan API ${uiState.selectedExchange.label} agar persentase saldo otomatis terisi.")
            return
        }
        val computed = if (orderSide == "BUY") {
            if (orderType == "MARKET") availableQuote * pct
            else if (effectivePrice > 0.0) (availableQuote * pct) / effectivePrice
            else 0.0
        } else {
            availableBase * pct
        }
        if (computed > 0.0) {
            qtyInput = if (computed >= 100) String.format(Locale.US, "%.2f", computed) else String.format(Locale.US, "%.5f", computed)
        } else {
            onNotify("Saldo ${if (orderSide == "BUY") quoteAsset else baseAsset} belum tersedia.")
        }
    }

    fun stepPrice(deltaSign: Int) {
        val base = effectivePrice.takeIf { it > 0.0 } ?: 0.01
        val step = when {
            base >= 1000 -> 1.0
            base >= 1 -> 0.01
            base >= 0.01 -> 0.0001
            else -> 0.000001
        }
        val next = (base + deltaSign * step).coerceAtLeast(step)
        priceInput = formatPriceShort(next)
        orderType = "LIMIT"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(exTheme.canvasColor),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Exchange-branded header with live online badge
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${exTheme.badgeTitle} Spot",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = exTheme.textPrimary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OnlineStatusBadge(
                                    online = uiState.isMarketOnline,
                                    isScanning = uiState.isLoadingMarket,
                                    latencyMs = uiState.marketLatencyMs,
                                )
                                if (uiState.lastUpdatedAtMs > 0L) {
                                    Text(
                                        text = "Sync ${clockFmt.format(Date(uiState.lastUpdatedAtMs))}",
                                        style = MonoDataText.copy(fontSize = 10.sp),
                                        color = exTheme.textMuted,
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = uiState.autoRefreshEnabled,
                                onClick = { onToggleAutoRefresh(!uiState.autoRefreshEnabled) },
                                label = { Text(if (uiState.autoRefreshEnabled) "LIVE" else "PAUSA", fontSize = 11.sp) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.Autorenew,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("trading_auto_refresh_chip"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = exTheme.buySoft,
                                    selectedLabelColor = exTheme.buyColor,
                                    selectedLeadingIconColor = exTheme.buyColor,
                                ),
                            )
                            IconButton(
                                onClick = { showApiSheet = true },
                                modifier = Modifier.testTag("trading_api_settings_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = "Atur API Key Exchange",
                                    tint = if (uiState.isCurrentExchangeConnected) exTheme.buyColor else NemGold,
                                )
                            }
                            IconButton(
                                onClick = {
                                    onRefreshMarket(false)
                                    onRefreshAccount()
                                },
                                enabled = !uiState.isLoadingMarket,
                                modifier = Modifier.testTag("trading_refresh_btn"),
                            ) {
                                if (uiState.isLoadingMarket) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = exTheme.accentColor,
                                    )
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang pasar", tint = exTheme.accentColor)
                                }
                            }
                        }
                    }

                    // Calm HTTPS & non-custodial security reassurance strip
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = exTheme.surfaceColor,
                        border = BorderStroke(1.dp, exTheme.accentColor.copy(alpha = 0.28f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = exTheme.buyColor,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Data real-time HTTPS • API Key terenkripsi lokal (AES-256-GCM) • Mode baca pasar aman tanpa login",
                                style = MaterialTheme.typography.labelSmall,
                                color = exTheme.textMuted,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Exchange Switcher Tabs (Poloniex / Gate.io)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(exTheme.surfaceColor)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ExchangeId.entries.forEach { ex ->
                        val spec = exchangeThemeFor(ex)
                        val selected = uiState.selectedExchange == ex
                        val connected = if (ex == ExchangeId.POLONIEX) uiState.isPoloniexConnected else uiState.isGateIoConnected
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelectExchange(ex)
                                    priceInput = ""
                                }
                                .testTag("exchange_tab_${ex.name.lowercase()}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) spec.accentSoft else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, spec.accentColor.copy(alpha = 0.7f)) else null,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = ex.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) spec.accentColor else exTheme.textMuted,
                                )
                                if (connected) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(shape = RoundedCornerShape(4.dp), color = spec.buySoft) {
                                        Text(
                                            text = "API",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                            color = spec.buyColor,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pair selector
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickPairs) { pair ->
                        FilterChip(
                            selected = uiState.selectedSymbol == pair,
                            onClick = {
                                onSelectSymbol(pair)
                                priceInput = ""
                            },
                            label = { Text(pair.replace("_", "/")) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = exTheme.surfaceColor,
                                labelColor = exTheme.textMuted,
                                selectedContainerColor = exTheme.accentSoft,
                                selectedLabelColor = exTheme.accentColor,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = uiState.selectedSymbol == pair,
                                borderColor = exTheme.borderColor,
                                selectedBorderColor = exTheme.accentColor,
                            ),
                        )
                    }
                }
            }

            // Market Ticker Header styled per exchange
            item {
                ExchangeTickerHeader(
                    theme = exTheme,
                    symbol = uiState.selectedSymbol,
                    ticker = uiState.ticker,
                )
            }

            // Live Candlestick + Volume Chart (side-by-side with Order Book on wide web-style screens)
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWideTerminal = maxWidth >= 580.dp
                    if (isWideTerminal) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(modifier = Modifier.weight(0.62f)) {
                                ExchangeCandlestickCard(
                                    theme = exTheme,
                                    candles = uiState.candles,
                                    selectedTimeframe = uiState.selectedTimeframe,
                                    isLoading = uiState.isLoadingCandles,
                                    onSelectTimeframe = onSelectTimeframe,
                                )
                            }
                            GateIoVerticalOrderBook(
                                theme = exTheme,
                                book = uiState.orderBook,
                                lastPrice = uiState.ticker?.lastPrice,
                                onSelectPrice = {
                                    priceInput = it
                                    orderType = "LIMIT"
                                },
                                modifier = Modifier.weight(0.38f),
                            )
                        }
                    } else {
                        ExchangeCandlestickCard(
                            theme = exTheme,
                            candles = uiState.candles,
                            selectedTimeframe = uiState.selectedTimeframe,
                            isLoading = uiState.isLoadingCandles,
                            onSelectTimeframe = onSelectTimeframe,
                        )
                    }
                }
            }

            // Error / IP Whitelist Alert
            if (uiState.errorMessage != null) {
                item {
                    if (uiState.isIpWhitelistError) {
                        IpWhitelistErrorCard(
                            exchangeLabel = uiState.selectedExchange.label,
                            rawError = uiState.errorMessage,
                            publicIp = uiState.publicIpAddress,
                            isRefreshing = uiState.isLoadingAccount,
                            onCopyIp = { ip ->
                                copyToClipboard(context, "IP Whitelist Exchange", ip)
                                onNotify("Alamat IP disalin: $ip")
                            },
                            onRetry = {
                                onRefreshPublicIp()
                                onRefreshAccount()
                            },
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StatusErrorDark.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            // Exchange-specific Order Book + Order Ticket Layout
            if (uiState.selectedExchange == ExchangeId.POLONIEX) {
                // POLONIEX layout: Horizontal Bids | Asks depth book above classic rectangular Spot Order Ticket
                val book = uiState.orderBook
                if (book != null && (book.asks.isNotEmpty() || book.bids.isNotEmpty())) {
                    item {
                        PoloniexHorizontalOrderBook(
                            theme = exTheme,
                            book = book,
                            onSelectPrice = {
                                priceInput = it
                                orderType = "LIMIT"
                            },
                        )
                    }
                }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = exTheme.surfaceColor,
                        border = BorderStroke(1.dp, exTheme.borderColor),
                    ) {
                        OrderTicketPanel(
                            theme = exTheme,
                            stringsBuy = strings.buy,
                            stringsSell = strings.sell,
                            symbol = uiState.selectedSymbol,
                            baseAsset = baseAsset,
                            quoteAsset = quoteAsset,
                            orderSide = orderSide,
                            orderType = orderType,
                            priceInput = priceInput,
                            qtyInput = qtyInput,
                            lastPriceHint = uiState.ticker?.lastPrice ?: "0.02",
                            availableBase = availableBase,
                            availableQuote = availableQuote,
                            estTotal = estTotal,
                            isConnected = uiState.isCurrentExchangeConnected,
                            isSubmitting = uiState.isSubmittingOrder,
                            showPriceSteppers = false,
                            onSideChange = { orderSide = it },
                            onTypeChange = { orderType = it },
                            onPriceChange = { priceInput = it },
                            onQtyChange = { qtyInput = it },
                            onStepPrice = ::stepPrice,
                            onPercentClick = ::applyPercent,
                            onConnectApi = { showApiSheet = true },
                            onSubmitClick = { showConfirmOrder = true },
                        )
                    }
                }
            } else {
                // GATE.IO layout: Side-by-Side Order Form (Left) + Vertical Depth Order Book with Spread (Right)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = exTheme.surfaceColor,
                        border = BorderStroke(1.dp, exTheme.borderColor),
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            val stacked = maxWidth < 330.dp
                            if (stacked) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    GateIoVerticalOrderBook(
                                        theme = exTheme,
                                        book = uiState.orderBook,
                                        lastPrice = uiState.ticker?.lastPrice,
                                        onSelectPrice = {
                                            priceInput = it
                                            orderType = "LIMIT"
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    OrderTicketPanel(
                                        theme = exTheme,
                                        stringsBuy = strings.buy,
                                        stringsSell = strings.sell,
                                        symbol = uiState.selectedSymbol,
                                        baseAsset = baseAsset,
                                        quoteAsset = quoteAsset,
                                        orderSide = orderSide,
                                        orderType = orderType,
                                        priceInput = priceInput,
                                        qtyInput = qtyInput,
                                        lastPriceHint = uiState.ticker?.lastPrice ?: "0.02",
                                        availableBase = availableBase,
                                        availableQuote = availableQuote,
                                        estTotal = estTotal,
                                        isConnected = uiState.isCurrentExchangeConnected,
                                        isSubmitting = uiState.isSubmittingOrder,
                                        showPriceSteppers = true,
                                        compact = true,
                                        onSideChange = { orderSide = it },
                                        onTypeChange = { orderType = it },
                                        onPriceChange = { priceInput = it },
                                        onQtyChange = { qtyInput = it },
                                        onStepPrice = ::stepPrice,
                                        onPercentClick = ::applyPercent,
                                        onConnectApi = { showApiSheet = true },
                                        onSubmitClick = { showConfirmOrder = true },
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Box(modifier = Modifier.weight(0.56f)) {
                                        OrderTicketPanel(
                                            theme = exTheme,
                                            stringsBuy = strings.buy,
                                            stringsSell = strings.sell,
                                            symbol = uiState.selectedSymbol,
                                            baseAsset = baseAsset,
                                            quoteAsset = quoteAsset,
                                            orderSide = orderSide,
                                            orderType = orderType,
                                            priceInput = priceInput,
                                            qtyInput = qtyInput,
                                            lastPriceHint = uiState.ticker?.lastPrice ?: "0.02",
                                            availableBase = availableBase,
                                            availableQuote = availableQuote,
                                            estTotal = estTotal,
                                            isConnected = uiState.isCurrentExchangeConnected,
                                            isSubmitting = uiState.isSubmittingOrder,
                                            showPriceSteppers = true,
                                            compact = true,
                                            onSideChange = { orderSide = it },
                                            onTypeChange = { orderType = it },
                                            onPriceChange = { priceInput = it },
                                            onQtyChange = { qtyInput = it },
                                            onStepPrice = ::stepPrice,
                                            onPercentClick = ::applyPercent,
                                            onConnectApi = { showApiSheet = true },
                                            onSubmitClick = { showConfirmOrder = true },
                                        )
                                    }
                                    GateIoVerticalOrderBook(
                                        theme = exTheme,
                                        book = uiState.orderBook,
                                        lastPrice = uiState.ticker?.lastPrice,
                                        onSelectPrice = {
                                            priceInput = it
                                            orderType = "LIMIT"
                                        },
                                        modifier = Modifier.weight(0.44f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Public IP Whitelist Box
            item {
                PublicIpWhitelistCard(
                    publicIp = uiState.publicIpAddress,
                    publicIpv6 = uiState.publicIpv6Address,
                    isLoading = uiState.isLoadingPublicIp,
                    errorMessage = uiState.publicIpError,
                    isWarning = uiState.isIpWhitelistError,
                    onRefresh = onRefreshPublicIp,
                    onCopy = { ip ->
                        copyToClipboard(context, "IP Whitelist Exchange", ip)
                        onNotify("Alamat IP disalin: $ip")
                    },
                )
            }

            // Bottom Tabs: Open Orders | Saldo Spot | Market Trades
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(exTheme.surfaceColor)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        "Order (${uiState.openOrders.size})",
                        "Aset (${uiState.balances.size})",
                        "Market Trades",
                    ).forEachIndexed { idx, label ->
                        val active = bottomTabIndex == idx
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { bottomTabIndex = idx },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) exTheme.elevatedColor else Color.Transparent,
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (active) exTheme.accentColor else exTheme.textMuted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            when (bottomTabIndex) {
                0 -> {
                    if (!uiState.isCurrentExchangeConnected) {
                        item {
                            Text(
                                text = "Hubungkan API Key ${uiState.selectedExchange.label} untuk melihat dan membatalkan open order.",
                                style = MaterialTheme.typography.bodySmall,
                                color = exTheme.textMuted,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    } else if (uiState.openOrders.isEmpty()) {
                        item {
                            Text(
                                text = if (uiState.isLoadingAccount) "Memuat open order…" else "Tidak ada order terbuka pada pair ini.",
                                style = MaterialTheme.typography.bodySmall,
                                color = exTheme.textMuted,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    } else {
                        items(uiState.openOrders, key = { it.orderId }) { order ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = exTheme.surfaceColor,
                                border = BorderStroke(1.dp, exTheme.borderColor),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${order.side} ${order.symbol.replace("_", "/")} (${order.type})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (order.side == "BUY") exTheme.buyColor else exTheme.sellColor,
                                        )
                                        Text(
                                            text = "Harga: ${order.price} • Jumlah: ${order.quantity}",
                                            style = MonoDataText,
                                            color = exTheme.textMuted,
                                        )
                                    }
                                    IconButton(onClick = { onCancelOrder(order.orderId) }) {
                                        Icon(Icons.Rounded.Cancel, contentDescription = "Batalkan order", tint = exTheme.sellColor)
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (!uiState.isCurrentExchangeConnected) {
                        item {
                            Text(
                                text = "Hubungkan API Key ${uiState.selectedExchange.label} untuk melihat saldo spot Anda.",
                                style = MaterialTheme.typography.bodySmall,
                                color = exTheme.textMuted,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    } else if (uiState.balances.isEmpty()) {
                        item {
                            Text(
                                text = if (uiState.isLoadingAccount) "Memuat saldo…" else "Tidak ada saldo aktif atau ketuk refresh.",
                                style = MaterialTheme.typography.bodySmall,
                                color = exTheme.textMuted,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    } else {
                        items(uiState.balances.take(15), key = { it.currency }) { bal ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = exTheme.surfaceColor,
                                border = BorderStroke(1.dp, exTheme.borderColor),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(bal.currency, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = exTheme.textPrimary)
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Tersedia: ${bal.available}", style = MonoDataText, color = exTheme.buyColor)
                                        if ((bal.locked.toDoubleOrNull() ?: 0.0) > 0.0) {
                                            Text("Terkunci: ${bal.locked}", style = MonoDataText, color = NemGold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    item {
                        RecentTradesPanel(theme = exTheme, trades = uiState.recentTrades)
                    }
                }
            }

            item { Spacer(Modifier.height(18.dp)) }
        }
    }

    if (showConfirmOrder) {
        AlertDialog(
            onDismissRequest = { showConfirmOrder = false },
            title = { Text("Konfirmasi Order Live") },
            text = {
                Text(
                    "Anda akan mengirim order REAL ke ${uiState.selectedExchange.label}:\n\n" +
                        "• Pair: ${uiState.selectedSymbol.replace("_", "/")}\n" +
                        "• Sisi: $orderSide ($orderType)\n" +
                        (if (orderType == "LIMIT") "• Harga: $priceInput\n" else "") +
                        "• Jumlah: $qtyInput\n\nLanjutkan eksekusi?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmOrder = false
                        onSubmitOrder(orderSide, orderType, priceInput.takeIf { orderType == "LIMIT" }, qtyInput) { ok, msg ->
                            onNotify(msg)
                            if (ok) qtyInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (orderSide == "BUY") exTheme.buyColor else exTheme.sellColor,
                        contentColor = ObsidianBackground,
                    ),
                ) { Text("Eksekusi") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmOrder = false }) { Text("Batal") }
            },
        )
    }

    if (showApiSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showApiSheet = false },
            sheetState = sheetState,
            containerColor = SlateCard,
        ) {
            ExchangeApiSheetContent(
                exchange = uiState.selectedExchange,
                isConnected = uiState.isCurrentExchangeConnected,
                publicIp = uiState.publicIpAddress,
                publicIpv6 = uiState.publicIpv6Address,
                isLoadingPublicIp = uiState.isLoadingPublicIp,
                publicIpError = uiState.publicIpError,
                onRefreshPublicIp = onRefreshPublicIp,
                onCopyIp = { ip ->
                    copyToClipboard(context, "IP Whitelist Exchange", ip)
                    onNotify("Alamat IP disalin: $ip")
                },
                onSave = { key, secret, setError ->
                    onSaveApiCredentials(uiState.selectedExchange, key, secret) { ok, msg ->
                        if (ok) {
                            onNotify(msg)
                            showApiSheet = false
                        } else setError(msg)
                    }
                },
                onDisconnect = {
                    onClearApiCredentials(uiState.selectedExchange)
                    showApiSheet = false
                },
            )
        }
    }
}

@Composable
private fun OrderTicketPanel(
    theme: ExchangeThemeSpec,
    stringsBuy: String,
    stringsSell: String,
    symbol: String,
    baseAsset: String,
    quoteAsset: String,
    orderSide: String,
    orderType: String,
    priceInput: String,
    qtyInput: String,
    lastPriceHint: String,
    availableBase: Double,
    availableQuote: Double,
    estTotal: Double,
    isConnected: Boolean,
    isSubmitting: Boolean,
    showPriceSteppers: Boolean,
    compact: Boolean = false,
    onSideChange: (String) -> Unit,
    onTypeChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onQtyChange: (String) -> Unit,
    onStepPrice: (Int) -> Unit,
    onPercentClick: (Double) -> Unit,
    onConnectApi: () -> Unit,
    onSubmitClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(if (compact) 4.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Order Spot ${theme.badgeTitle}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = theme.textPrimary,
                )
                InfoTag(
                    text = if (isConnected) "API Aktif" else "Read-Only",
                    containerColor = if (isConnected) theme.buySoft else NemGoldDark,
                    contentColor = if (isConnected) theme.buyColor else NemGold,
                )
            }
        }

        // Buy / Sell segmented switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(theme.canvasColor)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val isBuy = orderSide == "BUY"
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSideChange("BUY") }
                    .testTag("order_side_buy"),
                shape = RoundedCornerShape(6.dp),
                color = if (isBuy) theme.buyColor else Color.Transparent,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = stringsBuy,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (isBuy) ObsidianBackground else theme.textMuted,
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSideChange("SELL") }
                    .testTag("order_side_sell"),
                shape = RoundedCornerShape(6.dp),
                color = if (!isBuy) theme.sellColor else Color.Transparent,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = stringsSell,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (!isBuy) Color.White else theme.textMuted,
                    )
                }
            }
        }

        // LIMIT / MARKET selector
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("LIMIT", "MARKET").forEach { type ->
                FilterChip(
                    selected = orderType == type,
                    onClick = { onTypeChange(type) },
                    label = { Text(type, fontSize = 11.sp) },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = theme.canvasColor,
                        labelColor = theme.textMuted,
                        selectedContainerColor = theme.accentSoft,
                        selectedLabelColor = theme.accentColor,
                    ),
                )
            }
        }

        if (orderType == "LIMIT") {
            if (showPriceSteppers) {
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = onPriceChange,
                    label = { Text("Harga ($quoteAsset)", fontSize = 11.sp) },
                    placeholder = { Text(lastPriceHint) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    leadingIcon = {
                        IconButton(onClick = { onStepPrice(-1) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Kurangi harga", tint = theme.textMuted, modifier = Modifier.size(16.dp))
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = { onStepPrice(1) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Tambah harga", tint = theme.textMuted, modifier = Modifier.size(16.dp))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("order_price_input"),
                )
            } else {
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = onPriceChange,
                    label = { Text("Harga ($quoteAsset)") },
                    placeholder = { Text(lastPriceHint) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("order_price_input"),
                )
            }
        }

        OutlinedTextField(
            value = qtyInput,
            onValueChange = onQtyChange,
            label = {
                Text(
                    text = if (orderType == "MARKET" && orderSide == "BUY") "Total ($quoteAsset)" else "Jumlah ($baseAsset)",
                    fontSize = 11.sp,
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("order_qty_input"),
        )

        PercentFillRow(theme = theme, onSelectPercent = onPercentClick)

        if (isConnected) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tersedia", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                val availText = if (orderSide == "BUY") {
                    "${formatPriceShort(availableQuote)} $quoteAsset"
                } else {
                    "${formatPriceShort(availableBase)} $baseAsset"
                }
                Text(availText, style = MonoDataText.copy(fontSize = 11.sp), color = theme.textPrimary)
            }
        }
        if (estTotal > 0.0) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Estimasi Total", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
                Text("${formatPriceShort(estTotal)} $quoteAsset", style = MonoDataText.copy(fontSize = 11.sp), color = theme.accentColor)
            }
        }

        if (!isConnected) {
            OutlinedButton(
                onClick = onConnectApi,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("connect_exchange_api_btn"),
                border = BorderStroke(1.dp, theme.accentColor.copy(alpha = 0.65f)),
            ) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp), tint = theme.accentColor)
                Spacer(Modifier.width(6.dp))
                Text("API ${theme.badgeTitle}", color = theme.accentColor, maxLines = 1)
            }
        } else {
            Button(
                onClick = onSubmitClick,
                enabled = !isSubmitting && qtyInput.isNotBlank() && (orderType == "MARKET" || priceInput.isNotBlank()),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("submit_trade_order_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (orderSide == "BUY") theme.buyColor else theme.sellColor,
                    contentColor = if (orderSide == "BUY") ObsidianBackground else Color.White,
                ),
            ) {
                Text(
                    text = "${if (orderSide == "BUY") stringsBuy else stringsSell} ${symbol.replace("_", "/")}",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun IpWhitelistErrorCard(
    exchangeLabel: String,
    rawError: String,
    publicIp: String?,
    isRefreshing: Boolean,
    onCopyIp: (String) -> Unit,
    onRetry: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StatusErrorDark.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ip_whitelist_error_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = StatusError,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "IP Belum Terdaftar di $exchangeLabel (HTTP 401)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = StatusError,
                )
            }
            Text(
                text = "Server $exchangeLabel menolak permintaan karena alamat IP perangkat Anda tidak ada di IP Whitelist API Key. Koneksi aplikasi kini diprioritaskan lewat IPv4.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "1. Salin IP aktif di kartu IP API.\n2. Buka $exchangeLabel → API Management → Edit API Key.\n3. Tambahkan IP tersebut lalu Simpan (pastikan izin Withdraw tetap MATI).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = rawError,
                style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                color = StatusError.copy(alpha = 0.9f),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { publicIp?.let(onCopyIp) },
                    enabled = !publicIp.isNullOrBlank(),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("ip_error_copy_ip_btn"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = NemCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Salin IP", color = NemCyan)
                }
                Button(
                    onClick = onRetry,
                    enabled = !isRefreshing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NemTealDark,
                        contentColor = NemTeal,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("ip_error_retry_btn"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Coba Lagi")
                }
            }
        }
    }
}

@Composable
private fun PublicIpWhitelistCard(
    publicIp: String?,
    publicIpv6: String? = null,
    isLoading: Boolean,
    errorMessage: String?,
    isWarning: Boolean = false,
    onRefresh: () -> Unit,
    onCopy: (String) -> Unit,
    compact: Boolean = false,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (compact) "api_sheet_ip_whitelist_card" else "trading_ip_whitelist_card"),
        shape = RoundedCornerShape(12.dp),
        color = if (isWarning) StatusErrorDark.copy(alpha = 0.35f) else SlateCard,
        border = BorderStroke(
            width = if (isWarning) 1.5.dp else 1.dp,
            color = if (isWarning) StatusError.copy(alpha = 0.7f) else NemCyan.copy(alpha = 0.35f),
        ),
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = NemCyan, modifier = Modifier.size(16.dp))
                Text("IP API:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val displayText = when {
                    !publicIp.isNullOrBlank() -> publicIp
                    isLoading -> "Memuat…"
                    else -> "—"
                }
                Text(
                    text = displayText,
                    style = MonoDataText.copy(fontWeight = FontWeight.Bold, fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = if (!publicIp.isNullOrBlank()) NemTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.testTag(if (compact) "api_sheet_refresh_ip_btn" else "trading_refresh_ip_btn"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = NemCyan)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang alamat IP publik", tint = NemCyan, modifier = Modifier.size(18.dp))
                    }
                }
                Button(
                    onClick = { publicIp?.let(onCopy) },
                    enabled = !publicIp.isNullOrBlank(),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NemTealDark, contentColor = NemTeal),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(if (compact) "api_sheet_copy_ip_btn" else "trading_copy_ip_btn"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin alamat IP", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Salin", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (!publicIpv6.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("IPv6:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = publicIpv6,
                        style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = NemCyan,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { onCopy(publicIpv6) },
                        modifier = Modifier.testTag(if (compact) "api_sheet_copy_ipv6_btn" else "trading_copy_ipv6_btn"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin alamat IPv6", tint = NemCyan, modifier = Modifier.size(16.dp))
                    }
                }
            }
            if (!errorMessage.isNullOrBlank() && publicIp.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusError,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 4.dp, end = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ExchangeApiSheetContent(
    exchange: ExchangeId,
    isConnected: Boolean,
    publicIp: String?,
    publicIpv6: String?,
    isLoadingPublicIp: Boolean,
    publicIpError: String?,
    onRefreshPublicIp: () -> Unit,
    onCopyIp: (String) -> Unit,
    onSave: (key: String, secret: String, setError: (String) -> Unit) -> Unit,
    onDisconnect: () -> Unit,
) {
    var apiKey by remember { mutableStateOf("") }
    var apiSecret by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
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
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = NemTeal)
            Text("API Key ${exchange.label}", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = NemGoldDark.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, NemGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = NemGold, modifier = Modifier.size(18.dp))
                Text(
                    text = "Hanya aktifkan izin Read & Spot Trading di akun ${exchange.label} Anda. Jangan pernah aktifkan izin Penarikan (Withdraw). Kunci dienkripsi di Android Keystore AES-256-GCM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NemGold,
                )
            }
        }

        PublicIpWhitelistCard(
            publicIp = publicIp,
            publicIpv6 = publicIpv6,
            isLoading = isLoadingPublicIp,
            errorMessage = publicIpError,
            onRefresh = onRefreshPublicIp,
            onCopy = onCopyIp,
            compact = true,
        )

        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it; errorMsg = null },
            label = { Text("API Key") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("exchange_api_key_input"),
        )

        OutlinedTextField(
            value = apiSecret,
            onValueChange = { apiSecret = it; errorMsg = null },
            label = { Text("API Secret") },
            singleLine = true,
            visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showSecret = !showSecret }) {
                    Icon(
                        imageVector = if (showSecret) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "Tampilkan atau sembunyikan secret",
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("exchange_api_secret_input"),
        )

        if (errorMsg != null) {
            Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
        }

        Button(
            onClick = { onSave(apiKey, apiSecret) { err -> errorMsg = err } },
            enabled = apiKey.isNotBlank() && apiSecret.isNotBlank(),
            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("save_exchange_api_btn"),
            colors = ButtonDefaults.buttonColors(containerColor = NemTeal, contentColor = ObsidianBackground),
        ) {
            Text("Enkripsi & Simpan API")
        }

        if (isConnected) {
            OutlinedButton(
                onClick = onDisconnect,
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.5f)),
            ) {
                Text("Hapus API Key ${exchange.label}", color = StatusError)
            }
        }
    }
}
