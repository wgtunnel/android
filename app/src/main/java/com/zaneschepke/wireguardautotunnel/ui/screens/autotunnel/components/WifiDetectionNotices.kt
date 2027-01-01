package com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.state.WifiDetectionIssue
import com.zaneschepke.wireguardautotunnel.domain.state.WifiDetectionStatus
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.banner.InfoNotice
import com.zaneschepke.wireguardautotunnel.ui.common.label.Status
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.state.AutoTunnelUiState
import com.zaneschepke.wireguardautotunnel.util.extensions.labelRes
import com.zaneschepke.wireguardautotunnel.util.extensions.launchLocationServicesSettings
import com.zaneschepke.wireguardautotunnel.util.extensions.launchNetworkAndInternetSettings

@Composable
fun WifiDetectionNotice(
    state: AutoTunnelUiState,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    val issue = state.detectionIssue
    val setUp = rememberWifiDetectionSetUp()
    InfoNotice(
        title = stringResource(R.string.wifi_detection_not_set_up),
        message = issue?.let { stringResource(it.labelRes) },
        actionLabel = stringResource(R.string.set_up),
        onClick = { issue?.let(setUp) },
        visible = visible && issue != null,
        modifier = modifier,
    )
}

@Composable
fun rememberWifiDetectionSetUp(): (WifiDetectionIssue) -> Unit {
    val context = LocalContext.current
    val navController = LocalNavController.current
    return { issue ->
        when (issue) {
            WifiDetectionIssue.LOCATION_PERMISSION -> navController.push(Route.LocationDisclosure)
            WifiDetectionIssue.LOCATION_SERVICES -> context.launchLocationServicesSettings()
            WifiDetectionIssue.SHIZUKU_NOT_RUNNING,
            WifiDetectionIssue.SHIZUKU_PERMISSION,
            WifiDetectionIssue.ROOT_DENIED -> navController.push(Route.WifiDetectionMethod)
            WifiDetectionIssue.HOME_DNS_NOT_SET -> navController.push(Route.HomeDns)
            WifiDetectionIssue.PRIVATE_DNS -> context.launchNetworkAndInternetSettings()
        }
    }
}

@Composable
fun WifiDetectionStatus.asStatus(): Status =
    when (this) {
        is WifiDetectionStatus.NeedsSetUp ->
            Status(
                stringResource(issue.labelRes),
                if (inUse) Status.Tone.ERROR else Status.Tone.NEUTRAL,
            )
        WifiDetectionStatus.Working ->
            Status(stringResource(R.string.wifi_detection_working), Status.Tone.GOOD)
        WifiDetectionStatus.Available ->
            Status(stringResource(R.string.wifi_detection_available), Status.Tone.NEUTRAL)
    }
