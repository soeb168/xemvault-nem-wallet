package com.example.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.WorldCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.xemDataStore: DataStore<Preferences> by preferencesDataStore(name = "xemvault_prefs")

data class VaultPreferences(
    val autoNodeEnabled: Boolean = true,
    val selectedNetwork: String = "MAINNET", // MAINNET or TESTNET
    val activeNodeUrl: String = "https://arasio.tsvr.net:7891",
    val defaultNodeUrl: String = "https://arasio.tsvr.net:7891",
    val syncIntervalSeconds: Int = 60,
    val lastGlobalSyncMs: Long = 0L,
    val highSpeedParallelSync: Boolean = true,
    // Transparent owner service fee settings (disabled by default; replaced by voluntary Traktir Kopi)
    val serviceFeeEnabled: Boolean = false,
    val serviceFeeAddress: String = PreferencesStore.DEFAULT_SERVICE_FEE_ADDRESS,
    val serviceFeeMode: String = "PERCENT", // "PERCENT" or "FIXED"
    val serviceFeePercent: Double = 0.25,
    val serviceFeeFixedMicro: Long = 500_000L, // 0.5 XEM
    val serviceFeeMinMicro: Long = 100_000L,   // 0.1 XEM
    val serviceFeeMaxMicro: Long = 25_000_000L, // 25 XEM
    val verifiedFeeReceivedMicro: Long = 0L,
    val verifiedFeeTxCount: Int = 0,
    val lastFeeSyncMs: Long = 0L,
    // Global language, currency, theme & security shield
    val languageCode: String = WorldCatalog.resolveDeviceLanguageCode(),
    val followDeviceLanguage: Boolean = true,
    val fiatCurrencyCode: String = "IDR",
    val themeMode: String = "DARK", // "DARK", "LIGHT", "SYSTEM"
    val screenShieldEnabled: Boolean = true,
    val txNotificationsEnabled: Boolean = true,
    val txNotificationSoundEnabled: Boolean = true,
    val autoCheckUpdatesEnabled: Boolean = true,
    val contactSheetUrl: String = PreferencesStore.DEFAULT_CONTACT_SHEET_URL,
    // Wallet lock (Password, Pattern, Fingerprint/Biometric)
    val walletLockEnabled: Boolean = false,
    val walletLockType: String = "NONE", // "NONE", "PASSWORD", "PATTERN", "BIOMETRIC"
    val lockPasswordHash: String = "",
    val lockPasswordSalt: String = "",
    val lockPatternHash: String = "",
    val lockPatternSalt: String = "",
    val lockBiometricEnabled: Boolean = false,
    val autoLockOnBackground: Boolean = true,
    // Cached live market price & world FX rates
    val cachedXemUsdPrice: Double = 0.0,
    val cachedXemChange24h: Double = 0.0,
    val cachedFxRatesJson: String = "",
    val lastPriceSyncMs: Long = 0L,
    // Encrypted Exchange API credentials (stored via Android Keystore AES-256-GCM only)
    val poloniexApiKeyEnc: String = "",
    val poloniexApiSecretEnc: String = "",
    val gateIoApiKeyEnc: String = "",
    val gateIoApiSecretEnc: String = "",
)

class PreferencesStore(private val context: Context) {
    companion object {
        const val DEFAULT_SERVICE_FEE_ADDRESS = "NB3HYYXEBPMK3UI76BKQ7MCXK7B6YPGC3OZ3LZMD"
        const val DEFAULT_CONTACT_SHEET_URL =
            "https://script.google.com/macros/s/AKfycbx8utZHcrumpcbcWhCGluszqYVmyXkENH5dqcggQSuskunt119GmAWRHldKMiu3r8T4/exec"
    }

    private object Keys {
        val AUTO_NODE = booleanPreferencesKey("auto_node_enabled")
        val NETWORK = stringPreferencesKey("selected_network")
        val ACTIVE_NODE_URL = stringPreferencesKey("active_node_url")
        val DEFAULT_NODE_URL = stringPreferencesKey("default_node_url")
        val SYNC_INTERVAL_SEC = intPreferencesKey("sync_interval_sec")
        val LAST_GLOBAL_SYNC_MS = longPreferencesKey("last_global_sync_ms")
        val PARALLEL_SYNC = booleanPreferencesKey("high_speed_parallel_sync")

        val FEE_ENABLED = booleanPreferencesKey("service_fee_enabled")
        val FEE_ADDRESS = stringPreferencesKey("service_fee_address")
        val FEE_MODE = stringPreferencesKey("service_fee_mode")
        val FEE_PERCENT = doublePreferencesKey("service_fee_percent")
        val FEE_FIXED_MICRO = longPreferencesKey("service_fee_fixed_micro")
        val FEE_MIN_MICRO = longPreferencesKey("service_fee_min_micro")
        val FEE_MAX_MICRO = longPreferencesKey("service_fee_max_micro")
        val VERIFIED_FEE_RECEIVED_MICRO = longPreferencesKey("verified_fee_received_micro")
        val VERIFIED_FEE_TX_COUNT = intPreferencesKey("verified_fee_tx_count")
        val LAST_FEE_SYNC_MS = longPreferencesKey("last_fee_sync_ms")

        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val FIAT_CURRENCY_CODE = stringPreferencesKey("fiat_currency_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SCREEN_SHIELD = booleanPreferencesKey("screen_shield_enabled")
        val TX_NOTIFICATIONS_ENABLED = booleanPreferencesKey("tx_notifications_enabled")
        val TX_NOTIFICATION_SOUND = booleanPreferencesKey("tx_notification_sound_enabled")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates_enabled")
        val CONTACT_SHEET_URL = stringPreferencesKey("contact_sheet_url")
        val WALLET_LOCK_ENABLED = booleanPreferencesKey("wallet_lock_enabled")
        val WALLET_LOCK_TYPE = stringPreferencesKey("wallet_lock_type")
        val LOCK_PASSWORD_HASH = stringPreferencesKey("lock_password_hash")
        val LOCK_PASSWORD_SALT = stringPreferencesKey("lock_password_salt")
        val LOCK_PATTERN_HASH = stringPreferencesKey("lock_pattern_hash")
        val LOCK_PATTERN_SALT = stringPreferencesKey("lock_pattern_salt")
        val LOCK_BIOMETRIC_ENABLED = booleanPreferencesKey("lock_biometric_enabled")
        val AUTO_LOCK_ON_BG = booleanPreferencesKey("auto_lock_on_background")
        val XEM_USD_PRICE = doublePreferencesKey("cached_xem_usd_price")
        val XEM_CHANGE_24H = doublePreferencesKey("cached_xem_change_24h")
        val FX_RATES_JSON = stringPreferencesKey("cached_fx_rates_json")
        val LAST_PRICE_SYNC_MS = longPreferencesKey("last_price_sync_ms")

        val POLONIEX_KEY_ENC = stringPreferencesKey("poloniex_api_key_enc")
        val POLONIEX_SECRET_ENC = stringPreferencesKey("poloniex_api_secret_enc")
        val GATEIO_KEY_ENC = stringPreferencesKey("gateio_api_key_enc")
        val GATEIO_SECRET_ENC = stringPreferencesKey("gateio_api_secret_enc")
    }

    val preferences: Flow<VaultPreferences> = context.xemDataStore.data.map { prefs ->
        VaultPreferences(
            autoNodeEnabled = prefs[Keys.AUTO_NODE] ?: true,
            selectedNetwork = prefs[Keys.NETWORK] ?: "MAINNET",
            activeNodeUrl = prefs[Keys.ACTIVE_NODE_URL] ?: "https://arasio.tsvr.net:7891",
            defaultNodeUrl = prefs[Keys.DEFAULT_NODE_URL] ?: "https://arasio.tsvr.net:7891",
            syncIntervalSeconds = prefs[Keys.SYNC_INTERVAL_SEC] ?: 60,
            lastGlobalSyncMs = prefs[Keys.LAST_GLOBAL_SYNC_MS] ?: 0L,
            highSpeedParallelSync = prefs[Keys.PARALLEL_SYNC] ?: true,
            serviceFeeEnabled = prefs[Keys.FEE_ENABLED] ?: false,
            serviceFeeAddress = prefs[Keys.FEE_ADDRESS]?.takeIf { it.isNotBlank() } ?: DEFAULT_SERVICE_FEE_ADDRESS,
            serviceFeeMode = prefs[Keys.FEE_MODE] ?: "PERCENT",
            serviceFeePercent = prefs[Keys.FEE_PERCENT] ?: 0.25,
            serviceFeeFixedMicro = prefs[Keys.FEE_FIXED_MICRO] ?: 500_000L,
            serviceFeeMinMicro = prefs[Keys.FEE_MIN_MICRO] ?: 100_000L,
            serviceFeeMaxMicro = prefs[Keys.FEE_MAX_MICRO] ?: 25_000_000L,
            verifiedFeeReceivedMicro = prefs[Keys.VERIFIED_FEE_RECEIVED_MICRO] ?: 0L,
            verifiedFeeTxCount = prefs[Keys.VERIFIED_FEE_TX_COUNT] ?: 0,
            lastFeeSyncMs = prefs[Keys.LAST_FEE_SYNC_MS] ?: 0L,
            languageCode = prefs[Keys.LANGUAGE_CODE]?.takeIf {
                it.isNotBlank() && !it.equals("SYSTEM", ignoreCase = true)
            } ?: WorldCatalog.resolveDeviceLanguageCode(),
            followDeviceLanguage = prefs[Keys.LANGUAGE_CODE].let {
                it.isNullOrBlank() || it.equals("SYSTEM", ignoreCase = true)
            },
            fiatCurrencyCode = prefs[Keys.FIAT_CURRENCY_CODE] ?: "IDR",
            themeMode = prefs[Keys.THEME_MODE] ?: "DARK",
            screenShieldEnabled = prefs[Keys.SCREEN_SHIELD] ?: true,
            txNotificationsEnabled = prefs[Keys.TX_NOTIFICATIONS_ENABLED] ?: true,
            txNotificationSoundEnabled = prefs[Keys.TX_NOTIFICATION_SOUND] ?: true,
            autoCheckUpdatesEnabled = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            contactSheetUrl = prefs[Keys.CONTACT_SHEET_URL]?.takeIf { it.isNotBlank() }
                ?: DEFAULT_CONTACT_SHEET_URL,
            walletLockEnabled = prefs[Keys.WALLET_LOCK_ENABLED] ?: false,
            walletLockType = prefs[Keys.WALLET_LOCK_TYPE] ?: "NONE",
            lockPasswordHash = prefs[Keys.LOCK_PASSWORD_HASH] ?: "",
            lockPasswordSalt = prefs[Keys.LOCK_PASSWORD_SALT] ?: "",
            lockPatternHash = prefs[Keys.LOCK_PATTERN_HASH] ?: "",
            lockPatternSalt = prefs[Keys.LOCK_PATTERN_SALT] ?: "",
            lockBiometricEnabled = prefs[Keys.LOCK_BIOMETRIC_ENABLED] ?: false,
            autoLockOnBackground = prefs[Keys.AUTO_LOCK_ON_BG] ?: true,
            cachedXemUsdPrice = prefs[Keys.XEM_USD_PRICE] ?: 0.0,
            cachedXemChange24h = prefs[Keys.XEM_CHANGE_24H] ?: 0.0,
            cachedFxRatesJson = prefs[Keys.FX_RATES_JSON] ?: "",
            lastPriceSyncMs = prefs[Keys.LAST_PRICE_SYNC_MS] ?: 0L,
            poloniexApiKeyEnc = prefs[Keys.POLONIEX_KEY_ENC] ?: "",
            poloniexApiSecretEnc = prefs[Keys.POLONIEX_SECRET_ENC] ?: "",
            gateIoApiKeyEnc = prefs[Keys.GATEIO_KEY_ENC] ?: "",
            gateIoApiSecretEnc = prefs[Keys.GATEIO_SECRET_ENC] ?: "",
        )
    }

    suspend fun setAutoNode(enabled: Boolean) {
        context.xemDataStore.edit { it[Keys.AUTO_NODE] = enabled }
    }

    suspend fun setHighSpeedParallelSync(enabled: Boolean) {
        context.xemDataStore.edit { it[Keys.PARALLEL_SYNC] = enabled }
    }

    suspend fun setSelectedNetwork(network: String) {
        context.xemDataStore.edit { it[Keys.NETWORK] = network }
    }

    suspend fun setActiveNodeUrl(url: String) {
        context.xemDataStore.edit { it[Keys.ACTIVE_NODE_URL] = url }
    }

    suspend fun setDefaultNodeUrl(url: String) {
        context.xemDataStore.edit {
            it[Keys.DEFAULT_NODE_URL] = url
            it[Keys.ACTIVE_NODE_URL] = url
        }
    }

    suspend fun setSyncIntervalSeconds(seconds: Int) {
        context.xemDataStore.edit { it[Keys.SYNC_INTERVAL_SEC] = seconds.coerceIn(15, 3600) }
    }

    suspend fun setLastGlobalSyncMs(timestampMs: Long) {
        context.xemDataStore.edit { it[Keys.LAST_GLOBAL_SYNC_MS] = timestampMs }
    }

    suspend fun updateServiceFeeConfig(
        enabled: Boolean,
        address: String,
        mode: String,
        percent: Double,
        fixedMicro: Long,
        minMicro: Long,
        maxMicro: Long,
    ) {
        context.xemDataStore.edit {
            it[Keys.FEE_ENABLED] = enabled
            it[Keys.FEE_ADDRESS] = address
            it[Keys.FEE_MODE] = mode
            it[Keys.FEE_PERCENT] = percent
            it[Keys.FEE_FIXED_MICRO] = fixedMicro
            it[Keys.FEE_MIN_MICRO] = minMicro
            it[Keys.FEE_MAX_MICRO] = maxMicro
        }
    }

    suspend fun updateVerifiedFeeStats(totalReceivedMicro: Long, txCount: Int, syncedAtMs: Long) {
        context.xemDataStore.edit {
            it[Keys.VERIFIED_FEE_RECEIVED_MICRO] = totalReceivedMicro
            it[Keys.VERIFIED_FEE_TX_COUNT] = txCount
            it[Keys.LAST_FEE_SYNC_MS] = syncedAtMs
        }
    }

    suspend fun setLanguageCode(code: String) {
        val clean = if (code.isBlank() || code.equals("SYSTEM", ignoreCase = true)) "SYSTEM" else code
        context.xemDataStore.edit { it[Keys.LANGUAGE_CODE] = clean }
    }

    suspend fun setFiatCurrencyCode(code: String) {
        context.xemDataStore.edit { it[Keys.FIAT_CURRENCY_CODE] = code.uppercase() }
    }

    suspend fun setScreenShieldEnabled(enabled: Boolean) {
        context.xemDataStore.edit { it[Keys.SCREEN_SHIELD] = enabled }
    }

    suspend fun setTxNotificationsEnabled(enabled: Boolean) {
        context.xemDataStore.edit { it[Keys.TX_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setTxNotificationSoundEnabled(enabled: Boolean) {
        context.xemDataStore.edit { it[Keys.TX_NOTIFICATION_SOUND] = enabled }
    }

    suspend fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        context.xemDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setContactSheetUrl(url: String) {
        context.xemDataStore.edit { it[Keys.CONTACT_SHEET_URL] = url.trim() }
    }

    suspend fun setThemeMode(mode: String) {
        val clean = when (mode.uppercase()) {
            "LIGHT" -> "LIGHT"
            "SYSTEM" -> "SYSTEM"
            else -> "DARK"
        }
        context.xemDataStore.edit { it[Keys.THEME_MODE] = clean }
    }

    suspend fun savePasswordLock(hash: String, salt: String, biometricEnabled: Boolean) {
        context.xemDataStore.edit {
            it[Keys.WALLET_LOCK_ENABLED] = true
            it[Keys.WALLET_LOCK_TYPE] = "PASSWORD"
            it[Keys.LOCK_PASSWORD_HASH] = hash
            it[Keys.LOCK_PASSWORD_SALT] = salt
            it[Keys.LOCK_BIOMETRIC_ENABLED] = biometricEnabled
        }
    }

    suspend fun savePatternLock(hash: String, salt: String, biometricEnabled: Boolean) {
        context.xemDataStore.edit {
            it[Keys.WALLET_LOCK_ENABLED] = true
            it[Keys.WALLET_LOCK_TYPE] = "PATTERN"
            it[Keys.LOCK_PATTERN_HASH] = hash
            it[Keys.LOCK_PATTERN_SALT] = salt
            it[Keys.LOCK_BIOMETRIC_ENABLED] = biometricEnabled
        }
    }

    suspend fun saveBiometricOnlyLock() {
        context.xemDataStore.edit {
            it[Keys.WALLET_LOCK_ENABLED] = true
            it[Keys.WALLET_LOCK_TYPE] = "BIOMETRIC"
            it[Keys.LOCK_BIOMETRIC_ENABLED] = true
        }
    }

    suspend fun setLockBiometricEnabled(enabled: Boolean) {
        context.xemDataStore.edit { it[Keys.LOCK_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockOnBackground(enabled: Boolean) {
        context.xemDataStore.edit { it[Keys.AUTO_LOCK_ON_BG] = enabled }
    }

    suspend fun disableWalletLock() {
        context.xemDataStore.edit {
            it[Keys.WALLET_LOCK_ENABLED] = false
            it[Keys.WALLET_LOCK_TYPE] = "NONE"
            it[Keys.LOCK_PASSWORD_HASH] = ""
            it[Keys.LOCK_PASSWORD_SALT] = ""
            it[Keys.LOCK_PATTERN_HASH] = ""
            it[Keys.LOCK_PATTERN_SALT] = ""
            it[Keys.LOCK_BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun updateCachedMarketPrices(
        xemUsdPrice: Double,
        change24h: Double,
        fxRatesJson: String,
        syncedAtMs: Long,
    ) {
        context.xemDataStore.edit {
            it[Keys.XEM_USD_PRICE] = xemUsdPrice
            it[Keys.XEM_CHANGE_24H] = change24h
            if (fxRatesJson.isNotBlank()) {
                it[Keys.FX_RATES_JSON] = fxRatesJson
            }
            it[Keys.LAST_PRICE_SYNC_MS] = syncedAtMs
        }
    }

    suspend fun savePoloniexCredentialsEncrypted(apiKeyEnc: String, apiSecretEnc: String) {
        context.xemDataStore.edit {
            it[Keys.POLONIEX_KEY_ENC] = apiKeyEnc
            it[Keys.POLONIEX_SECRET_ENC] = apiSecretEnc
        }
    }

    suspend fun clearPoloniexCredentials() {
        context.xemDataStore.edit {
            it[Keys.POLONIEX_KEY_ENC] = ""
            it[Keys.POLONIEX_SECRET_ENC] = ""
        }
    }

    suspend fun saveGateIoCredentialsEncrypted(apiKeyEnc: String, apiSecretEnc: String) {
        context.xemDataStore.edit {
            it[Keys.GATEIO_KEY_ENC] = apiKeyEnc
            it[Keys.GATEIO_SECRET_ENC] = apiSecretEnc
        }
    }

    suspend fun clearGateIoCredentials() {
        context.xemDataStore.edit {
            it[Keys.GATEIO_KEY_ENC] = ""
            it[Keys.GATEIO_SECRET_ENC] = ""
        }
    }
}

