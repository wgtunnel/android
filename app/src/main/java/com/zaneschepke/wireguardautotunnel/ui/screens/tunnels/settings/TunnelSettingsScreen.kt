package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DataUsage
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wgtunnel.backend.autotunnel.UnreachableAction
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.button.ThemedSwitch
import com.zaneschepke.wireguardautotunnel.ui.common.label.GroupLabel
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickerKind
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.failover.fallbackInactiveReason
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.components.SplitAppsDescription
import com.zaneschepke.wireguardautotunnel.ui.state.TunnelUiState
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.TunnelViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState

@Composable
private fun unreachableSummary(uiState: TunnelUiState): String {
    val tunnel = uiState.tunnel ?: return ""
    return when (tunnel.onUnreachable) {
        UnreachableAction.KeepRetrying -> stringResource(R.string.unreachable_keep_retrying)
        UnreachableAction.Stop -> stringResource(R.string.unreachable_stop)
        UnreachableAction.FallBack -> {
            val group = uiState.groups.firstOrNull { it.id == tunnel.fallbackGroupId }
            val target =
                if (group != null) stringResource(R.string.fallback_group, group.name)
                else tunnel.resolveFallbacks(uiState.userTunnels).joinToString { it.name }
            if (target.isEmpty()) stringResource(R.string.fallback_summary_none)
            else stringResource(R.string.fallback_summary, target)
        }
    }
}

@Composable
fun TunnelSettingsScreen(
    viewModel: TunnelViewModel,
    sharedViewModel: SharedAppViewModel = koinActivityViewModel(),
) {
    val navController = LocalNavController.current

    val sharedUiState by sharedViewModel.collectAsState()

    val uiState by viewModel.collectAsState()

    if (uiState.isLoading) return
    (val id, val isPrimaryTunnel, val isMetered, val isDDNSTunnel, val entryTunnelId) =
        uiState.tunnel ?: return

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        Column {
            GroupLabel(
                stringResource(R.string.configuration),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.Description, contentDescription = null) },
                title = stringResource(R.string.view_configuration),
                onClick = { navController.push(Route.Config(id)) },
            )
            if (uiState.activeConfig != null) {
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.Bolt, contentDescription = null) },
                    title = stringResource(R.string.view_live_tunnel),
                    onClick = { navController.push(Route.Config(id, true)) },
                )
            }
        }
        Column {
            GroupLabel(
                stringResource(R.string.general),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.Star, contentDescription = null) },
                title = stringResource(R.string.primary_tunnel),
                description = {
                    Text(
                        text = stringResource(R.string.set_primary_tunnel),
                        style =
                            MaterialTheme.typography.bodySmall.copy(
                                MaterialTheme.colorScheme.outline,
                            ),
                    )
                },
                trailing = {
                    ThemedSwitch(
                        checked = isPrimaryTunnel,
                        onClick = { viewModel.togglePrimaryTunnel() },
                    )
                },
                onClick = { viewModel.togglePrimaryTunnel() },
            )
        }
        Column {
            GroupLabel(
                stringResource(R.string.multihop),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            val selectedEntry = uiState.userTunnels.firstOrNull { it.id == entryTunnelId }
            val entryLabel = selectedEntry?.name ?: stringResource(R.string.entry_tunnel_none)
            SurfaceRow(
                leading = {
                    Icon(Icons.AutoMirrored.Outlined.CallMerge, contentDescription = null)
                },
                title = stringResource(R.string.entry_tunnel),
                description = { DescriptionText(entryLabel) },
                onClick = { navController.push(Route.TunnelPicker(TunnelPickerKind.ENTRY, id)) },
            )
        }
        Column {
            GroupLabel(
                stringResource(R.string.network),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            val inactiveReason = sharedUiState.vpnOnlyInactiveReason?.let { stringResource(it) }
            SurfaceRow(
                leading = {
                    Icon(Icons.AutoMirrored.Outlined.CallSplit, contentDescription = null)
                },
                title = stringResource(R.string.splt_tunneling),
                description = { uiState.appliedSplit?.let { SplitAppsDescription(it) } },
                inactiveReason = inactiveReason,
                onClick = { navController.push(Route.SplitTunnel(id = id)) },
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.Public, contentDescription = null) },
                title = stringResource(R.string.ipv6_settings),
                onClick = { navController.push(Route.IPv6(id)) },
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.DataUsage, contentDescription = null) },
                    title = stringResource(R.string.metered_tunnel),
                    description = {
                        DescriptionText(stringResource(R.string.metered_tunnel_desc))
                    },
                    inactiveReason = inactiveReason,
                    trailing = {
                        ThemedSwitch(checked = isMetered, onClick = { viewModel.onMetered(it) })
                    },
                    onClick = { viewModel.onMetered(!isMetered) },
                )
            }
        }
        Column {
            GroupLabel(
                stringResource(R.string.automation),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SurfaceRow(
                leading = { Icon(Icons.Outlined.Dns, contentDescription = null) },
                title = stringResource(R.string.ddns_auto_update),
                description = {
                    DescriptionText(text = stringResource(R.string.ddns_auto_update_description))
                },
                trailing = {
                    ThemedSwitch(checked = isDDNSTunnel, onClick = { viewModel.onDDNSTunnel(it) })
                },
                onClick = { viewModel.onDDNSTunnel(!isDDNSTunnel) },
            )
            SurfaceRow(
                leading = {
                    Icon(Icons.Outlined.SettingsBackupRestore, contentDescription = null)
                },
                title = stringResource(R.string.tunnel_fallback),
                description = { DescriptionText(unreachableSummary(uiState)) },
                inactiveReason =
                    uiState.fallbackInactiveReason(sharedUiState.killSwitchEnabled)?.let {
                        stringResource(it)
                    },
                onClick = { navController.push(Route.Failover(id)) },
            )
        }
    }
}
