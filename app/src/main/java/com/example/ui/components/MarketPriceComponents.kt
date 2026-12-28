package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.i18n.WorldCatalog
import com.example.ui.MarketState
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemCyan
import com.example.ui.theme.NemCyanDark
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorDark
import java.util.Locale

@Composable
fun XemPriceBannerCard(
    market: MarketState,
    currencyCode: String,
    balanceXem: Double,
    onRefreshPrice: () -> Unit,
    onOpenAllCurrencies: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val unitPrice = market.priceIn(currencyCode)
    val totalFiat = unitPrice * balanceXem
    val isUp = market.change24hPercent >= 0.0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("xem_price_banner_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CurrencyExchange,
                        contentDescription = null,
                        tint = NemCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "${strings.xemUnitPrice} ($currencyCode)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (unitPrice > 0.0) {
                                WorldCatalog.formatFiatAmount(unitPrice, currencyCode, isUnitPrice = true)
                            } else {
                                "Memuat…"
                            },
                            style = MonoDataText.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = MaterialTheme.typography.titleMedium.fontSize,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                if (market.xemUsdPrice > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isUp) NemTealDark else StatusErrorDark,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (isUp) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                                contentDescription = null,
                                tint = if (isUp) NemTeal else StatusError,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = String.format(Locale.US, "%+.2f%%", market.change24hPercent),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isUp) NemTeal else StatusError,
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefreshPrice,
                    enabled = !market.isLoading,
                    modifier = Modifier.testTag("refresh_price_btn"),
                ) {
                    if (market.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NemCyan)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Perbarui harga XEM", tint = NemCyan)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (balanceXem > 0.0 && unitPrice > 0.0) {
                            "≈ ${WorldCatalog.formatFiatAmount(totalFiat, currencyCode)}"
                        } else {
                            "Sumber: ${market.priceSource} • ${market.fxRates.size} kurs dunia"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (balanceXem > 0.0 && unitPrice > 0.0) NemTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onOpenAllCurrencies,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_all_currencies_btn"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, NemCyan.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = strings.allCurrencies,
                        style = MaterialTheme.typography.labelMedium,
                        color = NemCyan,
                    )
                }
            }
        }
    }
}

@Composable
fun AllCurrenciesSheetContent(
    market: MarketState,
    selectedCurrencyCode: String,
    balanceXem: Double,
    onSelectCurrency: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    val allCurrencies = remember(market.fxRates) {
        WorldCatalog.getAllCurrencies(extraCodes = market.fxRates.keys)
    }
    val filtered = remember(allCurrencies, query) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) allCurrencies
        else allCurrencies.filter {
            it.code.lowercase(Locale.US).contains(q) ||
                it.name.lowercase(Locale.US).contains(q) ||
                it.symbol.lowercase(Locale.US).contains(q)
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
            text = "${strings.allCurrencies} (${allCurrencies.size})",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Harga 1 XEM dan nilai saldo Anda dikonversi langsung ke semua mata uang dunia. Ketuk mata uang untuk menjadikannya mata uang utama.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Cari IDR, USD, EUR, JPY, SAR, GBP…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("all_currencies_search_input"),
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.code }) { currency ->
                val isSelected = currency.code.equals(selectedCurrencyCode, ignoreCase = true)
                val unitPrice = market.priceIn(currency.code)
                val convertedBalance = unitPrice * balanceXem
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectCurrency(currency.code) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = currency.code,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelected) NemCyan else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = currency.symbol,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (isSelected) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NemCyan, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                text = currency.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (unitPrice > 0.0) {
                                    "1 XEM = ${WorldCatalog.formatFiatAmount(unitPrice, currency.code, isUnitPrice = true)}"
                                } else "Kurs belum tersedia",
                                style = MonoDataText.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (unitPrice > 0.0) {
                                    WorldCatalog.formatFiatAmount(convertedBalance, currency.code)
                                } else "—",
                                style = MonoDataText.copy(fontWeight = FontWeight.Bold),
                                color = if (isSelected) NemTeal else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
