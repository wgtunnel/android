package com.zaneschepke.wireguardautotunnel.domain.model

import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiStopDelay

data class AutoTunnelSettings(
    val id: Int = 0,
    val isAutoTunnelEnabled: Boolean = false,
    val isTunnelOnMobileDataEnabled: Boolean = false,
    val trustedNetworkSSIDs: List<String> = emptyList(),
    val isTunnelOnEthernetEnabled: Boolean = false,
    val isTunnelOnWifiEnabled: Boolean = false,
    val isWildcardsEnabled: Boolean = false,
    val isStopOnNoInternetEnabled: Boolean = false,
    val isTunnelOnUnsecureEnabled: Boolean = false,
    val wifiDetectionMethod: WifiDetectionMethod = WifiDetectionMethod.fromValue(0),
    val startOnBoot: Boolean = false,
    val disableTunnelOnCaptivePortal: Boolean = true,
    val trustedNetworkBSSIDs: List<String> = emptyList(),
    val isWifiWithoutInternetAsMobileEnabled: Boolean = true,
    val isAndroidAutoSettleEnabled: Boolean = true,
    val wifiStopDelaySec: Int = WifiStopDelay.DEFAULT.seconds,
    val isRespectOtherVpnEnabled: Boolean = false,
    val isTunnelFallbackEnabled: Boolean = true,
)

fun AutoTunnelSettings.hasWifiRules(tunnels: List<TunnelConfig>): Boolean =
    trustedNetworkSSIDs.isNotEmpty() ||
        trustedNetworkBSSIDs.isNotEmpty() ||
        tunnels.any { (val tunnelNetworks, val tunnelBSSIDs) ->
            tunnelNetworks.isNotEmpty() || tunnelBSSIDs.isNotEmpty()
        }
