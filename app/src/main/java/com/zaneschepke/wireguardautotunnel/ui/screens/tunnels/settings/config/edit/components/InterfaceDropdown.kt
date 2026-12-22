package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.edit.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wgtunnel.parser.AmneziaPresets.Mimic
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.screens.pin.LocalAppLocked
import com.zaneschepke.wireguardautotunnel.ui.state.ConfigUiState
import com.zaneschepke.wireguardautotunnel.ui.theme.raisedSurface

@Composable
fun InterfaceDropdown(
    uiState: ConfigUiState,
    onToggleDropdown: (Boolean) -> Unit,
    onToggleScripts: () -> Unit,
    onToggleAmneziaValues: () -> Unit,
    onToggleAmneziaCompatibility: () -> Unit,
    onMimic: (Mimic) -> Unit,
) {
    Column {
        IconButton(onClick = { onToggleDropdown(true) }) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.quick_actions),
            )
        }
        DropdownMenu(
            expanded = uiState.ui.isInterfaceDropdownExpanded && !LocalAppLocked.current,
            onDismissRequest = { onToggleDropdown(false) },
            containerColor = MaterialTheme.colorScheme.raisedSurface.copy(alpha = 0.8f),
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (uiState.ui.showScripts) stringResource(R.string.hide_scripts)
                        else stringResource(R.string.show_scripts),
                    )
                },
                onClick = {
                    onToggleDropdown(false)
                    onToggleScripts()
                },
            )
            if (!uiState.globalSettings.amneziaEnabled)
                DropdownMenuItem(
                    text = {
                        Text(
                            if (uiState.ui.showAmneziaValues)
                                stringResource(R.string.hide_amnezia_properties)
                            else stringResource(R.string.show_amnezia_properties),
                        )
                    },
                    onClick = {
                        onToggleDropdown(false)
                        onToggleAmneziaValues()
                    },
                )
            AmneziaToolMenuItems(
                compatibilitySet = uiState.isAmneziaCompatibilitySet,
                onToggleCompatibility = {
                    onToggleDropdown(false)
                    onToggleAmneziaCompatibility()
                },
                onMimic = { mimic ->
                    onToggleDropdown(false)
                    onMimic(mimic)
                },
            )
        }
    }
}
