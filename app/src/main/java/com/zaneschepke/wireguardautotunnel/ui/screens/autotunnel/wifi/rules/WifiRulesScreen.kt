package com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.wifi.rules

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.functions.rememberRotatingHint
import com.zaneschepke.wireguardautotunnel.ui.common.scroll.appScrollbar
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.AutoTunnelScreenSideEffect
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components.WifiDetectionNotice
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.wifi.components.NetworkRuleInput
import com.zaneschepke.wireguardautotunnel.viewmodel.AutoTunnelViewModel
import org.koin.androidx.compose.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun WifiRulesScreen(tunnelId: Int, viewModel: AutoTunnelViewModel = koinViewModel()) {
    val uiState by viewModel.collectAsState()

    var currentSsidText by rememberSaveable { mutableStateOf("") }
    var currentBssidText by rememberSaveable { mutableStateOf("") }

    viewModel.collectSideEffect {
        when (it) {
            AutoTunnelScreenSideEffect.BSSID_SAVED -> currentBssidText = ""
            AutoTunnelScreenSideEffect.SSID_SAVED -> currentSsidText = ""
            AutoTunnelScreenSideEffect.LOCATION_NEEDED,
            AutoTunnelScreenSideEffect.HOME_DNS_SAVED -> Unit
        }
    }

    if (uiState.isLoading) return
    val tunnel = uiState.tunnels.firstOrNull { it.id == tunnelId } ?: return

    val wildcardEnabled = uiState.autoTunnelSettings.isWildcardsEnabled
    val ssidHint = rememberRotatingHint(viewModel.ssidHints, wildcardEnabled)
    val bssidHint = rememberRotatingHint(viewModel.bssidHints, wildcardEnabled)
    val scrollState = rememberScrollState()

    Column(
        modifier =
            Modifier.fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState)
                .appScrollbar(scrollState.scrollIndicatorState, Orientation.Vertical),
    ) {
        WifiDetectionNotice(uiState)
        NetworkRuleInput(
            inputTitle = stringResource(R.string.add_wifi_name),
            placeholder = ssidHint,
            rules = tunnel.tunnelNetworks,
            onDelete = { viewModel.removeTunnelNetwork(tunnel, it) },
            currentText = currentSsidText,
            onValueChange = { currentSsidText = it },
            onSave = { ssid -> viewModel.saveTunnelNetwork(tunnel, ssid) },
            suggestion = uiState.currentSsid,
            supportingContent = {
                if (wildcardEnabled) DescriptionText(stringResource(R.string.wildcard_wifi_desc))
            },
        )
        NetworkRuleInput(
            inputTitle = stringResource(R.string.add_bssid),
            placeholder = bssidHint,
            rules = tunnel.tunnelBSSIDs,
            onDelete = { viewModel.removeTunnelBSSID(tunnel, it) },
            currentText = currentBssidText,
            onValueChange = { currentBssidText = it },
            onSave = { bssid -> viewModel.saveTunnelBSSID(tunnel, bssid) },
            suggestion = uiState.currentBssid,
            supportingContent = {
                if (wildcardEnabled) DescriptionText(stringResource(R.string.wildcard_bssid_desc))
            },
        )
    }
}
