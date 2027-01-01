package com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.detection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.ui.LocalNavController
import com.zaneschepke.wireguardautotunnel.ui.common.button.IconSurfaceButton
import com.zaneschepke.wireguardautotunnel.ui.common.label.StatusLine
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.navigation.Route
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.AutoTunnelScreenSideEffect
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components.NetworkStatusCard
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components.asStatus
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.components.rememberWifiDetectionSetUp
import com.zaneschepke.wireguardautotunnel.util.extensions.asDescriptionString
import com.zaneschepke.wireguardautotunnel.util.extensions.asTitleString
import com.zaneschepke.wireguardautotunnel.viewmodel.AutoTunnelViewModel
import org.koin.androidx.compose.koinViewModel
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

@Composable
fun WifiDetectionMethodScreen(viewModel: AutoTunnelViewModel = koinViewModel()) {
    val context = LocalContext.current
    val navController = LocalNavController.current
    val setUp = rememberWifiDetectionSetUp()

    val uiState by viewModel.collectAsState()

    viewModel.collectSideEffect {
        if (it == AutoTunnelScreenSideEffect.LOCATION_NEEDED) {
            navController.push(Route.LocationDisclosure)
        }
    }

    // Location permission and services change in system settings, outside the app
    LifecycleResumeEffect(Unit) {
        viewModel.refreshDetection()
        onPauseOrDispose {}
    }

    if (uiState.isLoading) return

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top),
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
    ) {
        NetworkStatusCard(activeNetwork = uiState.connectivityState?.activeNetwork)

        DescriptionText(stringResource(R.string.wifi_detection_desc))

        WifiDetectionMethod.entries.forEach { method ->
            val selected = uiState.autoTunnelSettings.wifiDetectionMethod == method
            IconSurfaceButton(
                title = method.asTitleString(context),
                onClick = {
                    val issue = uiState.detectionIssueFor(method)
                    // Already picked, so fix what it still needs
                    if (method == WifiDetectionMethod.DNS) navController.push(Route.HomeDns)
                    else if (selected && issue != null && method.needsLocationPermissions())
                        setUp(issue)
                    else viewModel.setWifiDetectionMethod(method)
                },
                selected = selected,
                description = method.asDescriptionString(context),
                footer = uiState.detectionStatusFor(method)?.let { { StatusLine(it.asStatus()) } },
            )
        }
    }
}
