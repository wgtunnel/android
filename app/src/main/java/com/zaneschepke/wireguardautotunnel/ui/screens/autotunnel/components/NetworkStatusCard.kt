package com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zaneschepke.networkmonitor.ActiveNetwork
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.state.WifiDetectionIssue
import com.zaneschepke.wireguardautotunnel.ui.common.dropdown.AppDropdownMenu
import com.zaneschepke.wireguardautotunnel.ui.common.functions.rememberClipboardHelper
import com.zaneschepke.wireguardautotunnel.util.extensions.labelRes

@Composable
fun NetworkStatusCard(
    activeNetwork: ActiveNetwork?,
    modifier: Modifier = Modifier,
    issue: WifiDetectionIssue? = null,
) {
    val setUp = rememberWifiDetectionSetUp()
    val copy = rememberCopy()
    val wifi = activeNetwork as? ActiveNetwork.Wifi
    val ssid = wifi?.ssid?.takeIf { it != AndroidNetworkMonitor.ANDROID_UNKNOWN_SSID }
    val bssid = wifi?.bssid?.takeIf { it != AndroidNetworkMonitor.ANDROID_UNKNOWN_BSSID }

    val icon =
        when (activeNetwork) {
            is ActiveNetwork.Wifi -> Icons.Outlined.Wifi
            is ActiveNetwork.Ethernet -> Icons.Outlined.SettingsEthernet
            is ActiveNetwork.Cellular -> Icons.Outlined.SignalCellularAlt
            is ActiveNetwork.Disconnected,
            null -> Icons.Outlined.WifiOff
        }
    val typeName =
        stringResource(
            when (activeNetwork) {
                is ActiveNetwork.Wifi -> R.string.wifi
                is ActiveNetwork.Ethernet -> R.string.ethernet
                is ActiveNetwork.Cellular -> R.string.mobile_data
                is ActiveNetwork.Disconnected,
                null -> R.string.no_network
            },
        )
    // On Wi-Fi the name leads and the type labels it, elsewhere the type is all there is
    val [label, headline] =
        if (wifi != null) typeName to (ssid ?: stringResource(R.string.wifi_name_unavailable))
        else stringResource(R.string.active_network_label) to typeName

    Card(
        shape = RoundedCornerShape(12.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        headline,
                        style = MaterialTheme.typography.titleMedium,
                        color =
                            if (wifi != null && ssid == null) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                    )
                }
                if (ssid != null || bssid != null) CopyMenu(ssid, bssid, onCopy = copy)
            }

            if (wifi != null && (bssid != null || wifi.securityType != null)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bssid?.let { Detail(stringResource(R.string.bssid), it) }
                    wifi.securityType?.let {
                        Detail(stringResource(R.string.network_security_label), it.name)
                    }
                }
            }

            if (wifi != null && issue != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        stringResource(issue.labelRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { setUp(issue) }) {
                        Text(
                            stringResource(R.string.set_up),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Row {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(DETAIL_LABEL_WIDTH),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CopyMenu(ssid: String?, bssid: String?, onCopy: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.more_options),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ssid?.let {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy_network_name)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onCopy(it)
                    },
                )
            }
            bssid?.let {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.copy_bssid)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        expanded = false
                        onCopy(it)
                    },
                )
            }
        }
    }
}

@Composable
private fun rememberCopy(): (String) -> Unit {
    val context = LocalContext.current
    val resources = LocalResources.current
    val clipboard = rememberClipboardHelper()
    return { value ->
        clipboard.copy(value)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(
                    context,
                    resources.getString(R.string.copied_value, value),
                    Toast.LENGTH_SHORT,
                )
                .show()
        }
    }
}

private val DETAIL_LABEL_WIDTH = 96.dp
