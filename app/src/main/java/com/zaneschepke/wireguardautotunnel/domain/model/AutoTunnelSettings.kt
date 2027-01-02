package com.zaneschepke.wireguardautotunnel.domain.model

import com.zaneschepke.networkmonitor.dns.parseIpLiteral
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiStopDelay
import java.net.InetAddress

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
    val homeDnsHostname: String = "",
    val homeDnsAddress: String = "",
)

/** The DNS name that is only answered with [address] on the home network */
data class HomeDnsTarget(val hostname: String, val address: InetAddress) {
    companion object {
        /** Null unless both are usable */
        fun of(hostname: String, address: String): HomeDnsTarget? {
            if (!isHostname(hostname)) return null
            return parseIpLiteral(address)?.let { HomeDnsTarget(hostname.normalized(), it) }
        }

        // An IP address as the name would match without any DNS server
        fun isHostname(value: String): Boolean {
            val name = value.normalized()
            return name.length <= MAX_HOSTNAME_LENGTH &&
                HOSTNAME.matches(name) &&
                parseIpLiteral(name) == null
        }

        fun isAddress(value: String): Boolean = parseIpLiteral(value) != null

        private fun String.normalized() = trim().removeSuffix(".")

        private const val MAX_HOSTNAME_LENGTH = 253
        private val HOSTNAME = Regex("""[A-Za-z0-9_-]{1,63}(\.[A-Za-z0-9_-]{1,63})*""")
    }
}

val AutoTunnelSettings.homeDnsTarget: HomeDnsTarget?
    get() = HomeDnsTarget.of(homeDnsHostname, homeDnsAddress)

fun AutoTunnelSettings.hasWifiRules(tunnels: List<TunnelConfig>): Boolean =
    // Every Wi-Fi is judged by DNS, so there is always a rule
    wifiDetectionMethod == WifiDetectionMethod.DNS ||
        trustedNetworkSSIDs.isNotEmpty() ||
        trustedNetworkBSSIDs.isNotEmpty() ||
        tunnels.any { (val tunnelNetworks, val tunnelBSSIDs) ->
            tunnelNetworks.isNotEmpty() || tunnelBSSIDs.isNotEmpty()
        }
