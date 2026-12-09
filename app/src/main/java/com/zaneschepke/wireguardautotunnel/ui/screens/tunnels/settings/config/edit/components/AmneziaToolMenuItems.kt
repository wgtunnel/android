package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.config.edit.components

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.wgtunnel.parser.AmneziaPresets.Mimic
import com.zaneschepke.wireguardautotunnel.R

@Composable
fun AmneziaToolMenuItems(
    compatibilitySet: Boolean,
    onToggleCompatibility: () -> Unit,
    onMimic: (Mimic) -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                if (compatibilitySet) stringResource(R.string.remove_amnezia_compatibility)
                else stringResource(R.string.enable_amnezia_compatibility),
            )
        },
        onClick = onToggleCompatibility,
    )
    Mimic.entries.forEach { mimic ->
        DropdownMenuItem(text = { Text(mimic.label()) }, onClick = { onMimic(mimic) })
    }
}

@Composable
private fun Mimic.label(): String =
    stringResource(
        when (this) {
            Mimic.QUIC -> R.string.mimic_quic
            Mimic.DNS -> R.string.mimic_dns
            Mimic.SIP -> R.string.mimic_sip
            Mimic.STUN -> R.string.mimic_stun
        },
    )
