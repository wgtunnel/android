package com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.wifi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Filter1
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PublicOff
import androidx.compose.material.icons.outlined.SignalWifiStatusbarConnectedNoInternet4
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WifiFind
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiStopDelay
import com.zaneschepke.wireguardautotunnel.domain.model.homeDnsTarget
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.button.RowLink
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.button.ThemedSwitch
import com.zaneschepke.wireguardautotunnel.ui.common.dropdown.LabeledDropdown
import com.zaneschepke.wireguardautotunnel.ui.common.functions.rememberRotatingHint
import com.zaneschepke.wireguardautotunnel.ui.common.label.GroupLabel
import com.zaneschepke.wireguardautotunnel.ui.common.label.StatusLine
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.AutoTunnelScreenSideEffect
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components.WifiDetectionNotice
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components.asStatus
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.wifi.components.NetworkRuleInput
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickerKind
import com.zaneschepke.wireguardautotunnel.util.extensions.asTitleString
import com.zaneschepke.wireguardautotunnel.viewmodel.AutoTunnelViewModel
import org.koin.androidx.compose.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun WifiSettingsScreen(viewModel: AutoTunnelViewModel = koinViewModel()) {
    val context = LocalContext.current
    val navController = LocalNavController.current

    val uiState by viewModel.collectAsState()

    // Location permission and services change in system settings, outside the app
    LifecycleResumeEffect(Unit) {
        viewModel.refreshDetection()
        onPauseOrDispose {}
    }

    if (uiState.isLoading) return

    val wildcardEnabled = uiState.autoTunnelSettings.isWildcardsEnabled
    // Names and BSSIDs are never known then, so nothing that goes by them applies
    val usesHomeDns = uiState.autoTunnelSettings.wifiDetectionMethod == WifiDetectionMethod.DNS

    // Use hints from ViewModel
    val ssidHint = rememberRotatingHint(viewModel.ssidHints, wildcardEnabled)
    val bssidHint = rememberRotatingHint(viewModel.bssidHints, wildcardEnabled)

    var currentSsidText by rememberSaveable { mutableStateOf("") }
    var currentBssidText by rememberSaveable { mutableStateOf("") }

    viewModel.collectSideEffect {
        when (it) {
            AutoTunnelScreenSideEffect.BSSID_SAVED -> currentBssidText = ""
            AutoTunnelScreenSideEffect.SSID_SAVED -> currentSsidText = ""
            AutoTunnelScreenSideEffect.LOCATION_NEEDED ->
                navController.push(Route.LocationDisclosure)
            AutoTunnelScreenSideEffect.HOME_DNS_SAVED -> Unit
        }
    }

    LaunchedEffect(uiState.autoTunnelSettings.trustedNetworkSSIDs) { currentSsidText = "" }
    LaunchedEffect(uiState.autoTunnelSettings.trustedNetworkBSSIDs) { currentBssidText = "" }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
    ) {
        WifiDetectionNotice(uiState)
        Column {
            GroupLabel(stringResource(R.string.general), Modifier.padding(horizontal = 16.dp))
            SurfaceRow(
                leading = { Icon(Icons.Outlined.WifiFind, contentDescription = null) },
                title = stringResource(R.string.wifi_detection_method),
                description = {
                    val method = uiState.autoTunnelSettings.wifiDetectionMethod
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DescriptionText(method.asTitleString(context))
                        uiState.detectionStatusFor(method)?.let { StatusLine(it.asStatus()) }
                    }
                },
                onClick = { navController.push(Route.WifiDetectionMethod) },
            )
            if (usesHomeDns) {
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.Dns, contentDescription = null) },
                    title = stringResource(R.string.home_dns),
                    description = {
                        DescriptionText(
                            uiState.autoTunnelSettings.homeDnsTarget?.let {
                                "${it.hostname} → ${it.address.hostAddress}"
                            } ?: stringResource(R.string.wifi_detection_issue_home_dns),
                        )
                    },
                    onClick = { navController.push(Route.HomeDns) },
                )
            } else {
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.Filter1, contentDescription = null) },
                    title = stringResource(R.string.use_wildcards),
                    description = { DescriptionText(stringResource(R.string.wildcard_desc)) },
                    link =
                        RowLink(
                            text = stringResource(R.string.learn_more),
                            url = stringResource(R.string.docs_wildcards),
                        ),
                    trailing = {
                        ThemedSwitch(
                            checked = uiState.autoTunnelSettings.isWildcardsEnabled,
                            onClick = { viewModel.setWildcardsEnabled(it) },
                        )
                    },
                    onClick = {
                        viewModel.setWildcardsEnabled(
                            !uiState.autoTunnelSettings.isWildcardsEnabled,
                        )
                    },
                )
            }
        }
        Column {
            GroupLabel(
                stringResource(R.string.wifi_rules),
                Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
            )
            if (!usesHomeDns) {
                NetworkRuleInput(
                    inputTitle = stringResource(R.string.trusted_wifi_names),
                    placeholder = ssidHint,
                    rules = uiState.autoTunnelSettings.trustedNetworkSSIDs,
                    onDelete = { viewModel.removeTrustedNetworkName(it) },
                    currentText = currentSsidText,
                    onValueChange = { currentSsidText = it },
                    onSave = { ssid -> viewModel.saveTrustedNetworkName(ssid) },
                    suggestion = uiState.currentSsid,
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DescriptionText(stringResource(R.string.trusted_wifi_desc))
                            if (uiState.autoTunnelSettings.isWildcardsEnabled) {
                                DescriptionText(stringResource(R.string.wildcard_wifi_desc))
                            }
                        }
                    },
                )

                NetworkRuleInput(
                    inputTitle = stringResource(R.string.trusted_bssid),
                    rules = uiState.autoTunnelSettings.trustedNetworkBSSIDs,
                    onDelete = { viewModel.removeTrustedBssid(it) },
                    currentText = currentBssidText,
                    onValueChange = { currentBssidText = it },
                    onSave = { bssid -> viewModel.saveTrustedBssid(bssid) },
                    suggestion = uiState.currentBssid,
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DescriptionText(stringResource(R.string.trusted_bssid_desc))
                            if (uiState.autoTunnelSettings.isWildcardsEnabled) {
                                DescriptionText(stringResource(R.string.wildcard_bssid_desc))
                            }
                        }
                    },
                    placeholder = bssidHint,
                )
            }

            SurfaceRow(
                leading = { Icon(Icons.Outlined.PublicOff, contentDescription = null) },
                title = stringResource(R.string.stop_while_captive_portal),
                onClick = {
                    viewModel.setDisabledOnCaptivePortal(
                        !uiState.autoTunnelSettings.disableTunnelOnCaptivePortal,
                    )
                },
                trailing = {
                    ThemedSwitch(
                        checked = uiState.autoTunnelSettings.disableTunnelOnCaptivePortal,
                        onClick = { viewModel.setDisabledOnCaptivePortal(it) },
                    )
                },
                description = { DescriptionText(stringResource(R.string.captive_portal_desc)) },
            )
            LabeledDropdown(
                title = stringResource(R.string.wifi_stop_delay),
                description = { DescriptionText(stringResource(R.string.wifi_stop_delay_desc)) },
                leading = { Icon(Icons.Outlined.Timer, contentDescription = null) },
                currentValue =
                    WifiStopDelay.fromSeconds(uiState.autoTunnelSettings.wifiStopDelaySec),
                onSelected = { selected ->
                    selected?.let { viewModel.setWifiStopDelay(it.seconds) }
                },
                options = WifiStopDelay.entries,
                optionToString = { delay ->
                    if (delay == null || delay == WifiStopDelay.NONE) {
                        stringResource(R.string.none)
                    } else delay.asString()
                },
            )
            SurfaceRow(
                leading = {
                    Icon(
                        Icons.Outlined.SignalWifiStatusbarConnectedNoInternet4,
                        contentDescription = null,
                    )
                },
                title = stringResource(R.string.wifi_without_internet_as_mobile),
                onClick = {
                    viewModel.setWifiWithoutInternetAsMobile(
                        !uiState.autoTunnelSettings.isWifiWithoutInternetAsMobileEnabled,
                    )
                },
                trailing = {
                    ThemedSwitch(
                        checked = uiState.autoTunnelSettings.isWifiWithoutInternetAsMobileEnabled,
                        onClick = { viewModel.setWifiWithoutInternetAsMobile(it) },
                    )
                },
                description = {
                    DescriptionText(stringResource(R.string.wifi_without_internet_as_mobile_desc))
                },
            )
            if (!usesHomeDns) {
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.Map, contentDescription = null) },
                    title = stringResource(R.string.tunnel_mapping),
                    description = {
                        DescriptionText(stringResource(R.string.tunnel_mapping_description))
                    },
                    onClick = { navController.push(Route.TunnelPicker(TunnelPickerKind.WIFI)) },
                )
            }
        }
    }
}
