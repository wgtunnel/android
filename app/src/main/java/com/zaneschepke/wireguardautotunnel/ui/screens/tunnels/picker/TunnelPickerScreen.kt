package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelGroup
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.components.MultihopSplitText
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.components.splitAppsLabel
import com.zaneschepke.wireguardautotunnel.ui.state.MultihopSplitNote
import com.zaneschepke.wireguardautotunnel.ui.state.splitAppListSummary
import com.zaneschepke.wireguardautotunnel.viewmodel.TunnelPickerViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.TunnelViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import org.orbitmvi.orbit.compose.collectAsState

@Composable
fun TunnelPickerScreen(
    kind: TunnelPickerKind,
    id: Int?,
    viewModel: TunnelPickerViewModel = koinViewModel(),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val (tunnels, groups) = data ?: return
    val navController = LocalNavController.current
    val scope = rememberCoroutineScope()

    // This screen's view models are cleared once it closes, so wait for the save first
    val saveAndClose: (Job) -> Unit = { job ->
        scope.launch {
            job.join()
            navController.pop()
        }
    }

    when (kind) {
        TunnelPickerKind.ENTRY,
        TunnelPickerKind.FALLBACKS -> {
            val tunnelViewModel: TunnelViewModel =
                koinViewModel(parameters = { parametersOf(requireNotNull(id)) })
            val uiState by tunnelViewModel.collectAsState()
            if (uiState.isLoading) return
            val tunnel = uiState.tunnel ?: return
            if (kind == TunnelPickerKind.ENTRY) {
                EntryPicker(tunnel, tunnels, groups, uiState.appliedSplit?.multihopNote) {
                    saveAndClose(tunnelViewModel.onEntryTunnel(it))
                }
            } else {
                FallbackPicker(tunnel, tunnels, groups) { tunnelViewModel.onToggleFallback(it) }
            }
        }

        TunnelPickerKind.MOBILE_DATA,
        TunnelPickerKind.ETHERNET -> {
            val mobile = kind == TunnelPickerKind.MOBILE_DATA
            val current = tunnels.firstOrNull { (val isMobileDataTunnel, val isEthernetTunnel) ->
                if (mobile) isMobileDataTunnel else isEthernetTunnel
            }
            val pick: (TunnelConfig?) -> Unit = {
                saveAndClose(
                    if (mobile) viewModel.setMobileDataTunnel(it)
                    else viewModel.setEthernetTunnel(it),
                )
            }
            TunnelPicker(
                tunnels = tunnels,
                groups = groups,
                isSelected = { it.id == current?.id },
                topRow =
                    PickerTopRow(
                        title = stringResource(R.string._default),
                        icon = Icons.Outlined.Star,
                        selected = current == null,
                        onClick = { pick(null) },
                    ),
                onPick = pick,
            )
        }

        TunnelPickerKind.WIFI ->
            TunnelPicker(
                tunnels = tunnels,
                groups = groups,
                description = { (val tunnelNetworks, val tunnelBSSIDs) ->
                    val mapped = tunnelNetworks.size + tunnelBSSIDs.size
                    if (mapped > 0) stringResource(R.string.mapped_rules_count, mapped) else null
                },
                trailing = {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
                },
                onPick = { navController.push(Route.WifiRules(it.id)) },
            )

        TunnelPickerKind.COPY_SPLIT,
        TunnelPickerKind.COPY_CONFIG -> {
            val results: TunnelPickResults = koinInject()
            // What copying each tunnel's apps would give, as the tunnel settings show it
            val splitSummaries =
                remember(tunnels, kind) {
                    if (kind != TunnelPickerKind.COPY_SPLIT) return@remember emptyMap()
                    tunnels.associate { tunnel ->
                        val iface = runCatching { tunnel.getConfig().`interface` }.getOrNull()
                        tunnel.id to
                            splitAppListSummary(
                                includedCount = iface?.allIncludedApps?.size ?: 0,
                                excludedCount = iface?.allExcludedApps?.size ?: 0,
                                emptyMeansAllTunneled = true,
                            )
                    }
                }
            TunnelPicker(
                tunnels = tunnels.filter { it.id != id },
                groups = groups,
                description = { tunnel -> splitSummaries[tunnel.id]?.let { splitAppsLabel(it) } },
                onPick = {
                    results.post(kind, it.id)
                    navController.pop()
                },
            )
        }
    }
}

@Composable
private fun EntryPicker(
    tunnel: TunnelConfig,
    tunnels: List<TunnelConfig>,
    groups: List<TunnelGroup>,
    multihopNote: MultihopSplitNote?,
    onPick: (Int?) -> Unit,
) {
    // An entry can't have an entry of its own
    val candidates = tunnels.filter { (val id, val entryTunnelId) ->
        id != tunnel.id && entryTunnelId == null
    }
    if (candidates.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            SurfaceRow(
                leading = {
                    Icon(Icons.AutoMirrored.Outlined.CallMerge, contentDescription = null)
                },
                title = stringResource(R.string.entry_tunnel_add_another),
                description = { DescriptionText(stringResource(R.string.entry_tunnel_desc)) },
            )
        }
        return
    }
    TunnelPicker(
        tunnels = candidates,
        groups = groups,
        isSelected = { it.id == tunnel.entryTunnelId },
        header = {
            Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
                DescriptionText(stringResource(R.string.entry_tunnel_desc))
                multihopNote?.let { MultihopSplitText(it, Modifier.padding(top = 8.dp)) }
            }
        },
        topRow =
            PickerTopRow(
                title = stringResource(R.string.entry_tunnel_none),
                description = stringResource(R.string.entry_tunnel_none_desc),
                icon = Icons.Outlined.LinkOff,
                selected = tunnel.entryTunnelId == null,
                onClick = { onPick(null) },
            ),
        onPick = { onPick(it.id) },
    )
}

@Composable
private fun FallbackPicker(
    tunnel: TunnelConfig,
    tunnels: List<TunnelConfig>,
    groups: List<TunnelGroup>,
    onToggle: (Int) -> Unit,
) {
    val chosen = tunnel.fallbackTunnelIds
    val full = chosen.size >= TunnelConfig.MAX_FALLBACKS
    TunnelPicker(
        tunnels = tunnels.filter { it.id != tunnel.id },
        groups = groups,
        isSelected = { it.id in chosen },
        enabled = { it.id in chosen || !full },
        header = {
            DescriptionText(
                stringResource(R.string.fallback_tunnels_desc),
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
            )
        },
        description = { candidate ->
            val order = chosen.indexOf(candidate.id)
            if (order >= 0) stringResource(R.string.fallback_position, order + 1) else null
        },
        onPick = { onToggle(it.id) },
    )
}
