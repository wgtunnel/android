package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.edit

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokar.sonner.ToastType
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.banner.InfoNotice
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.InfoDialog
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.rememberRestartToApplyChanges
import com.zaneschepke.wireguardautotunnel.ui.common.functions.rememberClipboardHelper
import com.zaneschepke.wireguardautotunnel.ui.common.functions.rememberFileImportLauncherForResult
import com.zaneschepke.wireguardautotunnel.ui.common.functions.rememberQrScanner
import com.zaneschepke.wireguardautotunnel.ui.common.scroll.appScrollbar
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.CustomBottomSheet
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.SheetOption
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickResults
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker.TunnelPickerKind
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.edit.components.AddPeerButton
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.edit.components.InterfaceSection
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.edit.components.PeersSection
import com.zaneschepke.wireguardautotunnel.ui.sideeffect.LocalSideEffect
import com.zaneschepke.wireguardautotunnel.util.StringValue
import com.zaneschepke.wireguardautotunnel.viewmodel.ConfigEditViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun ConfigEditScreen(
    viewModel: ConfigEditViewModel,
    sharedViewModel: SharedAppViewModel = koinActivityViewModel(),
) {

    val uiState by viewModel.collectAsState()

    val navController = LocalNavController.current
    val pickResults: TunnelPickResults = koinInject()
    val pendingPick by pickResults.pick.collectAsStateWithLifecycle()
    LaunchedEffect(pendingPick) {
        pickResults.consume(TunnelPickerKind.COPY_CONFIG)?.let(viewModel::applyCopySource)
    }

    if (uiState.isLoading) return

    val scrollState = rememberScrollState()

    val isTv = LocalIsAndroidTV.current
    val clipboard = rememberClipboardHelper()
    var showUpdateKeys by rememberSaveable { mutableStateOf(false) }

    val scanKeys =
        rememberQrScanner(
            onScan = viewModel::updateKeysFrom,
            onMessage = sharedViewModel::showSnackMessage,
        )

    val pickKeysFile =
        rememberFileImportLauncherForResult(
            onNoFileExplorer = {
                sharedViewModel.showSnackMessage(
                    StringValue.StringResource(R.string.error_no_file_explorer),
                    ToastType.Error,
                )
            },
            onData = viewModel::updateKeysFromUri,
        )

    val requestApply =
        rememberRestartToApplyChanges(
            needsRestart = uiState.isRunning,
            onSave = viewModel::save,
        )

    sharedViewModel.collectSideEffect { sideEffect ->
        when (sideEffect) {
            is LocalSideEffect.SaveChanges -> requestApply()
            is LocalSideEffect.Modal.SelectTunnel ->
                navController.push(
                    Route.TunnelPicker(TunnelPickerKind.COPY_CONFIG, viewModel.tunnelId),
                )
            is LocalSideEffect.Sheet.UpdateKeys -> showUpdateKeys = true
            is LocalSideEffect.ShowSensitive -> {
                viewModel.toggleShowSensitiveData()
            }
            else -> Unit
        }
    }

    if (uiState.ui.pendingKeyUpdate != null) {
        InfoDialog(
            onAttest = viewModel::confirmKeyUpdate,
            onDismiss = viewModel::dismissKeyUpdate,
            title = stringResource(R.string.key_mismatch_title),
            body = { Text(stringResource(R.string.key_mismatch_message)) },
            confirmText = stringResource(R.string.update),
        )
    }

    if (showUpdateKeys) {
        CustomBottomSheet(
            buildList {
                add(
                    SheetOption(
                        Icons.Outlined.FileOpen,
                        stringResource(R.string.add_from_conf_file),
                        onClick = {
                            showUpdateKeys = false
                            pickKeysFile()
                        },
                    ),
                )
                if (!isTv)
                    add(
                        SheetOption(
                            Icons.Outlined.QrCode,
                            stringResource(R.string.add_from_qr),
                            onClick = {
                                showUpdateKeys = false
                                scanKeys()
                            },
                        ),
                    )
                add(
                    SheetOption(
                        Icons.Outlined.ContentPasteGo,
                        stringResource(R.string.add_from_clipboard),
                        onClick = {
                            showUpdateKeys = false
                            clipboard.paste(viewModel::updateKeysFrom)
                        },
                    ),
                )
            },
            title = stringResource(R.string.update_keys),
            description = stringResource(R.string.update_keys_description),
        ) {
            showUpdateKeys = false
        }
    }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        modifier =
            Modifier.fillMaxSize()
                .imePadding()
                .verticalScroll(scrollState)
                .appScrollbar(
                    state = scrollState.scrollIndicatorState,
                    orientation = Orientation.Vertical,
                ),
    ) {
        if (uiState.globalSettings.dnsEnabled || uiState.globalSettings.amneziaEnabled) {
            InfoNotice(
                title = stringResource(R.string.managed_globally),
                message = stringResource(R.string.global_override_notice),
            )
        }
        InterfaceSection(
            uiState = uiState,
            onInterfaceChange = viewModel::onInterfaceChange,
            onTunnelNameChange = viewModel::onTunnelNameChange,
            onMimic = viewModel::onMimicChange,
            onToggleScripts = viewModel::toggleShowScripts,
            onToggleAmneziaValues = viewModel::toggleShowAmneziaValues,
            onToggleDropdown = viewModel::setInterfaceDropdownExpanded,
            onToggleAmneziaCompat = viewModel::toggleAmneziaCompat,
        )
        PeersSection(
            uiState = uiState,
            onPeerDropdownExpanded = viewModel::setPeerDropdownExpanded,
            onRemove = viewModel::onRemovePeer,
            onToggleLan = viewModel::onToggleLan,
            onUpdatePeer = viewModel::onUpdatePeer,
        )
        AddPeerButton { viewModel.onAddPeer() }
        if (LocalIsAndroidTV.current) {
            Spacer(modifier = Modifier.height(300.dp))
        }
    }
}
