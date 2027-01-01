package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.network.ExchangeCandle
import com.example.core.network.ExchangeId
import com.example.core.network.ExchangeOrderBook
import com.example.core.network.ExchangeRecentTrade
import com.example.core.network.ExchangeTicker
import com.example.core.network.OrderBookEntry
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MonoDataText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExchangeThemeSpec(
    val exchange: ExchangeId,
    val badgeTitle: String,
    val badgeSubtitle: String,
    val canvasColor: Color,
    val surfaceColor: Color,
    val elevatedColor: Color,
    val borderColor: Color,
    val accentColor: Color,
    val accentSoft: Color,
    val buyColor: Color,
    val buySoft: Color,
    val sellColor: Color,
    val sellSoft: Color,
    val textPrimary: Color,
    val textMuted: Color,
)

fun exchangeThemeFor(exchange: ExchangeId): ExchangeThemeSpec = when (exchange) {
    ExchangeId.POLONIEX -> ExchangeThemeSpec(
        exchange = ExchangeId.POLONIEX,
        badgeTitle = "POLONIEX",
        badgeSubtitle = "SPOT v3",
        canvasColor = Color(0xFF0F1419),
        surfaceColor = Color(0xFF171E26),
        elevatedColor = Color(0xFF1F2833),
        borderColor = Color(0xFF283342),
        accentColor = Color(0xFF00B8A9),
        accentSoft = Color(0xFF0F3534),
        buyColor = Color(0xFF00C087),
        buySoft = Color(0xFF10342A),
        sellColor = Color(0xFFF6465D),
        sellSoft = Color(0xFF3A1A22),
        textPrimary = Color(0xFFEAECEF),
        textMuted = Color(0xFF848E9C),
    )
    ExchangeId.GATE_IO -> ExchangeThemeSpec(
        exchange = ExchangeId.GATE_IO,
        badgeTitle = "Gate.io",
        badgeSubtitle = "SPOT v4",
        canvasColor = Color(0xFF0B0E11),
        surfaceColor = Color(0xFF141921),
        elevatedColor = Color(0xFF1D2430),
        borderColor = Color(0xFF252E3D),
        accentColor = Color(0xFF3B71FE),
        accentSoft = Color(0xFF15254A),
        buyColor = Color(0xFF16C784),
        buySoft = Color(0xFF0E3226),
        sellColor = Color(0xFFEA3943),
        sellSoft = Color(0xFF39191D),
        textPrimary = Color(0xFFF0F4F8),
        textMuted = Color(0xFF7D8A99),
    )
}

@Composable
fun ExchangeTickerHeader(
    theme: ExchangeThemeSpec,
    symbol: String,
    ticker: ExchangeTicker?,
) {
    val changeVal = ticker?.changePercent24h?.toDoubleOrNull() ?: 0.0
    val isUp = changeVal >= 0.0
    val priceColor = if (ticker == null) theme.textPrimary else if (isUp) theme.buyColor else theme.sellColor
    val pairLabel = symbol.replace("_", "/")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = theme.surfaceColor,
        border = BorderStroke(1.dp, theme.borderColor),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = pairLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = theme.textPrimary,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = theme.accentSoft,
                        ) {
                            Text(
                                text = "${theme.badgeTitle} • ${theme.badgeSubtitle}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                                color = theme.accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = ticker?.lastPrice ?: "Memuat…",
                        style = MonoDataText.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFamily,
                        ),
                        color = priceColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (ticker != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isUp) theme.buySoft else theme.sellSoft,
                        ) {
                            Text(
                                text = "${if (isUp) "+" else ""}${ticker.changePercent24h}%  (24j)",
                                style = MonoDataText.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = if (isUp) theme.buyColor else theme.sellColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CompactStatRow("24j High", ticker?.high24h ?: "—", theme)
                    CompactStatRow("24j Low", ticker?.low24h ?: "—", theme)
                    CompactStatRow("24j Vol", formatCompactVolume(ticker?.quoteVolume24h), theme)
                }
            }
        }
    }
}

@Composable
private fun CompactStatRow(label: String, value: String, theme: ExchangeThemeSpec) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = theme.textMuted)
        Text(
            text = value,
            style = MonoDataText.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
            color = theme.textPrimary,
            maxLines = 1,
        )
    }
}

@Composable
fun ExchangeCandlestickCard(
    theme: ExchangeThemeSpec,
    candles: List<ExchangeCandle>,
    selectedTimeframe: String,
    isLoading: Boolean,
    onSelectTimeframe: (String) -> Unit,
) {
    val timeframes = remember { listOf("15M", "1H", "4H", "1D") }
    val minLow = remember(candles) { candles.minOfOrNull { it.low } ?: 0.0 }
    val maxHigh = remember(candles) { candles.maxOfOrNull { it.high } ?: 0.0 }
    val lastCandle = candles.lastOrNull()
    val lastClose = lastCandle?.close

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trading_candlestick_card"),
        shape = RoundedCornerShape(16.dp),
        color = theme.surfaceColor,
        border = BorderStroke(1.dp, theme.borderColor),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    timeframes.forEach { tf ->
                        val active = tf == selectedTimeframe.uppercase(Locale.US)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) theme.accentSoft else Color.Transparent)
                                .clickable { onSelectTimeframe(tf) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("tf_chip_${tf.lowercase(Locale.US)}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tf,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (active) theme.accentColor else theme.textMuted,
                            )
                        }
                    }
                }
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = theme.accentColor,
                    )
                } else if (lastClose != null) {
                    Text(
                        text = "MA7 • ${formatPriceShort(lastClose)}",
                        style = MonoDataText.copy(fontSize = 11.sp),
                        color = Color(0xFFF5B700),
                    )
                }
            }

            if (lastCandle != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isBull = lastCandle.close >= lastCandle.open
                    val ohlcColor = if (isBull) theme.buyColor else theme.sellColor
                    Text("O ${formatPriceShort(lastCandle.open)}", style = MonoDataText.copy(fontSize = 10.sp), color = theme.textMuted)
                    Text("H ${formatPriceShort(lastCandle.high)}", style = MonoDataText.copy(fontSize = 10.sp), color = theme.buyColor)
                    Text("L ${formatPriceShort(lastCandle.low)}", style = MonoDataText.copy(fontSize = 10.sp), color = theme.sellColor)
                    Text("C ${formatPriceShort(lastCandle.close)}", style = MonoDataText.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = ohlcColor)
                }
            }

            if (candles.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.canvasColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isLoading) "Memuat grafik candlestick…" else "Grafik candle belum tersedia dari server",
                        style = MaterialTheme.typography.bodySmall,
                        color = theme.textMuted,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(theme.canvasColor)
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val visible = candles.takeLast(40)
                        val hi = visible.maxOf { it.high }
                        val lo = visible.minOf { it.low }
                        val priceRange = (hi - lo).takeIf { it > 0.0 } ?: (hi * 0.01).coerceAtLeast(1e-8)
                        val maxVol = visible.maxOf { it.volume }.takeIf { it > 0.0 } ?: 1.0

                        val chartHeight = size.height * 0.78f
                        val volTop = size.height * 0.82f
                        val volHeight = size.height * 0.16f
                        val gridColor = theme.borderColor.copy(alpha = 0.5f)

                        // Subtle horizontal grid lines
                        for (i in 0..3) {
                            val y = (chartHeight / 3f) * i
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        }

                        val slotW = size.width / visible.size.toFloat()
                        val bodyW = (slotW * 0.62f).coerceAtLeast(2.5f)

                        visible.forEachIndexed { idx, c ->
                            val isBull = c.close >= c.open
                            val color = if (isBull) theme.buyColor else theme.sellColor
                            val cx = idx * slotW + slotW / 2f

                            val yHigh = chartHeight - ((c.high - lo) / priceRange).toFloat() * chartHeight
                            val yLow = chartHeight - ((c.low - lo) / priceRange).toFloat() * chartHeight
                            val yOpen = chartHeight - ((c.open - lo) / priceRange).toFloat() * chartHeight
                            val yClose = chartHeight - ((c.close - lo) / priceRange).toFloat() * chartHeight

                            drawLine(
                                color = color,
                                start = Offset(cx, yHigh),
                                end = Offset(cx, yLow),
                                strokeWidth = 1.6f,
                                cap = StrokeCap.Round,
                            )
                            val topBody = minOf(yOpen, yClose)
                            val bodyH = kotlin.math.abs(yClose - yOpen).coerceAtLeast(2f)
                            drawRect(
                                color = color,
                                topLeft = Offset(cx - bodyW / 2f, topBody),
                                size = Size(bodyW, bodyH),
                            )

                            val vh = ((c.volume / maxVol).toFloat() * volHeight).coerceAtLeast(1.5f)
                            drawRect(
                                color = color.copy(alpha = 0.4f),
                                topLeft = Offset(cx - bodyW / 2f, volTop + (volHeight - vh)),
                                size = Size(bodyW, vh),
                            )
                        }

                        // MA7 moving average overlay line (web exchange style)
                        val maColor = Color(0xFFF5B700)
                        var prevMaPoint: Offset? = null
                        visible.forEachIndexed { idx, _ ->
                            val startIdx = (idx - 6).coerceAtLeast(0)
                            val avg = visible.subList(startIdx, idx + 1).map { it.close }.average()
                            val cx = idx * slotW + slotW / 2f
                            val yMa = chartHeight - ((avg - lo) / priceRange).toFloat() * chartHeight
                            val currPoint = Offset(cx, yMa)
                            prevMaPoint?.let { prev ->
                                drawLine(
                                    color = maColor.copy(alpha = 0.85f),
                                    start = prev,
                                    end = currPoint,
                                    strokeWidth = 2f,
                                    cap = StrokeCap.Round,
                                )
                            }
                            prevMaPoint = currPoint
                        }

                        // Dashed last close line
                        val latest = visible.last()
                        val yLast = chartHeight - ((latest.close - lo) / priceRange).toFloat() * chartHeight
                        drawLine(
                            color = theme.accentColor.copy(alpha = 0.85f),
                            start = Offset(0f, yLast),
                            end = Offset(size.width, yLast),
                            strokeWidth = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                        )
                    }

                    Text(
                        text = formatPriceShort(maxHigh),
                        style = MonoDataText.copy(fontSize = 9.sp),
                        color = theme.textMuted,
                        modifier = Modifier.align(Alignment.TopEnd).padding(end = 2.dp),
                    )
                    Text(
                        text = formatPriceShort(minLow),
                        style = MonoDataText.copy(fontSize = 9.sp),
                        color = theme.textMuted,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 26.dp),
                    )
                }
            }
        }
    }
}

/**
 * Poloniex-style side-by-side Bids | Asks depth order book with shaded fill bars.
 */
@Composable
fun PoloniexHorizontalOrderBook(
    theme: ExchangeThemeSpec,
    book: ExchangeOrderBook,
    onSelectPrice: (String) -> Unit,
) {
    val bids = book.bids.take(6)
    val asks = book.asks.take(6)
    val maxQty = remember(bids, asks) {
        (bids + asks).maxOfOrNull { it.quantity.toDoubleOrNull() ?: 0.0 }?.takeIf { it > 0.0 } ?: 1.0
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = theme.surfaceColor,
        border = BorderStroke(1.dp, theme.borderColor),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Order Book (Depth)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = theme.textPrimary)
                Text("Ketuk harga → isi Limit", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = theme.textMuted)
            }
            OrderBookDepthRatioBar(theme = theme, book = book)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Jumlah", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = theme.textMuted)
                        Text("Bid (Beli)", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = theme.buyColor)
                    }
                    bids.forEach { entry ->
                        DepthBookRow(
                            entry = entry,
                            maxQty = maxQty,
                            priceColor = theme.buyColor,
                            barColor = theme.buyColor.copy(alpha = 0.16f),
                            textColor = theme.textPrimary,
                            priceOnLeft = false,
                            onClick = { onSelectPrice(entry.price) },
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ask (Jual)", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = theme.sellColor)
                        Text("Jumlah", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = theme.textMuted)
                    }
                    asks.forEach { entry ->
                        DepthBookRow(
                            entry = entry,
                            maxQty = maxQty,
                            priceColor = theme.sellColor,
                            barColor = theme.sellColor.copy(alpha = 0.16f),
                            textColor = theme.textPrimary,
                            priceOnLeft = true,
                            onClick = { onSelectPrice(entry.price) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Gate.io-style vertical depth order book with asks on top, bold mid-price spread, and bids below.
 */
@Composable
fun GateIoVerticalOrderBook(
    theme: ExchangeThemeSpec,
    book: ExchangeOrderBook?,
    lastPrice: String?,
    onSelectPrice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val asks = remember(book) { book?.asks?.take(6)?.reversed().orEmpty() }
    val bids = remember(book) { book?.bids?.take(6).orEmpty() }
    val maxQty = remember(asks, bids) {
        (asks + bids).maxOfOrNull { it.quantity.toDoubleOrNull() ?: 0.0 }?.takeIf { it > 0.0 } ?: 1.0
    }
    val spreadText = remember(book) {
        val bestAsk = book?.asks?.firstOrNull()?.price?.toDoubleOrNull()
        val bestBid = book?.bids?.firstOrNull()?.price?.toDoubleOrNull()
        if (bestAsk != null && bestBid != null && bestAsk > 0) {
            val pct = ((bestAsk - bestBid) / bestAsk) * 100.0
            String.format(Locale.US, "Spread %.2f%%", pct.coerceAtLeast(0.0))
        } else "—"
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(theme.canvasColor)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Harga", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = theme.textMuted)
            Text("Jumlah", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = theme.textMuted)
        }
        OrderBookDepthRatioBar(theme = theme, book = book)
        if (asks.isEmpty() && bids.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(200.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Memuat book…", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
            }
        } else {
            asks.forEach { entry ->
                DepthBookRow(
                    entry = entry,
                    maxQty = maxQty,
                    priceColor = theme.sellColor,
                    barColor = theme.sellColor.copy(alpha = 0.16f),
                    textColor = theme.textPrimary,
                    priceOnLeft = true,
                    onClick = { onSelectPrice(entry.price) },
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = theme.elevatedColor,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = lastPrice ?: "—",
                        style = MonoDataText.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = theme.accentColor,
                        maxLines = 1,
                    )
                    Text(
                        text = spreadText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = theme.textMuted,
                    )
                }
            }

            bids.forEach { entry ->
                DepthBookRow(
                    entry = entry,
                    maxQty = maxQty,
                    priceColor = theme.buyColor,
                    barColor = theme.buyColor.copy(alpha = 0.16f),
                    textColor = theme.textPrimary,
                    priceOnLeft = true,
                    onClick = { onSelectPrice(entry.price) },
                )
            }
        }
    }
}

@Composable
private fun DepthBookRow(
    entry: OrderBookEntry,
    maxQty: Double,
    priceColor: Color,
    barColor: Color,
    textColor: Color,
    priceOnLeft: Boolean,
    onClick: () -> Unit,
) {
    val qtyNum = entry.quantity.toDoubleOrNull() ?: 0.0
    val ratio = (qtyNum / maxQty).toFloat().coerceIn(0.04f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .align(if (priceOnLeft) Alignment.CenterEnd else Alignment.CenterStart)
                .fillMaxWidth(ratio)
                .height(24.dp)
                .background(barColor),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (priceOnLeft) {
                Text(entry.price.take(9), style = MonoDataText.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium), color = priceColor, maxLines = 1)
                Text(formatQtyShort(entry.quantity), style = MonoDataText.copy(fontSize = 10.5.sp), color = textColor, maxLines = 1)
            } else {
                Text(formatQtyShort(entry.quantity), style = MonoDataText.copy(fontSize = 10.5.sp), color = textColor, maxLines = 1)
                Text(entry.price.take(9), style = MonoDataText.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium), color = priceColor, maxLines = 1)
            }
        }
    }
}

@Composable
fun RecentTradesPanel(
    theme: ExchangeThemeSpec,
    trades: List<ExchangeRecentTrade>,
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = theme.surfaceColor,
        border = BorderStroke(1.dp, theme.borderColor),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Waktu", style = MaterialTheme.typography.labelSmall, color = theme.textMuted, modifier = Modifier.weight(1f))
                Text("Harga", style = MaterialTheme.typography.labelSmall, color = theme.textMuted, modifier = Modifier.weight(1f))
                Text("Jumlah", style = MaterialTheme.typography.labelSmall, color = theme.textMuted)
            }
            if (trades.isEmpty()) {
                Text(
                    text = "Belum ada riwayat transaksi terbaru.",
                    style = MaterialTheme.typography.bodySmall,
                    color = theme.textMuted,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                trades.take(12).forEach { tr ->
                    val isBuy = tr.side.equals("BUY", ignoreCase = true)
                    val timeLabel = if (tr.timestampMs > 0L) timeFmt.format(Date(tr.timestampMs)) else "—"
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(timeLabel, style = MonoDataText.copy(fontSize = 11.sp), color = theme.textMuted, modifier = Modifier.weight(1f))
                        Text(
                            tr.price.take(10),
                            style = MonoDataText.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = if (isBuy) theme.buyColor else theme.sellColor,
                            modifier = Modifier.weight(1f),
                        )
                        Text(formatQtyShort(tr.quantity), style = MonoDataText.copy(fontSize = 11.sp), color = theme.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
fun PercentFillRow(
    theme: ExchangeThemeSpec,
    modifier: Modifier = Modifier,
    onSelectPercent: (Double) -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(0.25 to "25%", 0.50 to "50%", 0.75 to "75%", 1.0 to "100%").forEach { (pct, label) ->
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 38.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSelectPercent(pct) },
                shape = RoundedCornerShape(6.dp),
                color = theme.elevatedColor,
                border = BorderStroke(1.dp, theme.borderColor),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                        color = theme.textMuted,
                    )
                }
            }
        }
    }
}

fun formatPriceShort(value: Double): String {
    return when {
        value >= 1000 -> String.format(Locale.US, "%.2f", value)
        value >= 1 -> String.format(Locale.US, "%.4f", value)
        else -> String.format(Locale.US, "%.6f", value)
    }
}

private fun formatQtyShort(raw: String): String {
    val n = raw.toDoubleOrNull() ?: return raw.take(8)
    return when {
        n >= 1_000_000 -> String.format(Locale.US, "%.2fM", n / 1_000_000.0)
        n >= 10_000 -> String.format(Locale.US, "%.1fK", n / 1_000.0)
        n >= 100 -> String.format(Locale.US, "%.1f", n)
        else -> String.format(Locale.US, "%.3f", n)
    }
}

@Composable
fun OrderBookDepthRatioBar(
    theme: ExchangeThemeSpec,
    book: ExchangeOrderBook?,
    modifier: Modifier = Modifier,
) {
    val bidVol = remember(book) {
        book?.bids?.take(10)?.sumOf { it.quantity.toDoubleOrNull() ?: 0.0 } ?: 0.0
    }
    val askVol = remember(book) {
        book?.asks?.take(10)?.sumOf { it.quantity.toDoubleOrNull() ?: 0.0 } ?: 0.0
    }
    val total = bidVol + askVol
    val bidRatio = if (total > 0.0) (bidVol / total).toFloat().coerceIn(0.08f, 0.92f) else 0.5f
    val bidPct = ((bidRatio * 100f).toInt())
    val askPct = 100 - bidPct

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "Beli $bidPct%",
                style = MonoDataText.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = theme.buyColor,
            )
            Text(
                text = "$askPct% Jual",
                style = MonoDataText.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = theme.sellColor,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(bidRatio)
                    .fillMaxSize()
                    .background(theme.buyColor.copy(alpha = 0.85f)),
            )
            Box(
                modifier = Modifier
                    .weight(1f - bidRatio)
                    .fillMaxSize()
                    .background(theme.sellColor.copy(alpha = 0.85f)),
            )
        }
    }
}

private fun formatCompactVolume(raw: String?): String {
    val n = raw?.toDoubleOrNull() ?: return "—"
    return when {
        n >= 1_000_000 -> String.format(Locale.US, "%.2fM", n / 1_000_000.0)
        n >= 1_000 -> String.format(Locale.US, "%.1fK", n / 1_000.0)
        else -> String.format(Locale.US, "%.2f", n)
    }
}
