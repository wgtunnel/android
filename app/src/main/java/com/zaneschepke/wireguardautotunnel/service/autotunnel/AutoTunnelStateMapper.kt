package com.zaneschepke.wireguardautotunnel.service.autotunnel

import android.net.NetworkCapabilities
import com.wgtunnel.backend.autotunnel.AutoTunnelNetwork
import com.wgtunnel.backend.autotunnel.AutoTunnelNetworkType
import com.wgtunnel.backend.autotunnel.AutoTunnelPolicy
import com.wgtunnel.backend.autotunnel.AutoTunnelSnapshot
import com.wgtunnel.backend.autotunnel.AutoTunnelTunnel
import com.zaneschepke.networkmonitor.ActiveNetwork
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.state.AutoTunnelState
import kotlin.time.Duration.Companion.seconds

fun AutoTunnelState.toCore(): AutoTunnelSnapshot {
    val wifi = networkState.activeNetwork as? ActiveNetwork.Wifi
    return AutoTunnelSnapshot(
        network =
            AutoTunnelNetwork(
                type =
                    when (networkState.activeNetwork) {
                        is ActiveNetwork.Wifi -> AutoTunnelNetworkType.WIFI
                        is ActiveNetwork.Ethernet -> AutoTunnelNetworkType.ETHERNET
                        is ActiveNetwork.Cellular -> AutoTunnelNetworkType.CELLULAR
                        is ActiveNetwork.Disconnected -> AutoTunnelNetworkType.DISCONNECTED
                    },
                ssid = wifi?.ssid.orEmpty(),
                bssid = wifi?.bssid.orEmpty(),
                hasUsableNetwork = confirmedHasUsableNetwork,
                // Debounced. Reacts to detected immediately but only cleared once false has
                // held stable for a duration
                captivePortal = wifi != null && confirmedCaptivePortal,
                // Internet confirmed again on the same network clears unreachable tunnels
                isValidated =
                    networkState.activeNetwork.capabilities?.hasCapability(
                        NetworkCapabilities.NET_CAPABILITY_VALIDATED,
                    ) == true,
            ),
        policy =
            AutoTunnelPolicy(
                isTunnelOnWifiEnabled = settings.isTunnelOnWifiEnabled,
                isTunnelOnEthernetEnabled = settings.isTunnelOnEthernetEnabled,
                isTunnelOnMobileDataEnabled = settings.isTunnelOnMobileDataEnabled,
                isWildcardsEnabled = settings.isWildcardsEnabled,
                isStopOnNoInternetEnabled = settings.isStopOnNoInternetEnabled,
                disableTunnelOnCaptivePortal = settings.disableTunnelOnCaptivePortal,
                trustedNetworkSsids = settings.trustedNetworkSSIDs,
                trustedNetworkBssids = settings.trustedNetworkBSSIDs,
                wifiStopDelay = settings.wifiStopDelaySec.seconds,
                respectOtherVpn = settings.isRespectOtherVpnEnabled,
                isFallbackEnabled = settings.isTunnelFallbackEnabled,
            ),
        tunnels = tunnels.map { it.toCore(tunnels) },
        // Proxy mode doesn't use Android's VPN, so it runs alongside another VPN
        otherVpnActive = otherVpnActive && tunnelMode == TunnelMode.VPN,
    )
}

private fun TunnelConfig.toCore(tunnels: List<TunnelConfig>): AutoTunnelTunnel {
    return AutoTunnelTunnel(
        id = id.toLong(),
        name = name,
        isPrimaryTunnel = isPrimaryTunnel,
        isEthernetTunnel = isEthernetTunnel,
        isMobileDataTunnel = isMobileDataTunnel,
        tunnelNetworks = tunnelNetworks,
        tunnelBssids = tunnelBSSIDs,
        onUnreachable = onUnreachable,
        failoverTiming = failoverTiming,
        fallbackTunnelIds = resolveFallbacks(tunnels).map { it.id.toLong() },
    )
}
