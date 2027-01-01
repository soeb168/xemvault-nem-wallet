package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.network.ExchangeOrderBook
import com.example.core.network.OrderBookEntry
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MonoDataText
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/** Palette closely matching classic high-contrast dark spot trading terminals. */
object SpotTradeColors {
    val Background = Color(0xFF131618)
    val Surface = Color(0xFF191D20)
    val InputBg = Color(0xFF23282C)
    val SegmentTrack = Color(0xFF1B2024)
    val Divider = Color(0xFF242A2F)
    val TextPrimary = Color(0xFFEAECEF)
    val TextSecondary = Color(0xFF8C969E)
    val TextMuted = Color(0xFF6B747C)
    val BuyGreen = Color(0xFF169766)
    val BuyGreenBright = Color(0xFF24B87E)
    val BuyBarBg = Color(0xFF24B87E).copy(alpha = 0.14f)
    val SellRed = Color(0xFFD94C58)
    val SellBarBg = Color(0xFFD94C58).copy(alpha = 0.15f)
}

enum class OrderBookViewMode {
    BOTH, BIDS_ONLY, ASKS_ONLY
}

/**
 * Left-column vertical order book matching the spot trading terminal screenshot:
 * Harga(quote) / Jumlah(base), asks in red with depth fill, bold live mid price, bids in green,
 * and precision + view mode selector row at the bottom.
 */
@Composable
fun SpotVerticalOrderBook(
    baseAsset: String,
    quoteAsset: String,
    book: ExchangeOrderBook?,
    lastPrice: String?,
    priceChangePositive: Boolean,
    precisionDecimals: Int,
    viewMode: OrderBookViewMode,
    onSelectPrice: (String) -> Unit,
    onSelectPrecision: (Int) -> Unit,
    onCycleViewMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPrecisionMenu by remember { mutableStateOf(false) }

    val precisionOptions = remember(lastPrice) {
        val p = lastPrice?.toDoubleOrNull() ?: 0.0005
        when {
            p >= 1000 -> listOf(0, 1, 2)
            p >= 1 -> listOf(2, 3, 4)
            else -> listOf(4, 5, 6)
        }
    }

    val effectiveDecimals = remember(precisionDecimals, precisionOptions) {
        if (precisionDecimals in precisionOptions) precisionDecimals else precisionOptions.last()
    }

    val askCount = when (viewMode) {
        OrderBookViewMode.BOTH -> 7
        OrderBookViewMode.ASKS_ONLY -> 14
        OrderBookViewMode.BIDS_ONLY -> 0
    }
    val bidCount = when (viewMode) {
        OrderBookViewMode.BOTH -> 7
        OrderBookViewMode.BIDS_ONLY -> 14
        OrderBookViewMode.ASKS_ONLY -> 0
    }

    val asks = remember(book, askCount) {
        if (askCount == 0) emptyList()
        else book?.asks?.take(askCount)?.reversed().orEmpty()
    }
    val bids = remember(book, bidCount) {
        if (bidCount == 0) emptyList()
        else book?.bids?.take(bidCount).orEmpty()
    }
    val maxQty = remember(asks, bids) {
        (asks + bids).maxOfOrNull { it.quantity.toDoubleOrNull() ?: 0.0 }?.takeIf { it > 0.0 } ?: 1.0
    }

    val midPriceNum = lastPrice?.toDoubleOrNull()
    val midPriceFormatted = remember(midPriceNum, effectiveDecimals) {
        if (midPriceNum == null) "—"
        else formatByDecimals(midPriceNum, effectiveDecimals)
    }
    val usdApprox = remember(midPriceNum, quoteAsset) {
        when {
            midPriceNum == null -> ""
            quoteAsset.equals("USDT", ignoreCase = true) && midPriceNum < 0.01 -> "<$0.01"
            quoteAsset.equals("USDT", ignoreCase = true) -> String.format(Locale.US, "≈$%.2f", midPriceNum)
            else -> ""
        }
    }
    val stepLabel = remember(effectiveDecimals) {
        if (effectiveDecimals == 0) "1"
        else "0." + "0".repeat((effectiveDecimals - 1).coerceAtLeast(0)) + "1"
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Harga($quoteAsset)",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SpotTradeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Jumlah($baseAsset)",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SpotTradeColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (asks.isEmpty() && bids.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Memuat order book…",
                    style = MaterialTheme.typography.labelSmall,
                    color = SpotTradeColors.TextMuted,
                )
            }
        } else {
            // Asks (sell wall)
            asks.forEach { entry ->
                SpotOrderBookRow(
                    entry = entry,
                    decimals = effectiveDecimals,
                    maxQty = maxQty,
                    priceColor = SpotTradeColors.SellRed,
                    barColor = SpotTradeColors.SellBarBg,
                    onClick = { onSelectPrice(entry.price) },
                )
            }

            // Center bold live mid price
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(enabled = lastPrice != null) {
                        lastPrice?.let(onSelectPrice)
                    }
                    .padding(vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = midPriceFormatted,
                    style = MonoDataText.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = JetBrainsMonoFamily,
                    ),
                    color = if (priceChangePositive) SpotTradeColors.BuyGreenBright else SpotTradeColors.SellRed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (usdApprox.isNotEmpty()) {
                    Text(
                        text = usdApprox,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = SpotTradeColors.TextSecondary,
                        maxLines = 1,
                    )
                }
            }

            // Bids (buy wall)
            bids.forEach { entry ->
                SpotOrderBookRow(
                    entry = entry,
                    decimals = effectiveDecimals,
                    maxQty = maxQty,
                    priceColor = SpotTradeColors.BuyGreenBright,
                    barColor = SpotTradeColors.BuyBarBg,
                    onClick = { onSelectPrice(entry.price) },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Bottom precision dropdown + view mode icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = SpotTradeColors.InputBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showPrecisionMenu = true }
                        .testTag("orderbook_precision_btn"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stepLabel,
                            style = MonoDataText.copy(fontSize = 11.sp),
                            color = SpotTradeColors.TextPrimary,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Pilih presisi harga",
                            tint = SpotTradeColors.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                DropdownMenu(
                    expanded = showPrecisionMenu,
                    onDismissRequest = { showPrecisionMenu = false },
                    containerColor = SpotTradeColors.InputBg,
                ) {
                    precisionOptions.forEach { dec ->
                        val lbl = if (dec == 0) "1" else "0." + "0".repeat((dec - 1).coerceAtLeast(0)) + "1"
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = lbl,
                                    color = if (dec == effectiveDecimals) SpotTradeColors.BuyGreenBright else SpotTradeColors.TextPrimary,
                                    style = MonoDataText.copy(fontSize = 12.sp),
                                )
                            },
                            onClick = {
                                onSelectPrecision(dec)
                                showPrecisionMenu = false
                            },
                        )
                    }
                }
            }

            // Order book display toggle icon (both / bids / asks)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(SpotTradeColors.InputBg)
                    .clickable(onClick = onCycleViewMode)
                    .testTag("orderbook_mode_btn"),
                contentAlignment = Alignment.Center,
            ) {
                OrderBookModeGlyph(viewMode = viewMode)
            }
        }
    }
}

@Composable
private fun OrderBookModeGlyph(viewMode: OrderBookViewMode) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val leftW = w * 0.4f
        val rightX = w * 0.52f
        val rightW = w * 0.48f
        val barH = h * 0.2f
        val muted = SpotTradeColors.TextMuted

        when (viewMode) {
            OrderBookViewMode.BOTH -> {
                drawRect(SpotTradeColors.SellRed, Offset(0f, 0f), androidx.compose.ui.geometry.Size(leftW, h * 0.45f))
                drawRect(SpotTradeColors.BuyGreenBright, Offset(0f, h * 0.55f), androidx.compose.ui.geometry.Size(leftW, h * 0.45f))
            }
            OrderBookViewMode.BIDS_ONLY -> {
                drawRect(SpotTradeColors.BuyGreenBright, Offset(0f, 0f), androidx.compose.ui.geometry.Size(leftW, h))
            }
            OrderBookViewMode.ASKS_ONLY -> {
                drawRect(SpotTradeColors.SellRed, Offset(0f, 0f), androidx.compose.ui.geometry.Size(leftW, h))
            }
        }
        drawRect(muted, Offset(rightX, 0f), androidx.compose.ui.geometry.Size(rightW, barH))
        drawRect(muted, Offset(rightX, h * 0.4f), androidx.compose.ui.geometry.Size(rightW, barH))
        drawRect(muted, Offset(rightX, h * 0.8f), androidx.compose.ui.geometry.Size(rightW, barH))
    }
}

@Composable
private fun SpotOrderBookRow(
    entry: OrderBookEntry,
    decimals: Int,
    maxQty: Double,
    priceColor: Color,
    barColor: Color,
    onClick: () -> Unit,
) {
    val qtyNum = entry.quantity.toDoubleOrNull() ?: 0.0
    val ratio = (qtyNum / maxQty).toFloat().coerceIn(0.04f, 1f)
    val priceDisplay = remember(entry.price, decimals) {
        entry.price.toDoubleOrNull()?.let { formatByDecimals(it, decimals) } ?: entry.price.take(9)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(2.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(ratio)
                .fillMaxHeight()
                .background(barColor),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = priceDisplay,
                style = MonoDataText.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = priceColor,
                maxLines = 1,
            )
            Text(
                text = formatOrderQtyCompact(entry.quantity),
                style = MonoDataText.copy(fontSize = 11.5.sp),
                color = SpotTradeColors.TextPrimary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Right-column order input box styled like Gate.io/classic dark spot terminal:
 * rounded charcoal surface, numeric input left, unit label right.
 */
@Composable
fun SpotNumericInputBox(
    value: String,
    placeholder: String,
    unit: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean = true,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SpotTradeColors.InputBg,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = SpotTradeColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = { raw ->
                        val sanitized = raw.replace(',', '.')
                        if (sanitized.isEmpty() || sanitized.matches(Regex("^\\d*\\.?\\d*$"))) {
                            onValueChange(sanitized)
                        }
                    },
                    enabled = enabled,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = TextStyle(
                        color = if (enabled) SpotTradeColors.TextPrimary else SpotTradeColors.TextMuted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = JetBrainsMonoFamily,
                    ),
                    cursorBrush = SolidColor(SpotTradeColors.BuyGreenBright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(testTag),
                )
            }
            if (unit.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = SpotTradeColors.TextPrimary.copy(alpha = if (enabled) 0.9f else 0.45f),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Interactive 5-node stepped percentage slider with hollow white-ring thumb matching the screenshot.
 */
@Composable
fun SpotPercentSlider(
    fraction: Float,
    activeColor: Color,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val ratio = ((offset.x - 10.dp.toPx()) / (size.width - 20.dp.toPx())).coerceIn(0f, 1f)
                    val snapped = if (abs(ratio - round(ratio * 4f) / 4f) < 0.07f) round(ratio * 4f) / 4f else ratio
                    onFractionChange(snapped)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ratio = ((change.position.x - 10.dp.toPx()) / (size.width - 20.dp.toPx())).coerceIn(0f, 1f)
                    onFractionChange(ratio)
                }
            }
            .testTag("order_percent_slider"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 10.dp.toPx()
            val trackW = (size.width - pad * 2f).coerceAtLeast(1f)
            val cy = size.height / 2f
            val trackColor = Color(0xFF2E353B)

            // Base track line
            drawLine(
                color = trackColor,
                start = Offset(pad, cy),
                end = Offset(pad + trackW, cy),
                strokeWidth = 2.dp.toPx(),
            )
            // Filled active track line
            val thumbX = pad + trackW * clamped
            if (clamped > 0f) {
                drawLine(
                    color = activeColor,
                    start = Offset(pad, cy),
                    end = Offset(thumbX, cy),
                    strokeWidth = 2.dp.toPx(),
                )
            }
            // 5 tick nodes at 0%, 25%, 50%, 75%, 100%
            val stops = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
            stops.forEach { stop ->
                val x = pad + trackW * stop
                val reached = clamped >= stop - 0.01f
                drawCircle(
                    color = SpotTradeColors.Background,
                    radius = 4.dp.toPx(),
                    center = Offset(x, cy),
                )
                drawCircle(
                    color = if (reached) activeColor else Color(0xFF3E464D),
                    radius = 2.5.dp.toPx(),
                    center = Offset(x, cy),
                )
            }
            // Hollow circle thumb
            drawCircle(
                color = SpotTradeColors.Background,
                radius = 7.dp.toPx(),
                center = Offset(thumbX, cy),
            )
            drawCircle(
                color = SpotTradeColors.TextPrimary,
                radius = 6.dp.toPx(),
                center = Offset(thumbX, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx()),
            )
        }
    }
}

@Composable
fun SpotSideToggle(
    orderSide: String,
    buyLabel: String,
    sellLabel: String,
    onSideChange: (String) -> Unit,
) {
    val isBuy = orderSide == "BUY"
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = SpotTradeColors.SegmentTrack,
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (isBuy) SpotTradeColors.BuyGreen else Color.Transparent)
                    .clickable { onSideChange("BUY") }
                    .testTag("order_side_buy"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = buyLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    ),
                    color = if (isBuy) Color.White else SpotTradeColors.TextSecondary,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (!isBuy) SpotTradeColors.SellRed else Color.Transparent)
                    .clickable { onSideChange("SELL") }
                    .testTag("order_side_sell"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = sellLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    ),
                    color = if (!isBuy) Color.White else SpotTradeColors.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SpotOrderTypeSelector(
    orderType: String,
    onTypeChange: (String) -> Unit,
    onInfoClick: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = if (orderType == "LIMIT") "Limit" else "Market"

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = SpotTradeColors.InputBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = true }
                .testTag("order_type_dropdown"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onInfoClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Info tipe order",
                        tint = SpotTradeColors.TextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        ),
                        color = SpotTradeColors.TextPrimary,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Pilih tipe order",
                    tint = SpotTradeColors.TextPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = SpotTradeColors.InputBg,
        ) {
            listOf("LIMIT" to "Limit", "MARKET" to "Market").forEach { (code, title) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = title,
                            color = if (orderType == code) SpotTradeColors.BuyGreenBright else SpotTradeColors.TextPrimary,
                            fontWeight = if (orderType == code) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        onTypeChange(code)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun SpotSummaryDottedRow(
    label: String,
    value: String,
    showAddIcon: Boolean = false,
    onAddClick: (() -> Unit)? = null,
    onLabelClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = SpotTradeColors.TextSecondary,
            maxLines = 1,
            modifier = Modifier
                .then(
                    if (onLabelClick != null) Modifier.clickable(onClick = onLabelClick) else Modifier
                )
                .drawBehind {
                    val y = size.height + 1.dp.toPx()
                    drawLine(
                        color = SpotTradeColors.TextMuted.copy(alpha = 0.65f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f),
                    )
                },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MonoDataText.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = SpotTradeColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showAddIcon && onAddClick != null) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onAddClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddCircleOutline,
                        contentDescription = "Hubungkan API Key",
                        tint = SpotTradeColors.BuyGreenBright,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

fun formatByDecimals(value: Double, decimals: Int): String {
    return String.format(Locale.US, "%.${decimals.coerceIn(0, 8)}f", value)
}

fun formatOrderQtyCompact(raw: String): String {
    val n = raw.toDoubleOrNull() ?: return raw.take(7)
    return when {
        n >= 1_000_000 -> String.format(Locale.US, "%.2fM", n / 1_000_000.0)
        n >= 1_000 -> String.format(Locale.US, "%.2fK", n / 1_000.0)
        n >= 10 -> String.format(Locale.US, "%.2f", n)
        else -> String.format(Locale.US, "%.4f", n)
    }
}
