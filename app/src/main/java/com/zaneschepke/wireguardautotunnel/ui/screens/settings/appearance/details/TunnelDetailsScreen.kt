package com.zaneschepke.wireguardautotunnel.ui.screens.settings.appearance.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.enums.MainScreenItem
import com.zaneschepke.wireguardautotunnel.ui.common.button.SurfaceRow
import com.zaneschepke.wireguardautotunnel.ui.common.button.ThemedSwitch
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.viewmodel.SharedAppViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import org.orbitmvi.orbit.compose.collectAsState

@Composable
fun TunnelDetailsScreen(sharedViewModel: SharedAppViewModel = koinActivityViewModel()) {
    val appState by sharedViewModel.collectAsState()

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top,
        modifier = Modifier.verticalScroll(rememberScrollState()).fillMaxSize(),
    ) {
        MainScreenItem.entries.forEach { item ->
            val checked = appState.display.shows(item)
            SurfaceRow(
                leading = { Icon(item.icon, contentDescription = null) },
                title = stringResource(item.title),
                description = { DescriptionText(stringResource(item.description)) },
                trailing = { modifier ->
                    ThemedSwitch(
                        checked = checked,
                        onClick = { sharedViewModel.setMainScreenItem(item, it) },
                        modifier = modifier,
                    )
                },
                onClick = { sharedViewModel.setMainScreenItem(item, !checked) },
            )
        }
    }
}

private val MainScreenItem.icon: ImageVector
    get() =
        when (this) {
            MainScreenItem.STATUS -> Icons.Outlined.MonitorHeart
            MainScreenItem.UPTIME -> Icons.Outlined.Timer
            MainScreenItem.RESTORE_COUNT -> Icons.Outlined.Autorenew
            MainScreenItem.PEER_DETAILS -> Icons.Outlined.Hub
            MainScreenItem.ENDPOINT -> Icons.Outlined.Public
            MainScreenItem.PROXY -> Icons.Outlined.Lan
        }

private val MainScreenItem.title: Int
    get() =
        when (this) {
            MainScreenItem.STATUS -> R.string.detail_status
            MainScreenItem.UPTIME -> R.string.detail_uptime
            MainScreenItem.RESTORE_COUNT -> R.string.detail_recovery_attempts
            MainScreenItem.PEER_DETAILS -> R.string.detail_peer
            MainScreenItem.ENDPOINT -> R.string.endpoint
            MainScreenItem.PROXY -> R.string.detail_proxy
        }

private val MainScreenItem.description: Int
    get() =
        when (this) {
            MainScreenItem.STATUS -> R.string.detail_status_desc
            MainScreenItem.UPTIME -> R.string.detail_uptime_desc
            MainScreenItem.RESTORE_COUNT -> R.string.detail_recovery_attempts_desc
            MainScreenItem.PEER_DETAILS -> R.string.detail_peer_desc
            MainScreenItem.ENDPOINT -> R.string.detail_endpoint_desc
            MainScreenItem.PROXY -> R.string.detail_proxy_desc
        }
