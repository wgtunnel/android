package com.zaneschepke.wireguardautotunnel.ui.state

import com.zaneschepke.networkmonitor.ActiveNetwork
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor
import com.zaneschepke.networkmonitor.ConnectivityState
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.domain.model.AutoTunnelSettings
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.hasWifiRules
import com.zaneschepke.wireguardautotunnel.domain.model.homeDnsTarget
import com.zaneschepke.wireguardautotunnel.domain.state.ShizukuStatus
import com.zaneschepke.wireguardautotunnel.domain.state.WifiDetectionIssue
import com.zaneschepke.wireguardautotunnel.domain.state.WifiDetectionStatus

data class AutoTunnelUiState(
    val connectivityState: ConnectivityState? = null,
    val autoTunnelActive: Boolean = false,
    val autoTunnelSettings: AutoTunnelSettings = AutoTunnelSettings(),
    val isBatteryOptimizationShown: Boolean = false,
    val tunnels: List<TunnelConfig> = emptyList(),
    val isLoading: Boolean = true,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    val rootGranted: Boolean? = null,
) {
    private val currentWifi: ActiveNetwork.Wifi?
        get() = connectivityState?.activeNetwork as? ActiveNetwork.Wifi

    val currentSsid: String?
        get() = currentWifi?.ssid?.takeIf { it != AndroidNetworkMonitor.ANDROID_UNKNOWN_SSID }

    val currentBssid: String?
        get() = currentWifi?.bssid?.takeIf { it != AndroidNetworkMonitor.ANDROID_UNKNOWN_BSSID }

    val hasWifiRules: Boolean
        get() = autoTunnelSettings.hasWifiRules(tunnels)

    val detectionIssue: WifiDetectionIssue?
        get() = detectionIssueFor(autoTunnelSettings.wifiDetectionMethod)

    fun detectionIssueFor(method: WifiDetectionMethod): WifiDetectionIssue? =
        WifiDetectionIssue.of(
            method = method,
            locationPermissionGranted = connectivityState?.locationPermissionsGranted,
            locationServicesEnabled = connectivityState?.locationServicesEnabled,
            shizuku = shizukuStatus,
            rootGranted = rootGranted,
            homeDnsSet = autoTunnelSettings.homeDnsTarget != null,
            privateDnsMode = connectivityState?.underlyingDnsInfo?.privateDnsMode,
        )

    fun detectionStatusFor(method: WifiDetectionMethod): WifiDetectionStatus? {
        val inUse = autoTunnelSettings.wifiDetectionMethod == method
        detectionIssueFor(method)?.let {
            return WifiDetectionStatus.NeedsSetUp(it, inUse)
        }
        return when {
            !isKnownToWork(method) -> null
            inUse -> WifiDetectionStatus.Working
            else -> WifiDetectionStatus.Available
        }
    }

    private fun isKnownToWork(method: WifiDetectionMethod): Boolean =
        when (method) {
            WifiDetectionMethod.DEFAULT,
            WifiDetectionMethod.LEGACY ->
                connectivityState?.locationPermissionsGranted == true &&
                    connectivityState.locationServicesEnabled
            WifiDetectionMethod.SHIZUKU -> shizukuStatus == ShizukuStatus.READY
            WifiDetectionMethod.ROOT -> rootGranted == true
            WifiDetectionMethod.DNS -> autoTunnelSettings.homeDnsTarget != null
        }
}
