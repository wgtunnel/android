package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.rememberRestartToApplyChanges
import com.zaneschepke.wireguardautotunnel.ui.common.functions.rememberClipboardHelper
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickResults
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickerKind
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.components.SplitTunnelContent
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.state.SplitBehavior
import com.zaneschepke.wireguardautotunnel.ui.sideeffect.LocalSideEffect
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.SplitTunnelViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun SplitTunnelScreen(
    viewModel: SplitTunnelViewModel,
    sharedViewModel: SharedAppViewModel = koinActivityViewModel(),
) {

    val navController = LocalNavController.current
    val uiState by viewModel.collectAsState()
    val sharedUiState by sharedViewModel.collectAsState()
    val showSystemApps by sharedViewModel.showSplitSystemApps.collectAsStateWithLifecycle()

    DisposableEffect(viewModel.tunnelId) {
        sharedViewModel.prepareSplitSystemApps(viewModel.tunnelId)
        onDispose { sharedViewModel.clearSplitSystemApps(viewModel.tunnelId) }
    }

    val requestApply =
        rememberRestartToApplyChanges(
            // Behind the kill switch the list isn't used, so there is nothing to restart
            needsRestart = uiState.needsRestart && sharedUiState.nativeVpn,
            onSave = viewModel::save,
        )

    val clipboard = rememberClipboardHelper()
    LaunchedEffect(uiState.isLoading, uiState.activeBehavior, uiState.selectedPackages().size) {
        sharedViewModel.setSplitAppListSize(
            if (uiState.isLoading || uiState.activeBehavior == SplitBehavior.ALL) null
            else uiState.selectedPackages().size,
        )
    }

    sharedViewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is LocalSideEffect.SaveChanges -> requestApply()
            is LocalSideEffect.CopyToClipboard -> viewModel.copyAppList { clipboard.copy(it) }
            is LocalSideEffect.PasteFromClipboard -> clipboard.paste(viewModel::pasteAppList)
            is LocalSideEffect.Modal.SelectTunnel ->
                navController.push(
                    Route.TunnelPicker(TunnelPickerKind.COPY_SPLIT, viewModel.tunnelId),
                )
            else -> Unit
        }
    }

    val pickResults: TunnelPickResults = koinInject()
    val pendingPick by pickResults.pick.collectAsStateWithLifecycle()
    LaunchedEffect(pendingPick) {
        pickResults.consume(TunnelPickerKind.COPY_SPLIT)?.let(viewModel::applyCopySource)
    }

    if (uiState.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(waveSpeed = 60.dp, modifier = Modifier.size(48.dp))
        }
        return
    }

    val multihopNote =
        remember(
            uiState.tunnel,
            uiState.multihopEntry,
            uiState.activeBehavior,
            uiState.includedPackages,
            uiState.excludedPackages,
        ) {
            uiState.multihopNote()
        }

    SplitTunnelContent(
        activeBehavior = uiState.activeBehavior,
        selectedPackages = uiState.selectedPackages(),
        installedPackages = uiState.installedPackages,
        onActiveBehaviorChange = { viewModel.setActiveBehavior(it) },
        onAppSelectionToggle = { appPackage, enabled ->
            viewModel.togglePackage(appPackage, enabled)
        },
        showSystemApps = showSystemApps,
        globalOverride = uiState.globalOverride,
        strictSplitEnabled = uiState.strictSplitEnabled,
        onStrictSplitClick = { navController.push(Route.Advanced) },
        multihopNote = multihopNote,
        inactiveNotice =
            sharedUiState.vpnOnlyInactiveReason?.let {
                stringResource(it) to
                    stringResource(
                        if (sharedUiState.tunnelMode == TunnelMode.PROXY)
                            R.string.split_not_applied_proxy
                        else R.string.split_not_applied_kill_switch,
                    )
            },
        entryFor = uiState.entryFor,
    )
}
