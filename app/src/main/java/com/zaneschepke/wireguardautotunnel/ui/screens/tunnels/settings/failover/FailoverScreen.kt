package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.failover

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wgtunnel.backend.autotunnel.FailoverTiming
import com.wgtunnel.backend.autotunnel.UnreachableAction
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.CustomBottomSheet
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.SheetOption
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickerKind
import com.zaneschepke.wireguardautotunnel.ui.state.TunnelUiState
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.TunnelViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState

private enum class FallbackSheet {
    Behavior,
    Timing,
    Target,
}

@Composable
fun FailoverScreen(
    viewModel: TunnelViewModel,
    sharedViewModel: SharedAppViewModel = koinActivityViewModel(),
) {
    val uiState by viewModel.collectAsState()
    val navController = LocalNavController.current
    val sharedUiState by sharedViewModel.collectAsState()
    var sheet by rememberSaveable { mutableStateOf<FallbackSheet?>(null) }

    if (uiState.isLoading) return
    val tunnel = uiState.tunnel ?: return
    val action = tunnel.onUnreachable
    val killSwitch = sharedUiState.killSwitchEnabled
    val others = uiState.userTunnels.filter { it.id != tunnel.id }
    val group = uiState.groups.firstOrNull { it.id == tunnel.fallbackGroupId }

    when (sheet) {
        FallbackSheet.Behavior ->
            CustomBottomSheet(
                UnreachableAction.entries.map {
                    SheetOption(
                        it.icon(),
                        label = it.label(),
                        description = it.description(),
                        selected = it == action,
                        enabled = it != UnreachableAction.Stop || !killSwitch,
                        inactiveReason =
                            uiState.fallbackInactiveReason(killSwitch, it)?.let { reason ->
                                stringResource(reason)
                            },
                        onClick = {
                            sheet = null
                            viewModel.onUnreachableAction(it)
                        },
                    )
                },
                title = stringResource(R.string.fallback_behavior),
                description = stringResource(R.string.fallback_behavior_desc),
            ) {
                sheet = null
            }
        FallbackSheet.Timing ->
            CustomBottomSheet(
                FailoverTiming.entries.map {
                    SheetOption(
                        it.icon(),
                        label = it.label(),
                        description = it.description(),
                        selected = it == tunnel.failoverTiming,
                        onClick = {
                            sheet = null
                            viewModel.onFailoverTiming(it)
                        },
                    )
                },
                title = stringResource(R.string.fallback_when),
                description = stringResource(R.string.fallback_when_desc),
            ) {
                sheet = null
            }
        FallbackSheet.Target ->
            CustomBottomSheet(
                buildList {
                    addAll(
                        listOf(
                            SheetOption(
                                Icons.Outlined.FormatListNumbered,
                                label = stringResource(R.string.fallback_chosen_tunnels),
                                description = stringResource(R.string.fallback_chosen_tunnels_desc),
                                selected = tunnel.fallbackGroupId == null,
                                onClick = {
                                    sheet = null
                                    viewModel.onFallbackGroup(null)
                                },
                            ),
                        ),
                    )
                    uiState.groups.mapTo(this) { (val id, val name) ->
                        SheetOption(
                            Icons.Outlined.Folder,
                            label = stringResource(R.string.fallback_group, name),
                            description = stringResource(R.string.fallback_group_desc),
                            selected = id == tunnel.fallbackGroupId,
                            onClick = {
                                sheet = null
                                viewModel.onFallbackGroup(id)
                            },
                        )
                    }
                    addAll(
                        listOfNotNull(
                            SheetOption(
                                    Icons.Outlined.Folder,
                                    label = stringResource(R.string.fallback_any_group),
                                    description = stringResource(R.string.fallback_group_desc),
                                    selected = false,
                                    enabled = false,
                                    inactiveReason = stringResource(R.string.fallback_no_groups),
                                    onClick = {},
                                )
                                .takeIf { uiState.groups.isEmpty() },
                        ),
                    )
                },
                title = stringResource(R.string.fallback_to),
                description = stringResource(R.string.fallback_to_desc),
            ) {
                sheet = null
            }
        null -> Unit
    }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Top),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
    ) {
        SheetRow(
            icon = action.icon(),
            title = stringResource(R.string.fallback_behavior),
            value = action.label(),
            inactiveReason = uiState.fallbackInactiveReason(killSwitch)?.let { stringResource(it) },
            onClick = { sheet = FallbackSheet.Behavior },
        )
        if (action != UnreachableAction.KeepRetrying) {
            SheetRow(
                icon = Icons.Outlined.Timer,
                title = stringResource(R.string.fallback_when),
                value = tunnel.failoverTiming.label(),
                onClick = { sheet = FallbackSheet.Timing },
            )
        }
        if (action == UnreachableAction.FallBack) {
            if (others.isEmpty()) {
                SurfaceRow(title = stringResource(R.string.fallback_add_another))
            } else {
                SheetRow(
                    icon = Icons.Outlined.SwapHoriz,
                    title = stringResource(R.string.fallback_to),
                    value =
                        group?.let { stringResource(R.string.fallback_group, it.name) }
                            ?: stringResource(R.string.fallback_chosen_tunnels),
                    onClick = { sheet = FallbackSheet.Target },
                )
                if (group == null) {
                    SheetRow(
                        icon = Icons.Outlined.FormatListNumbered,
                        title = stringResource(R.string.fallback_tunnels),
                        value = chosenSummary(uiState, tunnel),
                        navigates = true,
                        onClick = {
                            navController.push(
                                Route.TunnelPicker(TunnelPickerKind.FALLBACKS, tunnel.id),
                            )
                        },
                    )
                }
            }
        }
    }
}

@StringRes
fun TunnelUiState.fallbackInactiveReason(
    killSwitch: Boolean,
    action: UnreachableAction? = tunnel?.onUnreachable,
): Int? {
    action ?: return null
    return when {
        action == UnreachableAction.KeepRetrying ->
            R.string.not_applied_seamless_recovery_off.takeUnless { isSeamlessRecoveryEnabled }
        !isAutoTunnelEnabled -> R.string.not_applied_auto_tunnel_off
        !isFallbackEnabled -> R.string.not_applied_fallback_off
        action == UnreachableAction.Stop && killSwitch -> R.string.unreachable_stop_kill_switch
        else -> null
    }
}

@Composable
private fun chosenSummary(uiState: TunnelUiState, tunnel: TunnelConfig): String {
    val names = tunnel.resolveFallbacks(uiState.userTunnels).joinToString { it.name }
    return names.ifEmpty { stringResource(R.string.fallback_tunnels_none) }
}

@Composable
private fun SheetRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    inactiveReason: String? = null,
    // Opens a screen rather than a sheet
    navigates: Boolean = false,
) {
    SurfaceRow(
        leading = { Icon(icon, contentDescription = null) },
        title = title,
        description = { DescriptionText(value) },
        inactiveReason = inactiveReason,
        trailing = { modifier ->
            if (navigates) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = modifier,
                )
            } else {
                IconButton(onClick = onClick, modifier) {
                    Icon(
                        Icons.Outlined.ExpandMore,
                        contentDescription = stringResource(R.string.select),
                    )
                }
            }
        },
        onClick = onClick,
    )
}

private fun UnreachableAction.icon(): ImageVector =
    when (this) {
        UnreachableAction.KeepRetrying -> Icons.Outlined.Autorenew
        UnreachableAction.FallBack -> Icons.Outlined.SwapHoriz
        UnreachableAction.Stop -> Icons.Outlined.StopCircle
    }

@Composable
private fun UnreachableAction.label(): String =
    stringResource(
        when (this) {
            UnreachableAction.KeepRetrying -> R.string.unreachable_keep_retrying
            UnreachableAction.FallBack -> R.string.unreachable_fall_back
            UnreachableAction.Stop -> R.string.unreachable_stop
        },
    )

@Composable
private fun UnreachableAction.description(): String =
    stringResource(
        when (this) {
            UnreachableAction.KeepRetrying -> R.string.unreachable_keep_retrying_desc
            UnreachableAction.FallBack -> R.string.unreachable_fall_back_desc
            UnreachableAction.Stop -> R.string.unreachable_stop_desc
        },
    )

private fun FailoverTiming.icon(): ImageVector =
    when (this) {
        FailoverTiming.AfterRecovery -> Icons.Outlined.Healing
        FailoverTiming.RightAway -> Icons.Outlined.Bolt
    }

@Composable
private fun FailoverTiming.label(): String =
    stringResource(
        when (this) {
            FailoverTiming.AfterRecovery -> R.string.failover_after_recovery
            FailoverTiming.RightAway -> R.string.failover_right_away
        },
    )

@Composable
private fun FailoverTiming.description(): String =
    stringResource(
        when (this) {
            FailoverTiming.AfterRecovery -> R.string.failover_after_recovery_desc
            FailoverTiming.RightAway -> R.string.failover_right_away_desc
        },
    )
