package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.data.PreferencesStore
import com.example.core.network.ExchangeBalance
import com.example.core.network.ExchangeCandle
import com.example.core.network.ExchangeCredentials
import com.example.core.network.ExchangeId
import com.example.core.network.ExchangeOrder
import com.example.core.network.ExchangeOrderBook
import com.example.core.network.ExchangeRecentTrade
import com.example.core.network.ExchangeTicker
import com.example.core.network.ExchangeTradingClient
import com.example.core.security.KeystoreVault
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TradingUiState(
    val selectedExchange: ExchangeId = ExchangeId.POLONIEX,
    val selectedSymbol: String = "XEM_USDT",
    val selectedTimeframe: String = "1H",
    val ticker: ExchangeTicker? = null,
    val orderBook: ExchangeOrderBook? = null,
    val candles: List<ExchangeCandle> = emptyList(),
    val recentTrades: List<ExchangeRecentTrade> = emptyList(),
    val balances: List<ExchangeBalance> = emptyList(),
    val openOrders: List<ExchangeOrder> = emptyList(),
    val isPoloniexConnected: Boolean = false,
    val isGateIoConnected: Boolean = false,
    val isLoadingMarket: Boolean = false,
    val isLoadingCandles: Boolean = false,
    val isLoadingAccount: Boolean = false,
    val isSubmittingOrder: Boolean = false,
    val publicIpAddress: String? = null,
    val publicIpv6Address: String? = null,
    val isLoadingPublicIp: Boolean = false,
    val publicIpError: String? = null,
    val isMarketOnline: Boolean = false,
    val marketLatencyMs: Long = 0L,
    val lastUpdatedAtMs: Long = 0L,
    val autoRefreshEnabled: Boolean = true,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val isCurrentExchangeConnected: Boolean
        get() = if (selectedExchange == ExchangeId.POLONIEX) isPoloniexConnected else isGateIoConnected
    val isIpWhitelistError: Boolean
        get() = ExchangeTradingClient.isIpWhitelistError(errorMessage)
}

class ExchangeTradingViewModel(
    private val tradingClient: ExchangeTradingClient,
    private val prefs: PreferencesStore,
    private val keystoreVault: KeystoreVault,
) : ViewModel() {

    private val _uiState = MutableStateFlow(TradingUiState())
    val uiState: StateFlow<TradingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.preferences.collect { p ->
                _uiState.update {
                    it.copy(
                        isPoloniexConnected = p.poloniexApiKeyEnc.isNotBlank() && p.poloniexApiSecretEnc.isNotBlank(),
                        isGateIoConnected = p.gateIoApiKeyEnc.isNotBlank() && p.gateIoApiSecretEnc.isNotBlank(),
                    )
                }
            }
        }
        refreshMarket()
        refreshPublicIp()
    }

    fun selectExchange(exchange: ExchangeId) {
        _uiState.update {
            it.copy(
                selectedExchange = exchange,
                ticker = null,
                orderBook = null,
                candles = emptyList(),
                recentTrades = emptyList(),
                balances = emptyList(),
                openOrders = emptyList(),
                errorMessage = null,
                statusMessage = null,
            )
        }
        refreshMarket()
        refreshAccountIfConnected()
    }

    fun selectSymbol(symbol: String) {
        val clean = symbol.trim().uppercase()
        if (clean.isEmpty()) return
        _uiState.update {
            it.copy(
                selectedSymbol = clean,
                candles = emptyList(),
                recentTrades = emptyList(),
                errorMessage = null,
            )
        }
        refreshMarket()
        refreshAccountIfConnected()
    }

    fun selectTimeframe(timeframe: String) {
        val norm = timeframe.trim().uppercase()
        if (norm !in setOf("15M", "1H", "4H", "1D")) return
        if (_uiState.value.selectedTimeframe == norm && _uiState.value.candles.isNotEmpty()) return
        val ex = _uiState.value.selectedExchange
        val sym = _uiState.value.selectedSymbol
        _uiState.update { it.copy(selectedTimeframe = norm, isLoadingCandles = true) }
        viewModelScope.launch {
            val candleRes = tradingClient.fetchCandles(ex, sym, norm)
            _uiState.update { curr ->
                if (curr.selectedExchange == ex && curr.selectedSymbol == sym && curr.selectedTimeframe == norm) {
                    curr.copy(
                        candles = candleRes.getOrNull() ?: curr.candles,
                        isLoadingCandles = false,
                    )
                } else {
                    curr
                }
            }
        }
    }

    fun toggleAutoRefresh(enabled: Boolean) {
        _uiState.update { it.copy(autoRefreshEnabled = enabled) }
    }

    fun refreshMarket(silent: Boolean = false) {
        val state = _uiState.value
        val ex = state.selectedExchange
        val sym = state.selectedSymbol
        val tf = state.selectedTimeframe
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLoadingMarket = true, isLoadingCandles = true, errorMessage = null) }
            }
            val startMs = System.currentTimeMillis()
            val (tickerRes, bookRes, candlesRes, tradesRes) = coroutineScope {
                val tDef = async { tradingClient.fetchTicker(ex, sym) }
                val bDef = async { tradingClient.fetchOrderBook(ex, sym) }
                val cDef = async { tradingClient.fetchCandles(ex, sym, tf) }
                val trDef = async { tradingClient.fetchRecentTrades(ex, sym) }
                MarketSnapshot(tDef.await(), bDef.await(), cDef.await(), trDef.await())
            }
            val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val anySuccess = tickerRes.isSuccess || bookRes.isSuccess || candlesRes.isSuccess || tradesRes.isSuccess
            _uiState.update { curr ->
                if (curr.selectedExchange != ex || curr.selectedSymbol != sym) return@update curr
                curr.copy(
                    ticker = tickerRes.getOrNull() ?: curr.ticker,
                    orderBook = bookRes.getOrNull() ?: curr.orderBook,
                    candles = candlesRes.getOrNull() ?: curr.candles,
                    recentTrades = tradesRes.getOrNull() ?: curr.recentTrades,
                    isLoadingMarket = false,
                    isLoadingCandles = false,
                    isMarketOnline = anySuccess,
                    marketLatencyMs = if (anySuccess) elapsedMs else 0L,
                    lastUpdatedAtMs = if (anySuccess) System.currentTimeMillis() else curr.lastUpdatedAtMs,
                    errorMessage = if (anySuccess) null else tickerRes.exceptionOrNull()?.message,
                )
            }
        }
    }

    private data class MarketSnapshot(
        val ticker: Result<ExchangeTicker>,
        val book: Result<ExchangeOrderBook>,
        val candles: Result<List<ExchangeCandle>>,
        val trades: Result<List<ExchangeRecentTrade>>,
    )

    fun refreshPublicIp() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPublicIp = true, publicIpError = null) }
            val ipv4Res = tradingClient.fetchPublicIp()
            val ipv6 = tradingClient.fetchPublicIpv6()
            ipv4Res.fold(
                onSuccess = { ip ->
                    _uiState.update {
                        it.copy(
                            publicIpAddress = ip,
                            publicIpv6Address = ipv6?.takeIf { v6 -> v6 != ip },
                            isLoadingPublicIp = false,
                            publicIpError = null,
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            publicIpAddress = ipv6 ?: it.publicIpAddress,
                            publicIpv6Address = null,
                            isLoadingPublicIp = false,
                            publicIpError = if (ipv6 != null) null else (err.message ?: "Gagal memuat alamat IP publik"),
                        )
                    }
                },
            )
        }
    }

    fun saveApiCredentials(
        exchange: ExchangeId,
        apiKey: String,
        apiSecret: String,
        onDone: (Boolean, String) -> Unit,
    ) {
        val cleanKey = apiKey.trim()
        val cleanSecret = apiSecret.trim()
        if (cleanKey.length < 8 || cleanSecret.length < 12) {
            onDone(false, "API Key atau Secret terlalu pendek.")
            return
        }
        viewModelScope.launch {
            runCatching {
                val encKey = keystoreVault.encrypt(cleanKey)
                val encSecret = keystoreVault.encrypt(cleanSecret)
                when (exchange) {
                    ExchangeId.POLONIEX -> prefs.savePoloniexCredentialsEncrypted(encKey, encSecret)
                    ExchangeId.GATE_IO -> prefs.saveGateIoCredentialsEncrypted(encKey, encSecret)
                }
            }.fold(
                onSuccess = {
                    val msg = "API ${exchange.label} disimpan terenkripsi di Keystore AES-256-GCM"
                    _uiState.update { it.copy(statusMessage = msg, errorMessage = null) }
                    onDone(true, msg)
                    refreshAccountIfConnected()
                },
                onFailure = { err ->
                    onDone(false, err.message ?: "Gagal mengenkripsi API key")
                },
            )
        }
    }

    fun clearApiCredentials(exchange: ExchangeId) {
        viewModelScope.launch {
            when (exchange) {
                ExchangeId.POLONIEX -> prefs.clearPoloniexCredentials()
                ExchangeId.GATE_IO -> prefs.clearGateIoCredentials()
            }
            _uiState.update {
                it.copy(
                    balances = emptyList(),
                    openOrders = emptyList(),
                    statusMessage = "Kredensial API ${exchange.label} dihapus dari perangkat.",
                )
            }
        }
    }

    fun refreshAccountIfConnected() {
        val exchange = _uiState.value.selectedExchange
        val symbol = _uiState.value.selectedSymbol
        viewModelScope.launch {
            val creds = loadDecryptedCredentials(exchange) ?: return@launch
            _uiState.update { it.copy(isLoadingAccount = true, errorMessage = null) }
            val balRes = tradingClient.fetchBalances(exchange, creds)
            val balErr = balRes.exceptionOrNull()?.message
            val isIpErr = ExchangeTradingClient.isIpWhitelistError(balErr)
            val ordRes = if (isIpErr) {
                Result.success(emptyList())
            } else {
                tradingClient.fetchOpenOrders(exchange, creds, symbol)
            }
            val finalErr = balErr ?: ordRes.exceptionOrNull()?.message
            _uiState.update {
                it.copy(
                    balances = balRes.getOrDefault(emptyList()),
                    openOrders = ordRes.getOrDefault(emptyList()),
                    isLoadingAccount = false,
                    errorMessage = finalErr,
                )
            }
            if (ExchangeTradingClient.isIpWhitelistError(finalErr)) {
                refreshPublicIp()
            }
        }
    }

    fun submitOrder(
        side: String,
        type: String,
        price: String?,
        quantity: String,
        onDone: (Boolean, String) -> Unit,
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            val creds = loadDecryptedCredentials(state.selectedExchange)
            if (creds == null) {
                onDone(false, "Masukkan API Key & Secret ${state.selectedExchange.label} terlebih dahulu.")
                return@launch
            }
            _uiState.update { it.copy(isSubmittingOrder = true, errorMessage = null) }
            val res = tradingClient.placeOrder(
                exchange = state.selectedExchange,
                creds = creds,
                rawSymbol = state.selectedSymbol,
                side = side,
                type = type,
                price = price,
                quantity = quantity,
            )
            res.fold(
                onSuccess = { orderId ->
                    val msg = "Order $side ${state.selectedSymbol} berhasil dikirim (ID: $orderId)"
                    _uiState.update { it.copy(isSubmittingOrder = false, statusMessage = msg) }
                    onDone(true, msg)
                    refreshAccountIfConnected()
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal mengirim order"
                    _uiState.update { it.copy(isSubmittingOrder = false, errorMessage = msg) }
                    if (ExchangeTradingClient.isIpWhitelistError(msg)) {
                        refreshPublicIp()
                    }
                    onDone(false, msg)
                },
            )
        }
    }

    fun cancelOrder(orderId: String) {
        val state = _uiState.value
        viewModelScope.launch {
            val creds = loadDecryptedCredentials(state.selectedExchange) ?: return@launch
            tradingClient.cancelOrder(state.selectedExchange, creds, orderId, state.selectedSymbol).fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Order $orderId dibatalkan") }
                    refreshAccountIfConnected()
                },
                onFailure = { err ->
                    val msg = err.message ?: "Gagal membatalkan order"
                    _uiState.update { it.copy(errorMessage = msg) }
                    if (ExchangeTradingClient.isIpWhitelistError(msg)) {
                        refreshPublicIp()
                    }
                },
            )
        }
    }

    private suspend fun loadDecryptedCredentials(exchange: ExchangeId): ExchangeCredentials? {
        val p = prefs.preferences.first()
        val (kEnc, sEnc) = when (exchange) {
            ExchangeId.POLONIEX -> p.poloniexApiKeyEnc to p.poloniexApiSecretEnc
            ExchangeId.GATE_IO -> p.gateIoApiKeyEnc to p.gateIoApiSecretEnc
        }
        if (kEnc.isBlank() || sEnc.isBlank()) return null
        val k = keystoreVault.decrypt(kEnc).getOrNull() ?: return null
        val s = keystoreVault.decrypt(sEnc).getOrNull() ?: return null
        return ExchangeCredentials(apiKey = k, apiSecret = s)
    }

    class Factory(
        private val tradingClient: ExchangeTradingClient,
        private val prefs: PreferencesStore,
        private val keystoreVault: KeystoreVault,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExchangeTradingViewModel(tradingClient, prefs, keystoreVault) as T
        }
    }
}
