package com.example.core

import android.content.Context
import com.example.core.data.PreferencesStore
import com.example.core.data.XemRepository
import com.example.core.data.XemVaultDatabase
import com.example.core.network.ExchangeTradingClient
import com.example.core.network.MarketPriceClient
import com.example.core.network.NemNisClient
import com.example.core.security.KeystoreVault

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: XemVaultDatabase by lazy { XemVaultDatabase.getInstance(appContext) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(appContext) }
    val nisClient: NemNisClient by lazy { NemNisClient() }
    val marketPriceClient: MarketPriceClient by lazy { MarketPriceClient() }
    val exchangeTradingClient: ExchangeTradingClient by lazy { ExchangeTradingClient() }
    val keystoreVault: KeystoreVault by lazy { KeystoreVault() }
    val repository: XemRepository by lazy {
        XemRepository(
            db = database,
            prefs = preferencesStore,
            nisClient = nisClient,
            keystoreVault = keystoreVault,
        )
    }
}
