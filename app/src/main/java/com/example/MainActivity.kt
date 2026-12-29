package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppContainer
import com.example.ui.ExchangeTradingViewModel
import com.example.ui.NemEcosystemViewModel
import com.example.ui.XemVaultApp
import com.example.ui.XemViewModel
import com.example.ui.theme.XemVaultTheme

class MainActivity : FragmentActivity() {
    private val appContainer by lazy { AppContainer(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val xemViewModel: XemViewModel = viewModel(
                factory = XemViewModel.Factory(
                    repository = appContainer.repository,
                    marketPriceClient = appContainer.marketPriceClient,
                    contactSheetClient = appContainer.contactSheetClient,
                    appUpdateChecker = appContainer.appUpdateChecker,
                )
            )
            val ecoViewModel: NemEcosystemViewModel = viewModel(
                factory = NemEcosystemViewModel.Factory(appContainer.repository)
            )
            val tradingViewModel: ExchangeTradingViewModel = viewModel(
                factory = ExchangeTradingViewModel.Factory(
                    tradingClient = appContainer.exchangeTradingClient,
                    prefs = appContainer.preferencesStore,
                    keystoreVault = appContainer.keystoreVault,
                )
            )
            val uiState by xemViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (uiState.preferences.themeMode.uppercase()) {
                "LIGHT" -> false
                "SYSTEM" -> systemDark
                else -> true
            }
            LaunchedEffect(useDark) {
                if (useDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    )
                }
            }
            XemVaultTheme(themeMode = uiState.preferences.themeMode) {
                XemVaultApp(
                    viewModel = xemViewModel,
                    ecoViewModel = ecoViewModel,
                    tradingViewModel = tradingViewModel,
                )
            }
        }
    }
}

