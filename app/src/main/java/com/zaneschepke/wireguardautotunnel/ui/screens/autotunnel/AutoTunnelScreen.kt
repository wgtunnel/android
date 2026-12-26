package com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel

import android.annotation.SuppressLint
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PublicOff
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.SignalCellular4Bar
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.button.SwitchWithDivider
import com.zaneschepke.wireguardautotunnel.ui.common.button.ThemedSwitch
import com.zaneschepke.wireguardautotunnel.ui.common.label.GroupLabel
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components.NetworkStatusCard
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components.WifiDetectionNotice
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickerKind
import com.zaneschepke.wireguardautotunnel.viewmodel.AutoTunnelViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState

@Composable
fun AutoTunnelScreen(
    viewModel: AutoTunnelViewModel = koinViewModel(),
    sharedViewModel: SharedAppViewModel = koinActivityViewModel(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navController = LocalNavController.current
    val isTv = LocalIsAndroidTV.current

    val globalUiState by sharedViewModel.collectAsState()
    val uiState by viewModel.collectAsState()

    if (uiState.isLoading) return

    // Permissions change in system settings and Shizuku, outside the app
    LifecycleResumeEffect(Unit) {
        viewModel.refreshDetection()
        onPauseOrDispose {}
    }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (isTv) {
            focusRequester.requestFocus()
        }
    }

    val batteryActivity =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            sharedViewModel.disableBatteryOptimizationsShown()
        }

    @SuppressLint("BatteryLife")
    fun requestDisableBatteryOptimizations() {
        batteryActivity.launch(
            Intent().apply {
                action = Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                data = "package:${context.packageName}".toUri()
            },
        )
    }

    val [ethernetTunnel, mobileDataTunnel, mappedTunnels] =
        remember(uiState.tunnels) {
            Triple(
                uiState.tunnels.firstOrNull { it.isEthernetTunnel },
                uiState.tunnels.firstOrNull { it.isMobileDataTunnel },
                uiState.tunnels.any { it.tunnelNetworks.isNotEmpty() },
            )
        }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        WifiDetectionNotice(uiState, visible = uiState.hasWifiRules)
        Column {
            val [title, buttonText, icon] =
                remember(uiState.autoTunnelActive, resources) {
                    when (uiState.autoTunnelActive) {
                        true ->
                            Triple(
                                resources.getString(R.string.auto_tunnel_running),
                                resources.getString(R.string.stop),
                                Icons.Outlined.CheckCircle,
                            )
                        false ->
                            Triple(
                                resources.getString(R.string.auto_tunnel_not_running),
                                resources.getString(R.string.start),
                                Icons.Outlined.Info,
                            )
                    }
                }

            fun onAutoTunnelClick() {
                if (!globalUiState.isBatteryOptimizationShown)
                    return requestDisableBatteryOptimizations()
                viewModel.toggleAutoTunnel(globalUiState.tunnelMode)
            }

            SurfaceRow(
                leading = { Icon(icon, null) },
                title = title,
                trailing = {
                    Button({ onAutoTunnelClick() }) {
                        Text(
                            buttonText,
                            fontWeight = FontWeight.Bold,
                            style =
                                MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.surface,
                                ),
                        )
                    }
                },
                onClick = { onAutoTunnelClick() },
                modifier = Modifier.focusRequester(focusRequester),
            )
        }
        Column {
            GroupLabel(
                stringResource(R.string.networks),
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            NetworkStatusCard(
                activeNetwork = uiState.connectivityState?.activeNetwork,
                issue = uiState.detectionIssue.takeUnless { uiState.hasWifiRules },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            SurfaceRow(
                leading = { Icon(Icons.Outlined.Wifi, contentDescription = null) },
                title = stringResource(R.string.tunnel_on_wifi),
                trailing = { modifier ->
                    SwitchWithDivider(
                        checked = uiState.autoTunnelSettings.isTunnelOnWifiEnabled,
                        onClick = { viewModel.setAutoTunnelOnWifiEnabled(it) },
                        modifier = modifier,
                    )
                },
                description = {
                    DescriptionText(
                        buildAnnotatedString {
                            append(stringResource(R.string.preferred_tunnel_label))
                            withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(
                                    if (mappedTunnels) stringResource(R.string.mapped)
                                    else stringResource(R.string._default),
                                )
                            }
                        },
                    )
                },
                onClick = { navController.push(Route.WifiPreferences) },
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.SignalCellular4Bar, contentDescription = null) },
                title = stringResource(R.string.tunnel_mobile_data),
                trailing = { modifier ->
                    SwitchWithDivider(
                        checked = uiState.autoTunnelSettings.isTunnelOnMobileDataEnabled,
                        onClick = { viewModel.setTunnelOnCellular(it) },
                        modifier = modifier,
                    )
                },
                description = {
                    DescriptionText(
                        buildAnnotatedString {
                            append(stringResource(R.string.preferred_tunnel_label))
                            mobileDataTunnel?.name?.let { append(it) }
                                ?: withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(stringResource(R.string._default))
                                }
                        },
                    )
                },
                onClick = { navController.push(Route.TunnelPicker(TunnelPickerKind.MOBILE_DATA)) },
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.SettingsEthernet, contentDescription = null) },
                title = stringResource(R.string.tunnel_on_ethernet),
                trailing = { modifier ->
                    SwitchWithDivider(
                        checked = uiState.autoTunnelSettings.isTunnelOnEthernetEnabled,
                        onClick = { viewModel.setTunnelOnEthernet(it) },
                        modifier = modifier,
                    )
                },
                description = {
                    DescriptionText(
                        buildAnnotatedString {
                            append(stringResource(R.string.preferred_tunnel_label))
                            ethernetTunnel?.name?.let { append(it) }
                                ?: withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(stringResource(R.string._default))
                                }
                        },
                    )
                },
                onClick = { navController.push(Route.TunnelPicker(TunnelPickerKind.ETHERNET)) },
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.PublicOff, contentDescription = null) },
                title = stringResource(R.string.stop_on_no_internet),
                description = {
                    DescriptionText(stringResource(R.string.stop_on_no_internet_desc))
                },
                trailing = {
                    ThemedSwitch(
                        checked = uiState.autoTunnelSettings.isStopOnNoInternetEnabled,
                        onClick = { viewModel.setStopOnNoInternetEnabled(it) },
                    )
                },
                onClick = {
                    viewModel.setStopOnNoInternetEnabled(
                        !uiState.autoTunnelSettings.isStopOnNoInternetEnabled,
                    )
                },
            )
        }
        Column {
            GroupLabel(
                stringResource(R.string.automation),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.RestartAlt, contentDescription = null) },
                title = stringResource(R.string.restart_at_boot),
                trailing = {
                    ThemedSwitch(
                        checked = uiState.autoTunnelSettings.startOnBoot,
                        onClick = { viewModel.setStartAtBoot(it) },
                    )
                },
                description = { DescriptionText(stringResource(R.string.start_on_boot_desc)) },
                onClick = { viewModel.setStartAtBoot(!uiState.autoTunnelSettings.startOnBoot) },
            )
            if (!isTv) {
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.DirectionsCar, contentDescription = null) },
                    title = stringResource(R.string.android_auto_settle),
                    trailing = {
                        ThemedSwitch(
                            checked = uiState.autoTunnelSettings.isAndroidAutoSettleEnabled,
                            onClick = { viewModel.setAndroidAutoSettle(it) },
                        )
                    },
                    description = {
                        DescriptionText(stringResource(R.string.android_auto_settle_desc))
                    },
                    onClick = {
                        viewModel.setAndroidAutoSettle(
                            !uiState.autoTunnelSettings.isAndroidAutoSettleEnabled,
                        )
                    },
                )
            }
            SurfaceRow(
                leading = { Icon(Icons.Outlined.VpnLock, contentDescription = null) },
                title = stringResource(R.string.respect_other_vpn),
                trailing = {
                    ThemedSwitch(
                        checked = uiState.autoTunnelSettings.isRespectOtherVpnEnabled,
                        onClick = { viewModel.setRespectOtherVpn(it) },
                    )
                },
                description = { DescriptionText(stringResource(R.string.respect_other_vpn_desc)) },
                onClick = {
                    viewModel.setRespectOtherVpn(
                        !uiState.autoTunnelSettings.isRespectOtherVpnEnabled,
                    )
                },
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.SettingsBackupRestore, contentDescription = null) },
                title = stringResource(R.string.tunnel_fallback),
                trailing = {
                    ThemedSwitch(
                        checked = uiState.autoTunnelSettings.isTunnelFallbackEnabled,
                        onClick = { viewModel.setTunnelFallback(it) },
                    )
                },
                description = {
                    DescriptionText(stringResource(R.string.tunnel_fallback_toggle_desc))
                },
                onClick = {
                    viewModel.setTunnelFallback(
                        !uiState.autoTunnelSettings.isTunnelFallbackEnabled,
                    )
                },
            )
        }
    }
}
