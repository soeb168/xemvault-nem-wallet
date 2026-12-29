package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.network.ExchangeId
import com.example.ui.TradingUiState
import com.example.ui.components.InfoTag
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
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradingScreen(
    uiState: TradingUiState,
    onSelectExchange: (ExchangeId) -> Unit,
    onSelectSymbol: (String) -> Unit,
    onRefreshMarket: () -> Unit,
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
    var showApiSheet by remember { mutableStateOf(false) }
    var orderSide by remember { mutableStateOf("BUY") }
    var orderType by remember { mutableStateOf("LIMIT") }
    var priceInput by remember { mutableStateOf("") }
    var qtyInput by remember { mutableStateOf("") }
    var showConfirmOrder by remember { mutableStateOf(false) }

    val quickPairs = listOf("XEM_USDT", "BTC_USDT", "ETH_USDT", "XEM_BTC")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.spotTradingTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Poloniex v3 & Gate.io v4 • HTTPS Terenkripsi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    IconButton(
                        onClick = { showApiSheet = true },
                        modifier = Modifier.testTag("trading_api_settings_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = "Atur API Key Exchange",
                            tint = if (uiState.isCurrentExchangeConnected) NemTeal else NemGold,
                        )
                    }
                    IconButton(
                        onClick = {
                            onRefreshMarket()
                            onRefreshAccount()
                        },
                        enabled = !uiState.isLoadingMarket,
                        modifier = Modifier.testTag("trading_refresh_btn"),
                    ) {
                        if (uiState.isLoadingMarket) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NemCyan)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang pasar", tint = NemCyan)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExchangeId.entries.forEach { ex ->
                    val connected = if (ex == ExchangeId.POLONIEX) uiState.isPoloniexConnected else uiState.isGateIoConnected
                    FilterChip(
                        selected = uiState.selectedExchange == ex,
                        onClick = { onSelectExchange(ex) },
                        label = {
                            Text(if (connected) "${ex.label} • API" else ex.label)
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("exchange_tab_${ex.name.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NemTealDark,
                            selectedLabelColor = NemTeal,
                        ),
                    )
                }
            }
        }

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
                            selectedContainerColor = NemCyanDark,
                            selectedLabelColor = NemCyan,
                        ),
                    )
                }
            }
        }

        // Public IP Whitelist Box (Poloniex & Gate.io)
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

        // Ticker card
        item {
            val ticker = uiState.ticker
            val changeVal = ticker?.changePercent24h?.toDoubleOrNull() ?: 0.0
            val isUp = changeVal >= 0.0
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, SlateBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "${uiState.selectedExchange.label} • ${uiState.selectedSymbol.replace("_", "/")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = ticker?.lastPrice ?: "Memuat…",
                                style = MonoDataText.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        if (ticker != null) {
                            InfoTag(
                                text = "${if (isUp) "+" else ""}${ticker.changePercent24h}%",
                                containerColor = if (isUp) NemTealDark else StatusErrorDark,
                                contentColor = if (isUp) NemTeal else StatusError,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        TickerStat("24j High", ticker?.high24h ?: "—")
                        TickerStat("24j Low", ticker?.low24h ?: "—")
                        TickerStat("Vol (Quote)", ticker?.quoteVolume24h?.take(10) ?: "—")
                    }
                }
            }
        }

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

        // Compact Order Book
        val book = uiState.orderBook
        if (book != null && (book.asks.isNotEmpty() || book.bids.isNotEmpty())) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = SlateCard,
                    border = BorderStroke(1.dp, SlateBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Bid (Beli)", style = MaterialTheme.typography.labelSmall, color = NemTeal)
                            book.bids.take(5).forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { priceInput = entry.price; orderType = "LIMIT" }
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(entry.price.take(10), style = MonoDataText, color = NemTeal)
                                    Text(entry.quantity.take(8), style = MonoDataText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Ask (Jual)", style = MaterialTheme.typography.labelSmall, color = StatusError)
                            book.asks.take(5).forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { priceInput = entry.price; orderType = "LIMIT" }
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(entry.price.take(10), style = MonoDataText, color = StatusError)
                                    Text(entry.quantity.take(8), style = MonoDataText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Order entry card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SlateCard,
                border = BorderStroke(1.dp, SlateBorder),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Pasang Order Spot",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        InfoTag(
                            text = if (uiState.isCurrentExchangeConnected) "API Terhubung" else "API Belum Diatur",
                            containerColor = if (uiState.isCurrentExchangeConnected) NemTealDark else NemGoldDark,
                            contentColor = if (uiState.isCurrentExchangeConnected) NemTeal else NemGold,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = orderSide == "BUY",
                            onClick = { orderSide = "BUY" },
                            label = { Text(strings.buy) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("order_side_buy"),
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NemTealDark, selectedLabelColor = NemTeal),
                        )
                        FilterChip(
                            selected = orderSide == "SELL",
                            onClick = { orderSide = "SELL" },
                            label = { Text(strings.sell) },
                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("order_side_sell"),
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = StatusErrorDark, selectedLabelColor = StatusError),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = orderType == "LIMIT",
                            onClick = { orderType = "LIMIT" },
                            label = { Text("LIMIT") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                        FilterChip(
                            selected = orderType == "MARKET",
                            onClick = { orderType = "MARKET" },
                            label = { Text("MARKET") },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }

                    if (orderType == "LIMIT") {
                        OutlinedTextField(
                            value = priceInput,
                            onValueChange = { priceInput = it },
                            label = { Text("Harga (${uiState.selectedSymbol.substringAfter("_")})") },
                            placeholder = { Text(uiState.ticker?.lastPrice ?: "0.02") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("order_price_input"),
                        )
                    }

                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = {
                            Text(
                                if (orderType == "MARKET" && orderSide == "BUY")
                                    "Total (${uiState.selectedSymbol.substringAfter("_")})"
                                else
                                    "Jumlah (${uiState.selectedSymbol.substringBefore("_")})"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("order_qty_input"),
                    )

                    if (!uiState.isCurrentExchangeConnected) {
                        OutlinedButton(
                            onClick = { showApiSheet = true },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("connect_exchange_api_btn"),
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Hubungkan API ${uiState.selectedExchange.label}")
                        }
                    } else {
                        Button(
                            onClick = { showConfirmOrder = true },
                            enabled = !uiState.isSubmittingOrder && qtyInput.isNotBlank() && (orderType == "MARKET" || priceInput.isNotBlank()),
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).testTag("submit_trade_order_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (orderSide == "BUY") NemTeal else StatusError,
                                contentColor = ObsidianBackground,
                            ),
                        ) {
                            Text("${if (orderSide == "BUY") strings.buy else strings.sell} ${uiState.selectedSymbol.replace("_", "/")}")
                        }
                    }
                }
            }
        }

        // Account Balances
        if (uiState.isCurrentExchangeConnected) {
            item {
                Text(
                    text = "Saldo Akun ${uiState.selectedExchange.label}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            if (uiState.balances.isEmpty()) {
                item {
                    Text(
                        text = if (uiState.isLoadingAccount) "Memuat saldo…" else "Tidak ada saldo aktif atau ketuk refresh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(uiState.balances.take(12), key = { it.currency }) { bal ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(bal.currency, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Tersedia: ${bal.available}", style = MonoDataText, color = NemTeal)
                                if ((bal.locked.toDoubleOrNull() ?: 0.0) > 0.0) {
                                    Text("Terkunci: ${bal.locked}", style = MonoDataText, color = NemGold)
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.openOrders.isNotEmpty()) {
                item {
                    Text(
                        text = "Order Terbuka (${uiState.openOrders.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                items(uiState.openOrders, key = { it.orderId }) { order ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateCard,
                        border = BorderStroke(1.dp, SlateBorder),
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
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (order.side == "BUY") NemTeal else StatusError,
                                )
                                Text(
                                    text = "Harga: ${order.price} • Jumlah: ${order.quantity}",
                                    style = MonoDataText,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onCancelOrder(order.orderId) }) {
                                Icon(Icons.Rounded.Cancel, contentDescription = "Batalkan order", tint = StatusError)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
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
                        containerColor = if (orderSide == "BUY") NemTeal else StatusError,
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
private fun TickerStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoDataText, color = MaterialTheme.colorScheme.onSurface)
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
                text = "Server $exchangeLabel menolak permintaan karena alamat IP perangkat Anda tidak ada di IP Whitelist API Key (sering terjadi saat IP seluler/Wi-Fi/VPN berubah atau beda jalur IPv4/IPv6). Koneksi aplikasi kini diprioritaskan lewat IPv4.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Cara mengatasi:\n" +
                    "1. Salin IP aktif di kartu IP API di atas.\n" +
                    "2. Buka $exchangeLabel → API Management → Edit API Key.\n" +
                    "3. Tambahkan IP tersebut ke IP Access Restriction lalu Simpan.\n" +
                    "   (Jika memakai IP dinamis, opsi unrestricted bisa dipakai — pastikan izin Withdraw tetap MATI.)",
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
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = NemCyan,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "IP API:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val displayText = when {
                    !publicIp.isNullOrBlank() -> publicIp
                    isLoading -> "Memuat…"
                    else -> "—"
                }
                Text(
                    text = displayText,
                    style = MonoDataText.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = MaterialTheme.typography.labelMedium.fontSize,
                    ),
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
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = NemCyan,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang alamat IP publik",
                            tint = NemCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Button(
                    onClick = { publicIp?.let(onCopy) },
                    enabled = !publicIp.isNullOrBlank(),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NemTealDark,
                        contentColor = NemTeal,
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag(if (compact) "api_sheet_copy_ip_btn" else "trading_copy_ip_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Salin alamat IP",
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Salin", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (!publicIpv6.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "IPv6:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Salin alamat IPv6",
                            tint = NemCyan,
                            modifier = Modifier.size(16.dp),
                        )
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
            Text(
                text = "API Key ${exchange.label}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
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
