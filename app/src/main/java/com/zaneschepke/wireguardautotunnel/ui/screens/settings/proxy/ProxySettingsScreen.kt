package com.zaneschepke.wireguardautotunnel.ui.screens.settings.proxy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Forward
import androidx.compose.material.icons.outlined.Forward5
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.wgtunnel.backend.model.isValidProxyBindAddress
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.model.ProxySettings
import com.zaneschepke.wireguardautotunnel.ui.common.button.RowLink
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.button.ThemedSwitch
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.InfoDialog
import com.zaneschepke.wireguardautotunnel.ui.common.dialog.rememberRestartToApplyChanges
import com.zaneschepke.wireguardautotunnel.ui.common.label.GroupLabel
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.common.textbox.ConfigurationTextBox
import com.zaneschepke.wireguardautotunnel.ui.sideeffect.LocalSideEffect
import com.zaneschepke.wireguardautotunnel.viewmodel.ProxySettingsViewModel
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

private enum class AddressDialog {
    SOCKS5,
    HTTP,
}

@Composable
fun ProxySettingsScreen(
    viewModel: ProxySettingsViewModel = koinViewModel(),
    sharedViewModel: SharedAppViewModel = koinActivityViewModel(),
) {
    val uiState by viewModel.collectAsState()

    if (uiState.isLoading) return

    val keyboardController = LocalSoftwareKeyboardController.current

    val keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() })
    val keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)

    var addressDialog by rememberSaveable { mutableStateOf<AddressDialog?>(null) }

    val requestApply =
        rememberRestartToApplyChanges(
            needsRestart =
                uiState.backendStatus.activeTunnels.isNotEmpty() && uiState.listenerChanged,
            onSave = viewModel::save,
        )

    sharedViewModel.collectSideEffect { sideEffect ->
        if (sideEffect is LocalSideEffect.SaveChanges) requestApply()
    }

    when (addressDialog) {
        AddressDialog.SOCKS5 ->
            BindAddressDialog(
                title = stringResource(R.string.socks_5_proxy),
                label = stringResource(R.string.socks_5_bind_address),
                address = uiState.socksBindAddress,
                defaultAddress = ProxySettings.DEFAULT_SOCKS_BIND_ADDRESS,
                onDone = {
                    viewModel.onSocksBindChanged(it)
                    addressDialog = null
                },
                onDismiss = { addressDialog = null },
            )
        AddressDialog.HTTP ->
            BindAddressDialog(
                title = stringResource(R.string.http_proxy),
                label = stringResource(R.string.http_bind_address),
                address = uiState.httpBindAddress,
                defaultAddress = ProxySettings.DEFAULT_HTTP_BIND_ADDRESS,
                onDone = {
                    viewModel.onHttpBindChanged(it)
                    addressDialog = null
                },
                onDismiss = { addressDialog = null },
            )
        null -> Unit
    }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
    ) {
        Column {
            GroupLabel(stringResource(R.string.socks5), Modifier.padding(horizontal = 16.dp))
            SurfaceRow(
                leading = { Icon(Icons.Outlined.Forward5, contentDescription = null) },
                title = stringResource(R.string.socks_5_proxy),
                description = {
                    RowValueText(
                        value =
                            uiState.socksBindAddress.ifBlank {
                                ProxySettings.DEFAULT_SOCKS_BIND_ADDRESS
                            },
                        enabled = uiState.socks5Enabled,
                        isError = uiState.isSocks5BindAddressError,
                    )
                },
                trailing = {
                    ThemedSwitch(
                        checked = uiState.socks5Enabled,
                        onClick = { viewModel.onSocks5EnabledChanged(it) },
                    )
                },
                trailingOutsideClickTarget = true,
                onClick = { addressDialog = AddressDialog.SOCKS5 },
            )
            if (uiState.socks5Enabled) {
                if (!uiState.loginRequired) {
                    SurfaceRow(
                        leading = {
                            Icon(Icons.AutoMirrored.Outlined.Forward, contentDescription = null)
                        },
                        title = stringResource(R.string.allow_socks4),
                        description = {
                            DescriptionText(stringResource(R.string.allow_socks4_desc))
                        },
                        trailing = {
                            ThemedSwitch(
                                checked = uiState.allowSocks4,
                                onClick = { viewModel.onAllowSocks4Changed(it) },
                            )
                        },
                        onClick = { viewModel.onAllowSocks4Changed(!uiState.allowSocks4) },
                    )
                }
                AdGuardSection(
                    enabled = uiState.adGuardEnabled,
                    password = uiState.adGuardPassword,
                    isPasswordError = uiState.isAdGuardPasswordError,
                    onEnabledChanged = viewModel::onAdGuardEnabledChanged,
                    onPasswordChanged = viewModel::onAdGuardPasswordChanged,
                )
            }
        }
        Column {
            GroupLabel(stringResource(R.string.http), Modifier.padding(horizontal = 16.dp))
            SurfaceRow(
                leading = { Icon(Icons.Outlined.Http, contentDescription = null) },
                title = stringResource(R.string.http_proxy),
                description = {
                    RowValueText(
                        value =
                            uiState.httpBindAddress.ifBlank {
                                ProxySettings.DEFAULT_HTTP_BIND_ADDRESS
                            },
                        enabled = uiState.httpEnabled,
                        isError = uiState.isHttpBindAddressError,
                    )
                },
                trailing = {
                    ThemedSwitch(
                        checked = uiState.httpEnabled,
                        onClick = { viewModel.onHttpEnabledChanged(it) },
                    )
                },
                trailingOutsideClickTarget = true,
                onClick = { addressDialog = AddressDialog.HTTP },
            )
        }
        if (uiState.socks5Enabled || uiState.httpEnabled) {
            Column {
                GroupLabel(
                    stringResource(R.string.proxy_credentials),
                    Modifier.padding(horizontal = 16.dp),
                )
                SurfaceRow(
                    leading = { Icon(Icons.Outlined.Key, contentDescription = null) },
                    title =
                        stringResource(
                            R.string.recommended_template,
                            stringResource(R.string.require_login),
                        ),
                    description = { DescriptionText(stringResource(R.string.require_login_desc)) },
                    trailing = {
                        ThemedSwitch(
                            checked = uiState.loginRequired,
                            onClick = { viewModel.onLoginRequiredChanged(it) },
                        )
                    },
                    onClick = { viewModel.onLoginRequiredChanged(!uiState.loginRequired) },
                )
                if (uiState.loginRequired) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
                    ) {
                        ConfigurationTextBox(
                            modifier = Modifier.fillMaxWidth(),
                            value = uiState.proxyUsername,
                            onValueChange = {
                                if (uiState.isUserNameError) viewModel.clearUsernameError()
                                viewModel.onUsernameChanged(it)
                            },
                            label = stringResource(R.string.username),
                            isError = uiState.isUserNameError,
                            hint = "",
                            keyboardActions = keyboardActions,
                            keyboardOptions = keyboardOptions,
                        )
                        PasswordTextBox(
                            value = uiState.proxyPassword,
                            onValueChange = {
                                if (uiState.isPasswordError) viewModel.clearPasswordError()
                                viewModel.onPasswordChanged(it)
                            },
                            label = stringResource(R.string.password),
                            isError = uiState.isPasswordError,
                            visible = uiState.passwordVisible,
                            onVisibilityChanged = viewModel::onPasswordVisibilityChanged,
                            keyboardActions = keyboardActions,
                            keyboardOptions = keyboardOptions,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdGuardSection(
    enabled: Boolean,
    password: String,
    isPasswordError: Boolean,
    onEnabledChanged: (Boolean) -> Unit,
    onPasswordChanged: (String) -> Unit,
) {
    var showPasswordDialog by rememberSaveable { mutableStateOf(false) }

    if (showPasswordDialog) {
        AutomationPasswordDialog(
            password = password,
            onDone = {
                onPasswordChanged(it)
                showPasswordDialog = false
            },
            onDismiss = { showPasswordDialog = false },
        )
    }

    SurfaceRow(
        leading = { Icon(Icons.Outlined.Shield, contentDescription = null) },
        title = stringResource(R.string.adguard_integration),
        description = { DescriptionText(stringResource(R.string.adguard_integration_desc)) },
        link =
            RowLink(
                text = stringResource(R.string.setup_steps),
                url = stringResource(R.string.docs_adguard),
            ),
        trailing = { ThemedSwitch(checked = enabled, onClick = { onEnabledChanged(it) }) },
        onClick = { onEnabledChanged(!enabled) },
    )
    if (!enabled) return
    SurfaceRow(
        leading = { Icon(Icons.Outlined.Key, contentDescription = null) },
        title = stringResource(R.string.automation_password),
        description = {
            RowValueText(
                value =
                    if (password.isBlank()) stringResource(R.string.not_set)
                    else "•".repeat(password.length),
                enabled = true,
                isError = isPasswordError,
            )
        },
        onClick = { showPasswordDialog = true },
    )
}

@Composable
private fun AutomationPasswordDialog(
    password: String,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(password) }
    var visible by remember { mutableStateOf(false) }
    InfoDialog(
        title = stringResource(R.string.automation_password),
        body = {
            PasswordTextBox(
                value = value,
                onValueChange = { value = it },
                label = stringResource(R.string.password),
                isError = false,
                visible = visible,
                onVisibilityChanged = { visible = it },
                keyboardActions = KeyboardActions(onDone = { onDone(value.trim()) }),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
        },
        confirmText = stringResource(R.string.done),
        onAttest = { onDone(value.trim()) },
        onDismiss = onDismiss,
    )
}

@Composable
private fun PasswordTextBox(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    visible: Boolean,
    onVisibilityChanged: (Boolean) -> Unit,
    keyboardActions: KeyboardActions,
    keyboardOptions: KeyboardOptions,
) {
    ConfigurationTextBox(
        modifier = Modifier.fillMaxWidth(),
        value = value,
        onValueChange = onValueChange,
        label = label,
        isError = isError,
        hint = "",
        keyboardActions = keyboardActions,
        keyboardOptions = keyboardOptions,
        trailing = {
            IconButton(onClick = { onVisibilityChanged(!visible) }) {
                Icon(Icons.Outlined.RemoveRedEye, stringResource(R.string.show_password))
            }
        },
        textObfuscationMode =
            if (visible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
    )
}

@Composable
private fun RowValueText(value: String, enabled: Boolean, isError: Boolean) {
    if (isError) {
        Text(
            value,
            style =
                MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.error),
        )
    } else {
        DescriptionText(value, disabled = !enabled)
    }
}

/** Edits a bind address, where an empty field means the default. */
@Composable
private fun BindAddressDialog(
    title: String,
    label: String,
    address: String,
    defaultAddress: String,
    onDone: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(address) }
    val valid = value.isBlank() || value.trim().isValidProxyBindAddress()
    InfoDialog(
        title = title,
        body = {
            ConfigurationTextBox(
                modifier = Modifier.fillMaxWidth(),
                value = value,
                onValueChange = { value = it },
                label = label,
                isError = !valid,
                hint = stringResource(R.string.defaults_to_template, defaultAddress),
                keyboardActions = KeyboardActions(onDone = { if (valid) onDone(value.trim()) }),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
        },
        confirmText = stringResource(R.string.done),
        confirmEnabled = valid,
        onAttest = { onDone(value.trim()) },
        onDismiss = onDismiss,
    )
}
