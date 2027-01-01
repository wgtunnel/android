package com.zaneschepke.wireguardautotunnel.domain.state

import com.zaneschepke.networkmonitor.ActiveNetwork
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.domain.model.AutoTunnelSettings
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.homeDnsTarget

data class AutoTunnelState(
    val networkState: NetworkState = NetworkState(),
    val settings: AutoTunnelSettings = AutoTunnelSettings(),
    val tunnelMode: TunnelMode = TunnelMode.VPN,
    val tunnels: List<TunnelConfig> = emptyList(),
    // Debounced separately from networkState.activeNetwork's raw captive-portal capability.
    // Android's captive portal can flap on flaky networks, so this only reports
    // false once the raw signal has held false for a certain duration.
    val confirmedCaptivePortal: Boolean = false,
    // Debounced separately from networkState.hasUsableNetwork. Android's connectivity
    // validation can flap true/false for an extended period during network transitions
    val confirmedHasUsableNetwork: Boolean = false,
    // Another app's VPN is connected, never our own
    val otherVpnActive: Boolean = false,
    // The last answer of the home DNS check, which may still be about an earlier network
    val homeDnsVerdict: HomeDnsVerdict? = null,
) {
    private val wifi: ActiveNetwork.Wifi?
        get() = networkState.activeNetwork as? ActiveNetwork.Wifi

    val usesHomeDns: Boolean
        get() = settings.wifiDetectionMethod == WifiDetectionMethod.DNS

    /** Only an answer about the current Wi-Fi counts */
    val isHomeWifi: Boolean
        get() =
            usesHomeDns &&
                homeDnsVerdict?.isHome == true &&
                homeDnsVerdict.networkId == wifi?.networkId

    /**
     * Whether the current Wi-Fi is still being checked, which takes a few seconds at most. Nothing
     * should change until then. A captive portal keeps its own handling.
     */
    val isHomeDnsPending: Boolean
        get() =
            usesHomeDns &&
                settings.isTunnelOnWifiEnabled &&
                settings.homeDnsTarget != null &&
                !confirmedCaptivePortal &&
                wifi.let { it != null && it.networkId != homeDnsVerdict?.networkId }
}

data class HomeDnsVerdict(val networkId: String, val isHome: Boolean)
