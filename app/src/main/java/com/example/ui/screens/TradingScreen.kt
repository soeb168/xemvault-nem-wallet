package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.data.VaultPreferences
import com.example.core.i18n.LocalAppStrings
import com.example.core.network.ExchangeId
import com.example.core.network.ExchangeOrder
import com.example.ui.TradingUiState
import com.example.ui.components.ExchangeCandlestickCard
import com.example.ui.components.OrderBookViewMode
import com.example.ui.components.RecentTradesPanel
import com.example.ui.components.SendAuthVerificationPanel
import com.example.ui.components.SpotNumericInputBox
import com.example.ui.components.SpotOrderTypeSelector
import com.example.ui.components.SpotPercentSlider
import com.example.ui.components.SpotSideToggle
import com.example.ui.components.SpotSummaryDottedRow
import com.example.ui.components.SpotTradeColors
import com.example.ui.components.SpotVerticalOrderBook
import com.example.ui.components.copyToClipboard
import com.example.ui.components.exchangeThemeFor
import com.example.ui.components.formatByDecimals
import com.example.ui.components.formatPriceShort
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemGoldDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateCard
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorDark
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradingScreen(
    uiState: TradingUiState,
    vaultPrefs: VaultPreferences = VaultPreferences(),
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
    onSaveQuickPassword: (password: String, onDone: (Boolean, String) -> Unit) -> Unit = { _, cb ->
        cb(false, "Pengaturan password belum tersedia.")
    },
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val exTheme = remember(uiState.selectedExchange) { exchangeThemeFor(uiState.selectedExchange) }

    var showApiSheet by remember { mutableStateOf(false) }
    var showPairSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showConfirmOrderSheet by remember { mutableStateOf(false) }
    var showChartDrawer by remember { mutableStateOf(false) }

    var orderSide by remember { mutableStateOf("BUY") }
    var orderType by remember { mutableStateOf("LIMIT") }
    var priceInput by remember { mutableStateOf("") }
    var qtyInput by remember { mutableStateOf("") }
    var totalInput by remember { mutableStateOf("") }
    var sliderFraction by remember { mutableFloatStateOf(0f) }
    var userEditedPrice by remember(uiState.selectedSymbol, uiState.selectedExchange) { mutableStateOf(false) }

    var precisionDecimals by remember(uiState.selectedSymbol) { mutableIntStateOf(5) }
    var bookViewMode by remember { mutableStateOf(OrderBookViewMode.BOTH) }
    var bottomTabIndex by remember { mutableIntStateOf(0) } // 0=Pesanan Terbuka, 1=Aset, 2=Riwayat
    var hideOtherPairs by remember { mutableStateOf(false) }

    val availablePairs = remember { listOf("XEM_USDT", "BTC_USDT", "ETH_USDT", "XEM_BTC", "XEM_ETH") }
    val baseAsset = uiState.selectedSymbol.substringBefore("_")
    val quoteAsset = uiState.selectedSymbol.substringAfter("_")
    val pairLabel = uiState.selectedSymbol.replace("_", "/")

    // Live polling while Trading screen is visible
    LaunchedEffect(uiState.autoRefreshEnabled, uiState.selectedExchange, uiState.selectedSymbol) {
        while (uiState.autoRefreshEnabled) {
            delay(10_000L)
            onRefreshMarket(true)
        }
    }

    // Auto-fill initial limit price from live ticker once received
    LaunchedEffect(uiState.ticker?.lastPrice, uiState.selectedSymbol, uiState.selectedExchange) {
        val lastP = uiState.ticker?.lastPrice
        if (!userEditedPrice && !lastP.isNullOrBlank()) {
            val d = lastP.toDoubleOrNull()
            if (d != null && d > 0.0) {
                val dec = when {
                    d >= 1000 -> 2
                    d >= 1 -> 4
                    else -> 5
                }
                precisionDecimals = dec
                priceInput = formatByDecimals(d, dec)
            }
        }
    }

    val availableBase = remember(uiState.balances, baseAsset) {
        uiState.balances.firstOrNull { it.currency.equals(baseAsset, ignoreCase = true) }?.available?.toDoubleOrNull() ?: 0.0
    }
    val availableQuote = remember(uiState.balances, quoteAsset) {
        uiState.balances.firstOrNull { it.currency.equals(quoteAsset, ignoreCase = true) }?.available?.toDoubleOrNull() ?: 0.0
    }
    val effectivePrice = priceInput.toDoubleOrNull() ?: uiState.ticker?.lastPrice?.toDoubleOrNull() ?: 0.0
    val qtyVal = qtyInput.toDoubleOrNull() ?: 0.0
    val totalVal = if (totalInput.isNotBlank()) totalInput.toDoubleOrNull() ?: 0.0 else qtyVal * effectivePrice
    val estFee = if (totalVal > 0.0) totalVal * 0.002 else 0.0 // standard 0.2% spot maker/taker est

    val maxBuyQty = if (effectivePrice > 0.0 && availableQuote > 0.0) availableQuote / effectivePrice else 0.0
    val maxSellQty = availableBase

    val changeVal = uiState.ticker?.changePercent24h?.toDoubleOrNull() ?: 0.0
    val isChangePositive = changeVal >= 0.0
    val changeLabel = uiState.ticker?.changePercent24h?.let {
        if (isChangePositive && !it.startsWith("+")) "+$it%" else "$it%"
    } ?: "—"

    fun formatQtyInput(v: Double): String {
        return when {
            v <= 0.0 -> ""
            v >= 100.0 -> String.format(Locale.US, "%.2f", v)
            else -> String.format(Locale.US, "%.5f", v)
        }
    }

    fun applySliderFraction(fraction: Float) {
        val f = fraction.coerceIn(0f, 1f)
        sliderFraction = f
        if (!uiState.isCurrentExchangeConnected) {
            if (f > 0f) {
                onNotify("Hubungkan API ${uiState.selectedExchange.label} untuk mengisi dari saldo otomatis.")
            }
            return
        }
        val baseMax = if (orderSide == "BUY") {
            if (orderType == "MARKET") availableQuote else maxBuyQty
        } else {
            maxSellQty
        }
        val computed = baseMax * f.toDouble()
        qtyInput = formatQtyInput(computed)
        totalInput = if (orderType == "LIMIT" && effectivePrice > 0.0 && computed > 0.0) {
            formatPriceShort(computed * effectivePrice)
        } else if (orderType == "MARKET" && orderSide == "BUY" && computed > 0.0) {
            formatPriceShort(computed)
        } else {
            ""
        }
    }

    val filteredOpenOrders = remember(uiState.openOrders, hideOtherPairs, uiState.selectedSymbol) {
        if (hideOtherPairs) {
            uiState.openOrders.filter { it.symbol.equals(uiState.selectedSymbol, ignoreCase = true) }
        } else {
            uiState.openOrders
        }
    }

    val activeAccent = if (orderSide == "BUY") SpotTradeColors.BuyGreenBright else SpotTradeColors.SellRed
    val ctaColor = if (orderSide == "BUY") SpotTradeColors.BuyGreen else SpotTradeColors.SellRed

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotTradeColors.Background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            // Scrollable main trade terminal
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                // Top Header Tabs matching screenshot ("Spot", "Gate.io", "Poloniex")
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            Text(
                                text = "Spot",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 21.sp,
                                ),
                                color = SpotTradeColors.TextPrimary,
                            )
                            ExchangeId.entries.forEach { ex ->
                                val selected = uiState.selectedExchange == ex
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (!selected) {
                                                onSelectExchange(ex)
                                                priceInput = ""
                                                qtyInput = ""
                                                totalInput = ""
                                                sliderFraction = 0f
                                            }
                                        }
                                        .padding(horizontal = 2.dp, vertical = 4.dp)
                                        .testTag("exchange_tab_${ex.name.lowercase()}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = ex.label,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 17.sp,
                                            ),
                                            color = if (selected) SpotTradeColors.TextPrimary else SpotTradeColors.TextMuted,
                                        )
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (uiState.isMarketOnline) SpotTradeColors.BuyGreenBright else NemGold
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Pair Selector Header ("XEM/USDT ▾" + "+8.82%") and Right Action Icons
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showPairSheet = true }
                                .padding(end = 8.dp, top = 2.dp, bottom = 2.dp)
                                .testTag("trading_pair_picker_btn"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = pairLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                    ),
                                    color = SpotTradeColors.TextPrimary,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = "Pilih pair trading",
                                    tint = SpotTradeColors.TextPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Text(
                                text = changeLabel,
                                style = MonoDataText.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (isChangePositive) SpotTradeColors.BuyGreenBright else SpotTradeColors.SellRed,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // API / Live status button (replaces dead flash icon with real function)
                            IconButton(
                                onClick = { showApiSheet = true },
                                modifier = Modifier.testTag("trading_api_settings_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = "Pengaturan API Key & Status",
                                    tint = if (uiState.isCurrentExchangeConnected) SpotTradeColors.BuyGreenBright else SpotTradeColors.TextPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            // Candlestick chart toggle icon
                            IconButton(
                                onClick = { showChartDrawer = !showChartDrawer },
                                modifier = Modifier.testTag("trading_chart_toggle_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CandlestickChart,
                                    contentDescription = "Tampilkan atau sembunyikan grafik",
                                    tint = if (showChartDrawer) SpotTradeColors.BuyGreenBright else SpotTradeColors.TextPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            // More options menu (refresh, live toggle, IP whitelist)
                            Box {
                                IconButton(
                                    onClick = { showMoreMenu = true },
                                    modifier = Modifier.testTag("trading_refresh_btn"),
                                ) {
                                    if (uiState.isLoadingMarket) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = SpotTradeColors.BuyGreenBright,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreHoriz,
                                            contentDescription = "Menu trading lainnya",
                                            tint = SpotTradeColors.TextPrimary,
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false },
                                    containerColor = SpotTradeColors.InputBg,
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Muat ulang pasar", color = SpotTradeColors.TextPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, tint = SpotTradeColors.TextPrimary) },
                                        onClick = {
                                            showMoreMenu = false
                                            onRefreshMarket(false)
                                            onRefreshAccount()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (uiState.autoRefreshEnabled) "Auto-Refresh: LIVE" else "Auto-Refresh: PAUSA",
                                                color = if (uiState.autoRefreshEnabled) SpotTradeColors.BuyGreenBright else SpotTradeColors.TextSecondary,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Autorenew,
                                                contentDescription = null,
                                                tint = if (uiState.autoRefreshEnabled) SpotTradeColors.BuyGreenBright else SpotTradeColors.TextSecondary,
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            onToggleAutoRefresh(!uiState.autoRefreshEnabled)
                                        },
                                        modifier = Modifier.testTag("trading_auto_refresh_chip"),
                                    )
                                    DropdownMenuItem(
                                        text = { Text("API Key & IP Whitelist", color = SpotTradeColors.TextPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = NemGold) },
                                        onClick = {
                                            showMoreMenu = false
                                            showApiSheet = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Error banner (only shown when there is an active error)
                if (uiState.errorMessage != null) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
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
                                    shape = RoundedCornerShape(10.dp),
                                    color = StatusErrorDark.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = uiState.errorMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusError,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // TWO-COLUMN MAIN TRADE AREA (Left: Order Book 43% | Right: Order Form 57%)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        // Left Column: Vertical Order Book
                        SpotVerticalOrderBook(
                            baseAsset = baseAsset,
                            quoteAsset = quoteAsset,
                            book = uiState.orderBook,
                            lastPrice = uiState.ticker?.lastPrice,
                            priceChangePositive = isChangePositive,
                            precisionDecimals = precisionDecimals,
                            viewMode = bookViewMode,
                            onSelectPrice = { picked ->
                                val d = picked.toDoubleOrNull()
                                priceInput = if (d != null) formatByDecimals(d, precisionDecimals) else picked
                                userEditedPrice = true
                                orderType = "LIMIT"
                                if (qtyVal > 0.0 && d != null && d > 0.0) {
                                    totalInput = formatPriceShort(qtyVal * d)
                                }
                            },
                            onSelectPrecision = { precisionDecimals = it },
                            onCycleViewMode = {
                                bookViewMode = when (bookViewMode) {
                                    OrderBookViewMode.BOTH -> OrderBookViewMode.BIDS_ONLY
                                    OrderBookViewMode.BIDS_ONLY -> OrderBookViewMode.ASKS_ONLY
                                    OrderBookViewMode.ASKS_ONLY -> OrderBookViewMode.BOTH
                                }
                            },
                            modifier = Modifier.weight(0.42f),
                        )

                        // Right Column: Order Form
                        Column(
                            modifier = Modifier.weight(0.58f),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            SpotSideToggle(
                                orderSide = orderSide,
                                buyLabel = strings.buy,
                                sellLabel = strings.sell,
                                onSideChange = { side ->
                                    orderSide = side
                                    sliderFraction = 0f
                                },
                            )

                            SpotOrderTypeSelector(
                                orderType = orderType,
                                onTypeChange = { type ->
                                    orderType = type
                                    if (type == "MARKET") {
                                        totalInput = ""
                                    }
                                },
                                onInfoClick = {
                                    onNotify(
                                        if (orderType == "LIMIT") {
                                            "Order Limit dieksekusi pada harga yang Anda tentukan atau lebih baik."
                                        } else {
                                            "Order Market dieksekusi langsung pada harga pasar terbaik."
                                        }
                                    )
                                },
                            )

                            // Price Box
                            SpotNumericInputBox(
                                value = if (orderType == "LIMIT") priceInput else "",
                                placeholder = if (orderType == "LIMIT") "Harga" else "Harga Pasar",
                                unit = quoteAsset,
                                enabled = orderType == "LIMIT",
                                onValueChange = { next ->
                                    priceInput = next
                                    userEditedPrice = true
                                    val p = next.toDoubleOrNull() ?: 0.0
                                    if (p > 0.0 && qtyVal > 0.0) {
                                        totalInput = formatPriceShort(p * qtyVal)
                                    }
                                },
                                testTag = "order_price_input",
                            )

                            // Quantity Box
                            SpotNumericInputBox(
                                value = qtyInput,
                                placeholder = if (orderType == "MARKET" && orderSide == "BUY") "Total" else "Jumlah",
                                unit = if (orderType == "MARKET" && orderSide == "BUY") quoteAsset else baseAsset,
                                onValueChange = { next ->
                                    qtyInput = next
                                    val q = next.toDoubleOrNull() ?: 0.0
                                    if (orderType == "LIMIT" && effectivePrice > 0.0) {
                                        totalInput = if (q > 0.0) formatPriceShort(q * effectivePrice) else ""
                                    }
                                    val baseMax = if (orderSide == "BUY") maxBuyQty else maxSellQty
                                    sliderFraction = if (baseMax > 0.0) (q / baseMax).toFloat().coerceIn(0f, 1f) else 0f
                                },
                                testTag = "order_qty_input",
                            )

                            // 5-dot interactive percentage slider
                            SpotPercentSlider(
                                fraction = sliderFraction,
                                activeColor = activeAccent,
                                onFractionChange = ::applySliderFraction,
                            )

                            // Total (Quote) Box
                            SpotNumericInputBox(
                                value = if (orderType == "LIMIT") totalInput else "",
                                placeholder = "Total ($quoteAsset)",
                                unit = "",
                                enabled = orderType == "LIMIT",
                                onValueChange = { next ->
                                    totalInput = next
                                    val t = next.toDoubleOrNull() ?: 0.0
                                    if (effectivePrice > 0.0 && t > 0.0) {
                                        val q = t / effectivePrice
                                        qtyInput = formatQtyInput(q)
                                        val baseMax = if (orderSide == "BUY") maxBuyQty else maxSellQty
                                        sliderFraction = if (baseMax > 0.0) (q / baseMax).toFloat().coerceIn(0f, 1f) else 0f
                                    } else if (next.isEmpty()) {
                                        qtyInput = ""
                                        sliderFraction = 0f
                                    }
                                },
                                testTag = "order_total_input",
                            )

                            // Available, Max Buy/Sell, Estimated Fee
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                val availStr = if (orderSide == "BUY") {
                                    "${String.format(Locale.US, "%.8f", availableQuote)} $quoteAsset"
                                } else {
                                    "${String.format(Locale.US, "%.4f", availableBase)} $baseAsset"
                                }
                                SpotSummaryDottedRow(
                                    label = "Tersedia",
                                    value = availStr,
                                    showAddIcon = true,
                                    onAddClick = { showApiSheet = true },
                                    onLabelClick = { showApiSheet = true },
                                )
                                val maxStr = if (orderSide == "BUY") {
                                    "${if (maxBuyQty > 0.0) formatPriceShort(maxBuyQty) else "0"} $baseAsset"
                                } else {
                                    "${if (maxSellQty > 0.0) formatPriceShort(maxSellQty) else "0"} $baseAsset"
                                }
                                SpotSummaryDottedRow(
                                    label = if (orderSide == "BUY") "Beli Maks." else "Jual Maks.",
                                    value = maxStr,
                                )
                                SpotSummaryDottedRow(
                                    label = "Perkiraan Biaya",
                                    value = if (estFee > 0.0) String.format(Locale.US, "%.6f", estFee) else "--",
                                )
                            }

                            Spacer(Modifier.height(4.dp))

                            // Primary CTA Pill Button ("Beli XEM" / "Jual XEM")
                            Button(
                                onClick = {
                                    if (!uiState.isCurrentExchangeConnected) {
                                        showApiSheet = true
                                        onNotify("Hubungkan API Key ${uiState.selectedExchange.label} terlebih dahulu untuk mengirim order.")
                                    } else if (qtyInput.isBlank() || (qtyInput.toDoubleOrNull() ?: 0.0) <= 0.0) {
                                        onNotify("Masukkan jumlah ${if (orderType == "MARKET" && orderSide == "BUY") quoteAsset else baseAsset} terlebih dahulu.")
                                    } else if (orderType == "LIMIT" && (priceInput.isBlank() || (priceInput.toDoubleOrNull() ?: 0.0) <= 0.0)) {
                                        onNotify("Masukkan harga limit yang valid.")
                                    } else {
                                        showConfirmOrderSheet = true
                                    }
                                },
                                enabled = !uiState.isSubmittingOrder,
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ctaColor,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag(if (uiState.isCurrentExchangeConnected) "submit_trade_order_btn" else "connect_exchange_api_btn"),
                            ) {
                                if (uiState.isSubmittingOrder) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                    )
                                } else {
                                    Text(
                                        text = "${if (orderSide == "BUY") strings.buy else strings.sell} $baseAsset",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                        ),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Subtle divider before bottom section
                item {
                    HorizontalDivider(
                        color = SpotTradeColors.Divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                    )
                }

                // Bottom Tabs: "Pesanan Terbuka(N)" | "Aset" | "Riwayat"
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            listOf(
                                "Pesanan Terbuka(${filteredOpenOrders.size})",
                                "Aset",
                                "Riwayat",
                            ).forEachIndexed { idx, label ->
                                val active = bottomTabIndex == idx
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { bottomTabIndex = idx }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 14.5.sp,
                                        ),
                                        color = if (active) SpotTradeColors.TextPrimary else SpotTradeColors.TextMuted,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = {
                                onRefreshAccount()
                                onRefreshMarket(false)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ReceiptLong,
                                contentDescription = "Muat ulang pesanan & saldo",
                                tint = SpotTradeColors.TextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Bottom Tab Content
                when (bottomTabIndex) {
                    0 -> {
                        // Sub-filter pills & hide other pairs checkbox
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = SpotTradeColors.InputBg,
                                ) {
                                    Text(
                                        text = "Order Normal(${filteredOpenOrders.size})",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                        ),
                                        color = SpotTradeColors.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { hideOtherPairs = !hideOtherPairs }
                                            .padding(end = 6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .border(
                                                    width = 1.2.dp,
                                                    color = if (hideOtherPairs) SpotTradeColors.BuyGreenBright else SpotTradeColors.TextMuted,
                                                    shape = RoundedCornerShape(3.dp),
                                                )
                                                .background(
                                                    if (hideOtherPairs) SpotTradeColors.BuyGreen else Color.Transparent
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (hideOtherPairs) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Sembunyikan Lainnya",
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                            color = SpotTradeColors.TextSecondary,
                                        )
                                    }

                                    if (filteredOpenOrders.isNotEmpty()) {
                                        Text(
                                            text = "Batalkan Semua",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.5.sp,
                                            ),
                                            color = SpotTradeColors.BuyGreenBright,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable {
                                                    filteredOpenOrders.forEach { onCancelOrder(it.orderId) }
                                                }
                                                .padding(horizontal = 4.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (!uiState.isCurrentExchangeConnected) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SpotTradeColors.Surface,
                                    border = BorderStroke(1.dp, SpotTradeColors.Divider),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Hubungkan API ${uiState.selectedExchange.label} untuk order & saldo live.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SpotTradeColors.TextSecondary,
                                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                                        )
                                        OutlinedButton(
                                            onClick = { showApiSheet = true },
                                            border = BorderStroke(1.dp, SpotTradeColors.BuyGreenBright.copy(alpha = 0.6f)),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        ) {
                                            Text("Atur API", color = SpotTradeColors.BuyGreenBright, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        } else if (filteredOpenOrders.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (uiState.isLoadingAccount) "Memuat pesanan terbuka…" else "Tidak ada pesanan terbuka.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SpotTradeColors.TextMuted,
                                    )
                                }
                            }
                        } else {
                            items(filteredOpenOrders, key = { it.orderId }) { order ->
                                SpotOpenOrderRow(
                                    order = order,
                                    onCancel = { onCancelOrder(order.orderId) },
                                )
                            }
                        }
                    }

                    1 -> {
                        if (!uiState.isCurrentExchangeConnected) {
                            item {
                                Text(
                                    text = "Hubungkan API Key ${uiState.selectedExchange.label} untuk melihat saldo spot Anda.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpotTradeColors.TextMuted,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                )
                            }
                        } else if (uiState.balances.isEmpty()) {
                            item {
                                Text(
                                    text = if (uiState.isLoadingAccount) "Memuat saldo…" else "Tidak ada saldo aktif atau ketuk refresh.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SpotTradeColors.TextMuted,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                )
                            }
                        } else {
                            items(uiState.balances.take(20), key = { it.currency }) { bal ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = bal.currency,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = SpotTradeColors.TextPrimary,
                                    )
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Tersedia: ${bal.available}",
                                            style = MonoDataText.copy(fontSize = 12.sp),
                                            color = SpotTradeColors.BuyGreenBright,
                                        )
                                        if ((bal.locked.toDoubleOrNull() ?: 0.0) > 0.0) {
                                            Text(
                                                text = "Terkunci: ${bal.locked}",
                                                style = MonoDataText.copy(fontSize = 11.sp),
                                                color = NemGold,
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(
                                    color = SpotTradeColors.Divider,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                    }

                    else -> {
                        item {
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                RecentTradesPanel(theme = exTheme, trades = uiState.recentTrades)
                            }
                        }
                    }
                }
            }

            // Collapsible Bottom Chart Drawer Bar matching screenshot ("XEM/USDT Grafik ▴")
            HorizontalDivider(color = SpotTradeColors.Divider, thickness = 1.dp)
            AnimatedVisibility(
                visible = showChartDrawer,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SpotTradeColors.Surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    ExchangeCandlestickCard(
                        theme = exTheme,
                        candles = uiState.candles,
                        selectedTimeframe = uiState.selectedTimeframe,
                        isLoading = uiState.isLoadingCandles,
                        onSelectTimeframe = onSelectTimeframe,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SpotTradeColors.Surface)
                    .clickable { showChartDrawer = !showChartDrawer }
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("trading_chart_drawer_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "$pairLabel Grafik",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                    ),
                    color = SpotTradeColors.TextPrimary.copy(alpha = 0.88f),
                )
                Icon(
                    imageVector = if (showChartDrawer) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                    contentDescription = if (showChartDrawer) "Tutup grafik" else "Buka grafik",
                    tint = SpotTradeColors.TextSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    // Pair Picker Bottom Sheet
    if (showPairSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPairSheet = false },
            sheetState = sheetState,
            containerColor = SpotTradeColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Pilih Pair Spot (${uiState.selectedExchange.label})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SpotTradeColors.TextPrimary,
                )
                availablePairs.forEach { pair ->
                    val selected = pair == uiState.selectedSymbol
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SpotTradeColors.BuyGreen.copy(alpha = 0.16f) else SpotTradeColors.InputBg,
                        border = if (selected) BorderStroke(1.dp, SpotTradeColors.BuyGreenBright.copy(alpha = 0.6f)) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectSymbol(pair)
                                priceInput = ""
                                qtyInput = ""
                                totalInput = ""
                                sliderFraction = 0f
                                showPairSheet = false
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = pair.replace("_", "/"),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) SpotTradeColors.BuyGreenBright else SpotTradeColors.TextPrimary,
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Aktif",
                                    tint = SpotTradeColors.BuyGreenBright,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirm Order Modal Sheet with MANDATORY Fingerprint / Device Password verification
    if (showConfirmOrderSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showConfirmOrderSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Konfirmasi Order ${uiState.selectedExchange.label}",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ConfirmDetailRow("Pair", pairLabel, MaterialTheme.colorScheme.onSurface)
                        ConfirmDetailRow(
                            "Aksi",
                            "${if (orderSide == "BUY") "BELI" else "JUAL"} ($orderType)",
                            if (orderSide == "BUY") SpotTradeColors.BuyGreenBright else SpotTradeColors.SellRed,
                        )
                        if (orderType == "LIMIT") {
                            ConfirmDetailRow("Harga Limit", "$priceInput $quoteAsset", MaterialTheme.colorScheme.onSurface)
                        }
                        ConfirmDetailRow(
                            "Jumlah",
                            "$qtyInput ${if (orderType == "MARKET" && orderSide == "BUY") quoteAsset else baseAsset}",
                            MaterialTheme.colorScheme.onSurface,
                        )
                        if (totalVal > 0.0 && orderType == "LIMIT") {
                            ConfirmDetailRow("Estimasi Total", "${formatPriceShort(totalVal)} $quoteAsset", SpotTradeColors.BuyGreenBright)
                        }
                    }
                }
                SendAuthVerificationPanel(
                    prefs = vaultPrefs,
                    isBusy = uiState.isSubmittingOrder,
                    actionTitle = "Verifikasi Wajib Sebelum Kirim Order",
                    actionSubtitle = "Pilih sidik jari atau password HP Anda untuk mengeksekusi order live.",
                    confirmLabel = "Verifikasi & Eksekusi",
                    onVerified = {
                        showConfirmOrderSheet = false
                        onSubmitOrder(
                            orderSide,
                            orderType,
                            priceInput.takeIf { orderType == "LIMIT" },
                            qtyInput,
                        ) { ok, msg ->
                            onNotify(msg)
                            if (ok) {
                                qtyInput = ""
                                totalInput = ""
                                sliderFraction = 0f
                            }
                        }
                    },
                    onCancel = { showConfirmOrderSheet = false },
                    onSaveQuickPassword = onSaveQuickPassword,
                )
            }
        }
    }

    // API Key & IP Whitelist Modal Sheet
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
private fun ConfirmDetailRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoDataText.copy(fontWeight = FontWeight.Bold), color = valueColor)
    }
}

@Composable
private fun SpotOpenOrderRow(
    order: ExchangeOrder,
    onCancel: () -> Unit,
) {
    val isBuy = order.side.equals("BUY", ignoreCase = true)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = order.symbol.replace("_", "/"),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    ),
                    color = SpotTradeColors.TextPrimary,
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = (if (isBuy) SpotTradeColors.BuyGreenBright else SpotTradeColors.SellRed).copy(alpha = 0.16f),
                ) {
                    Text(
                        text = if (isBuy) "Beli" else "Jual",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                        color = if (isBuy) SpotTradeColors.BuyGreenBright else SpotTradeColors.SellRed,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SpotTradeColors.InputBg,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onCancel),
            ) {
                Text(
                    text = "Batal",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = SpotTradeColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Harga: ${order.price}",
                style = MonoDataText.copy(fontSize = 12.sp),
                color = SpotTradeColors.TextSecondary,
            )
            Text(
                text = "Jumlah: ${order.quantity}",
                style = MonoDataText.copy(fontSize = 12.sp),
                color = SpotTradeColors.TextSecondary,
            )
        }
        HorizontalDivider(color = SpotTradeColors.Divider, modifier = Modifier.padding(top = 6.dp))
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
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                Text(
                    text = "IP Belum Terdaftar di $exchangeLabel (HTTP 401)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = StatusError,
                )
            }
            Text(
                text = "Server $exchangeLabel menolak permintaan karena alamat IP perangkat belum ada di IP Whitelist API Key.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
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
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = NemCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Salin IP", color = NemCyan)
                }
                Button(
                    onClick = onRetry,
                    enabled = !isRefreshing,
                    colors = ButtonDefaults.buttonColors(containerColor = NemTealDark, contentColor = NemTeal),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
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
    onRefresh: () -> Unit,
    onCopy: (String) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("api_sheet_ip_whitelist_card"),
        shape = RoundedCornerShape(12.dp),
        color = SlateCard,
        border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = NemCyan, modifier = Modifier.size(16.dp))
                Text("IP API:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = when {
                        !publicIp.isNullOrBlank() -> publicIp
                        isLoading -> "Memuat…"
                        else -> "—"
                    },
                    style = MonoDataText.copy(fontWeight = FontWeight.Bold, fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = if (!publicIp.isNullOrBlank()) NemTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRefresh, enabled = !isLoading) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = NemCyan)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang alamat IP", tint = NemCyan, modifier = Modifier.size(18.dp))
                    }
                }
                Button(
                    onClick = { publicIp?.let(onCopy) },
                    enabled = !publicIp.isNullOrBlank(),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NemTealDark, contentColor = NemTeal),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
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
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onCopy(publicIpv6) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin IPv6", tint = NemCyan, modifier = Modifier.size(16.dp))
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
                    text = "Hanya aktifkan izin Read & Spot Trading di akun ${exchange.label}. Jangan aktifkan izin Withdraw. Kunci dienkripsi lokal via Android Keystore AES-256-GCM.",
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
            colors = ButtonDefaults.buttonColors(containerColor = SpotTradeColors.BuyGreen, contentColor = Color.White),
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
