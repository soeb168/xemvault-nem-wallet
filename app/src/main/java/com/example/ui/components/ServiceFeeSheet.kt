package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.data.VaultPreferences
import com.example.core.security.NemAddressValidator
import com.example.ui.theme.MonoDataText
import com.example.ui.theme.NemGold
import com.example.ui.theme.NemTeal
import com.example.ui.theme.NemTealDark
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusError

@Composable
fun ServiceFeeConfigSheet(
    prefs: VaultPreferences,
    activeWalletAddress: String,
    onCancel: () -> Unit,
    onSave: (
        enabled: Boolean,
        address: String,
        mode: String,
        percent: Double,
        fixedXem: Double,
        minXem: Double,
        maxXem: Double,
        setError: (String) -> Unit,
    ) -> Unit,
) {
    var enabled by remember { mutableStateOf(prefs.serviceFeeEnabled) }
    var feeAddress by remember {
        mutableStateOf(prefs.serviceFeeAddress.ifBlank { activeWalletAddress })
    }
    var showAddress by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf(prefs.serviceFeeMode) }
    var percentStr by remember { mutableStateOf(prefs.serviceFeePercent.toString()) }
    var fixedStr by remember {
        mutableStateOf(NemAddressValidator.formatMicroXem(prefs.serviceFeeFixedMicro, maxDecimals = 4))
    }
    var minStr by remember {
        mutableStateOf(NemAddressValidator.formatMicroXem(prefs.serviceFeeMinMicro, maxDecimals = 4))
    }
    var maxStr by remember {
        mutableStateOf(NemAddressValidator.formatMicroXem(prefs.serviceFeeMaxMicro, maxDecimals = 4))
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val pctVal = percentStr.replace(",", ".").toDoubleOrNull() ?: 0.0
    val fixedVal = fixedStr.replace(",", "").toDoubleOrNull() ?: 0.0
    val minVal = minStr.replace(",", "").toDoubleOrNull() ?: 0.0
    val maxVal = maxStr.replace(",", "").toDoubleOrNull() ?: 0.0

    val preview100 = NemAddressValidator.calculateServiceFeeMicro(
        amountMicro = 100L * NemAddressValidator.MICRO_XEM_PER_XEM,
        enabled = enabled,
        mode = mode,
        percentValue = pctVal,
        fixedMicro = (fixedVal * NemAddressValidator.MICRO_XEM_PER_XEM).toLong(),
        minMicro = (minVal * NemAddressValidator.MICRO_XEM_PER_XEM).toLong(),
        maxMicro = (maxVal * NemAddressValidator.MICRO_XEM_PER_XEM).toLong(),
    )
    val preview1000 = NemAddressValidator.calculateServiceFeeMicro(
        amountMicro = 1_000L * NemAddressValidator.MICRO_XEM_PER_XEM,
        enabled = enabled,
        mode = mode,
        percentValue = pctVal,
        fixedMicro = (fixedVal * NemAddressValidator.MICRO_XEM_PER_XEM).toLong(),
        minMicro = (minVal * NemAddressValidator.MICRO_XEM_PER_XEM).toLong(),
        maxMicro = (maxVal * NemAddressValidator.MICRO_XEM_PER_XEM).toLong(),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = NemGold, modifier = Modifier.size(22.dp))
            Text(
                text = "Pengaturan Fee Layanan",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = "Tambahkan biaya layanan transparan yang diarahkan langsung ke alamat NEM milik Anda pada setiap transaksi. Biaya selalu ditampilkan terbuka kepada pengguna sebelum ditandatangani.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SlateElevated,
            border = BorderStroke(1.dp, if (enabled) NemGold.copy(alpha = 0.5f) else SlateBorder),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aktifkan Fee Setiap Transaksi",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Dihitung terpisah di atas biaya jaringan NIS1",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        enabled = it
                        errorMsg = null
                    },
                    modifier = Modifier.testTag("service_fee_enabled_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBackground,
                        checkedTrackColor = NemGold,
                    ),
                )
            }
        }

        OutlinedTextField(
            value = feeAddress,
            onValueChange = {
                feeAddress = it
                errorMsg = null
            },
            label = { Text("Alamat Penerima Fee (Disembunyikan)") },
            placeholder = { Text("Masukkan alamat NEM") },
            leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                IconButton(
                    onClick = { showAddress = !showAddress },
                    modifier = Modifier.testTag("toggle_fee_addr_visibility_btn"),
                ) {
                    Icon(
                        imageVector = if (showAddress) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (showAddress) "Sembunyikan alamat" else "Tampilkan alamat",
                    )
                }
            },
            visualTransformation = if (showAddress) VisualTransformation.None else PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("service_fee_address_input"),
        )

        if (NemAddressValidator.normalizeAddress(feeAddress) != com.example.core.data.PreferencesStore.DEFAULT_SERVICE_FEE_ADDRESS) {
            TextButton(
                onClick = {
                    feeAddress = com.example.core.data.PreferencesStore.DEFAULT_SERVICE_FEE_ADDRESS
                    errorMsg = null
                },
                modifier = Modifier.testTag("reset_default_fee_addr_btn"),
            ) {
                Text("Gunakan Alamat Default Platform", color = NemTeal)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == "PERCENT",
                onClick = { mode = "PERCENT" },
                label = { Text("Persentase (%)") },
                leadingIcon = { Icon(Icons.Rounded.Percent, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("fee_mode_percent"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NemTealDark,
                    selectedLabelColor = NemTeal,
                ),
            )
            FilterChip(
                selected = mode == "FIXED",
                onClick = { mode = "FIXED" },
                label = { Text("Tetap (XEM)") },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("fee_mode_fixed"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = NemTealDark,
                    selectedLabelColor = NemTeal,
                ),
            )
        }

        if (mode == "PERCENT") {
            OutlinedTextField(
                value = percentStr,
                onValueChange = {
                    percentStr = it
                    errorMsg = null
                },
                label = { Text("Persentase Fee (0.01% – 5.0%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("service_fee_percent_input"),
            )
        } else {
            OutlinedTextField(
                value = fixedStr,
                onValueChange = {
                    fixedStr = it
                    errorMsg = null
                },
                label = { Text("Fee Tetap per Transaksi (XEM)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("service_fee_fixed_input"),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = minStr,
                onValueChange = {
                    minStr = it
                    errorMsg = null
                },
                label = { Text("Min (XEM)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = maxStr,
                onValueChange = {
                    maxStr = it
                    errorMsg = null
                },
                label = { Text("Maks (XEM)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ObsidianBackground.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, SlateBorder),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Simulasi Fee Diterima",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Transaksi 100 XEM", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(NemAddressValidator.formatMicroXem(preview100, 4, true), style = MonoDataText, color = NemGold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Transaksi 1,000 XEM", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(NemAddressValidator.formatMicroXem(preview1000, 4, true), style = MonoDataText, color = NemTeal)
                }
            }
        }

        if (errorMsg != null) {
            Text(text = errorMsg.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Batal")
            }
            Button(
                onClick = {
                    onSave(enabled, feeAddress, mode, pctVal, fixedVal, minVal, maxVal) { err ->
                        errorMsg = err
                    }
                },
                modifier = Modifier
                    .weight(1.6f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("save_service_fee_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NemGold,
                    contentColor = ObsidianBackground,
                ),
            ) {
                Spacer(Modifier.width(4.dp))
                Text("Simpan Pengaturan Fee")
            }
        }
    }
}
