package com.zaneschepke.wireguardautotunnel.service.autotunnel

import com.wgtunnel.backend.autotunnel.AutoTunnelDecision
import com.wgtunnel.backend.autotunnel.AutoTunnelEngine
import com.zaneschepke.networkmonitor.ActiveNetwork
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.domain.model.AutoTunnelSettings
import com.zaneschepke.wireguardautotunnel.domain.model.HomeDnsTarget
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.state.AutoTunnelState
import com.zaneschepke.wireguardautotunnel.domain.state.HomeDnsVerdict
import com.zaneschepke.wireguardautotunnel.domain.state.NetworkState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDnsAutoTunnelTest {

    private val settings =
        AutoTunnelSettings(
            isTunnelOnWifiEnabled = true,
            isTunnelOnMobileDataEnabled = true,
            wifiDetectionMethod = WifiDetectionMethod.DNS,
            homeDnsHostname = "my-home.home.arpa",
            homeDnsAddress = "192.168.1.10",
            // Left over from another method, these must not count
            trustedNetworkSSIDs = listOf("*", AndroidNetworkMonitor.ANDROID_UNKNOWN_SSID),
            isWildcardsEnabled = true,
        )

    private fun wifi(id: String) =
        ActiveNetwork.Wifi(
            ssid = AndroidNetworkMonitor.ANDROID_UNKNOWN_SSID,
            bssid = AndroidNetworkMonitor.ANDROID_UNKNOWN_BSSID,
            securityType = null,
            networkId = id,
            network = null,
        )

    private fun state(network: ActiveNetwork, verdict: HomeDnsVerdict? = null) =
        AutoTunnelState(
            networkState = NetworkState(activeNetwork = network),
            settings = settings,
            tunnels = listOf(TunnelConfig(id = 1, name = "home", quickConfig = "")),
            confirmedHasUsableNetwork = true,
            homeDnsVerdict = verdict,
        )

    private fun startsTunnel(state: AutoTunnelState) =
        (AutoTunnelEngine().evaluate(state.toCore()) as? AutoTunnelDecision.Sync)?.start ==
            setOf(1L)

    @Test
    fun homeWifiNeedsNoTunnel() {
        val home = state(wifi("100"), HomeDnsVerdict("100", isHome = true))
        assertFalse(home.isHomeDnsPending)
        assertFalse(startsTunnel(home))
    }

    @Test
    fun otherWifiStartsTheTunnel() {
        val away = state(wifi("101"), HomeDnsVerdict("101", isHome = false))
        assertFalse(away.isHomeDnsPending)
        assertTrue(startsTunnel(away))
    }

    @Test
    fun mobileDataStartsTheTunnelWithoutACheck() {
        val mobile = state(ActiveNetwork.Cellular(null), HomeDnsVerdict("100", isHome = true))
        assertFalse(mobile.isHomeDnsPending)
        assertTrue(startsTunnel(mobile))
    }

    @Test
    fun homeVerdictDoesNotCarryOverToTheNextWifi() {
        val next = state(wifi("101"), HomeDnsVerdict("100", isHome = true))
        assertTrue(next.isHomeDnsPending)
        assertFalse(next.isHomeWifi)
    }

    @Test
    fun withoutASavedNameEveryWifiIsAway() {
        val unset =
            state(wifi("100")).let { it.copy(settings = it.settings.copy(homeDnsHostname = "")) }
        assertFalse(unset.isHomeDnsPending)
        assertTrue(startsTunnel(unset))
    }

    @Test
    fun captivePortalIsNotHeldBack() {
        assertFalse(state(wifi("100")).copy(confirmedCaptivePortal = true).isHomeDnsPending)
    }

    @Test
    fun otherWifisCountAsDifferentNetworks() {
        val first = state(wifi("101"), HomeDnsVerdict("101", isHome = false)).toCore().network
        val second = state(wifi("102"), HomeDnsVerdict("102", isHome = false)).toCore().network
        assertNotEquals(first.fingerprint(false), second.fingerprint(false))
    }

    @Test
    fun otherMethodsKeepTheirRules() {
        val network = wifi("100").copy(ssid = "Home")
        val byName =
            state(network, HomeDnsVerdict("100", isHome = true)).let {
                it.copy(
                    settings =
                        it.settings.copy(
                            wifiDetectionMethod = WifiDetectionMethod.SHIZUKU,
                            trustedNetworkSSIDs = listOf("Office"),
                            isWildcardsEnabled = false,
                        ),
                )
            }
        assertEquals("Home", byName.toCore().network.ssid)
        assertTrue(startsTunnel(byName))
    }

    @Test
    fun targetNeedsANameAndAnAddress() {
        assertEquals("nas.home.arpa", HomeDnsTarget.of(" nas.home.arpa. ", "10.0.0.2")?.hostname)
        assertNotNull(HomeDnsTarget.of("nas", "fd00::2"))
        assertNull(HomeDnsTarget.of("", "10.0.0.2"))
        assertNull(HomeDnsTarget.of("nas home", "10.0.0.2"))
        assertNull(HomeDnsTarget.of("10.0.0.2", "10.0.0.2"))
        assertNull(HomeDnsTarget.of("nas.home.arpa", "nas.home.arpa"))
    }
}
