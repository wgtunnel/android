package com.zaneschepke.wireguardautotunnel.ui.screens.settings.advanced.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.CustomBottomSheet
import com.zaneschepke.wireguardautotunnel.ui.common.sheet.SheetOption

const val HOTSPOT_TTL = 65
val PACKET_TTL_PRESETS = listOf(HOTSPOT_TTL, 64, 66)

@Composable
fun PacketTtlBottomSheet(
    ttl: Int?,
    onTtlChange: (Int?) -> Unit,
    onCustom: () -> Unit,
    onDismiss: () -> Unit,
) {
    val customTtl = ttl?.takeIf { it !in PACKET_TTL_PRESETS }
    val presets = PACKET_TTL_PRESETS.map { value ->
        SheetOption(
            leadingIcon =
                if (value == HOTSPOT_TTL) Icons.Outlined.WifiTethering else Icons.Outlined.Numbers,
            label =
                if (value == HOTSPOT_TTL) stringResource(R.string.packet_ttl_hotspot, value)
                else value.toString(),
            onClick = {
                onDismiss()
                onTtlChange(value)
            },
            selected = ttl == value,
        )
    }
    CustomBottomSheet(
        listOf(
            SheetOption(
                leadingIcon = Icons.Outlined.SettingsBackupRestore,
                label = stringResource(R.string.system_default),
                onClick = {
                    onDismiss()
                    onTtlChange(null)
                },
                selected = ttl == null,
            ),
        ) +
            presets +
            SheetOption(
                leadingIcon = Icons.Outlined.Edit,
                label =
                    if (customTtl != null)
                        stringResource(R.string.packet_ttl_custom_value, customTtl)
                    else stringResource(R.string.packet_ttl_custom),
                onClick = {
                    onDismiss()
                    onCustom()
                },
                selected = customTtl != null,
            ),
        title = stringResource(R.string.packet_ttl),
        description = stringResource(R.string.packet_ttl_desc),
    ) {
        onDismiss()
    }
}
