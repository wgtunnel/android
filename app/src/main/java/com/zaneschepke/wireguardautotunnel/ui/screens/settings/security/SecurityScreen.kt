package com.zaneschepke.wireguardautotunnel.ui.screens.settings.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.Widgets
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
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.lock.AppLockChange
import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod
import com.zaneschepke.wireguardautotunnel.ui.common.banner.InfoNotice
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.button.ThemedSwitch
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.CustomBottomSheet
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.SheetOption
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState

@Composable
fun SecurityScreen(viewModel: SharedAppViewModel = koinActivityViewModel()) {

    val uiState by viewModel.collectAsState()
    val lock = uiState.appLock
    var showMethodSheet by rememberSaveable { mutableStateOf(false) }

    fun select(method: AppLockMethod?) {
        if (method == lock.selectedMethod) return
        viewModel.requestLockChange(
            when (method) {
                null -> AppLockChange.TURN_OFF
                AppLockMethod.PIN -> AppLockChange.USE_PIN
                AppLockMethod.DEVICE -> AppLockChange.USE_DEVICE_LOCK
            },
        )
    }

    fun setLockQuickControls(enabled: Boolean) {
        if (enabled) viewModel.setLockQuickControls(true)
        else viewModel.requestLockChange(AppLockChange.UNLOCK_QUICK_CONTROLS)
    }

    if (showMethodSheet) {
        // Device lock can't be chosen without a screen lock, which most TVs don't have
        val methods = buildList {
            add(null)
            if (lock.deviceLockAvailable || lock.selectedMethod == AppLockMethod.DEVICE) {
                add(AppLockMethod.DEVICE)
            }
            add(AppLockMethod.PIN)
        }
        CustomBottomSheet(
            methods.map { method ->
                SheetOption(
                    leadingIcon = method.icon(),
                    label = method.label(),
                    description = method.description(),
                    selected = method == lock.selectedMethod,
                    onClick = {
                        showMethodSheet = false
                        select(method)
                    },
                )
            },
            title = stringResource(R.string.app_lock),
            description = stringResource(R.string.app_lock_desc),
        ) {
            showMethodSheet = false
        }
    }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        modifier = Modifier.verticalScroll(rememberScrollState()).fillMaxSize(),
    ) {
        InfoNotice(
            title = stringResource(R.string.device_lock_missing),
            message = stringResource(R.string.device_lock_missing_desc),
            visible = lock.deviceLockMissing,
        )
        SurfaceRow(
            leading = { Icon(Icons.Outlined.ScreenLockPortrait, contentDescription = null) },
            title = stringResource(R.string.screen_recording_protection),
            trailing = {
                ThemedSwitch(
                    checked = uiState.isScreenRecordingProtectionEnabled,
                    onClick = { viewModel.setScreenRecordingSecurity(it) },
                )
            },
            description = {
                DescriptionText(stringResource(R.string.screen_recording_protection_desc))
            },
            onClick = {
                viewModel.setScreenRecordingSecurity(!uiState.isScreenRecordingProtectionEnabled)
            },
        )
        Column {
            SurfaceRow(
                leading = { Icon(lock.selectedMethod.icon(), contentDescription = null) },
                title = stringResource(R.string.app_lock),
                description = { DescriptionText(lock.selectedMethod.label()) },
                trailing = { modifier ->
                    IconButton(onClick = { showMethodSheet = true }, modifier) {
                        Icon(
                            Icons.Outlined.ExpandMore,
                            contentDescription = stringResource(R.string.select),
                        )
                    }
                },
                onClick = { showMethodSheet = true },
            )
            if (lock.enabled) {
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.Widgets, contentDescription = null) },
                    title = stringResource(R.string.lock_quick_controls),
                    trailing = { modifier ->
                        ThemedSwitch(
                            checked = lock.lockQuickControls,
                            onClick = { setLockQuickControls(it) },
                            modifier = modifier,
                        )
                    },
                    description = {
                        DescriptionText(stringResource(R.string.lock_quick_controls_desc))
                    },
                    onClick = { setLockQuickControls(!lock.lockQuickControls) },
                )
            }
        }
    }
}

private fun AppLockMethod?.icon(): ImageVector =
    when (this) {
        null -> Icons.Outlined.LockOpen
        AppLockMethod.DEVICE -> Icons.Outlined.Fingerprint
        AppLockMethod.PIN -> Icons.Outlined.Pin
    }

@Composable
private fun AppLockMethod?.label(): String =
    stringResource(
        when (this) {
            null -> R.string.off
            AppLockMethod.DEVICE -> R.string.device_lock
            AppLockMethod.PIN -> R.string.app_pin
        },
    )

@Composable
private fun AppLockMethod?.description(): String =
    stringResource(
        when (this) {
            null -> R.string.app_lock_off_desc
            AppLockMethod.DEVICE -> R.string.device_lock_desc
            AppLockMethod.PIN -> R.string.app_pin_desc
        },
    )
