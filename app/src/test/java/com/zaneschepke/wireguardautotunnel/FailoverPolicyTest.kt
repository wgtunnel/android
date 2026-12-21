package com.zaneschepke.wireguardautotunnel

import com.zaneschepke.wireguardautotunnel.core.failover.FailoverPolicy
import com.zaneschepke.wireguardautotunnel.core.failover.NetworkContext
import com.zaneschepke.wireguardautotunnel.core.failover.TunnelSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FailoverPolicyTest {

    private fun snap(
        id: Int,
        eligible: Boolean = true,
        primary: Boolean = false,
        position: Int = id,
        networks: List<String> = emptyList(),
        bssids: List<String> = emptyList(),
        mobile: Boolean = false,
        entry: Int? = null,
        host: String? = "vpn$id.example.com",
    ) = TunnelSnapshot(
        id = id,
        name = "t$id",
        position = position,
        isPrimary = primary,
        failoverEligible = eligible,
        tunnelNetworks = networks,
        tunnelBSSIDs = bssids,
        isMobileDataTunnel = mobile,
        entryTunnelId = entry,
        endpointHost = host,
    )

    private val wifi = NetworkContext(ssid = "Home", bssid = "aa:bb:cc:dd:ee:ff", isCellular = false)
    private val cellular = NetworkContext(ssid = null, bssid = null, isCellular = true)
    private val unknown = NetworkContext(ssid = null, bssid = null, isCellular = false)

    @Test
    fun `opt-in only, excludes active, orders primary then position then id`() {
        val tunnels =
            listOf(
                snap(1, eligible = false, primary = true), // not opted in
                snap(2, position = 5),
                snap(3, primary = true, position = 9),
                snap(4, position = 1),
            )
        val result =
            FailoverPolicy.eligibleCandidates(
                tunnels, activeId = 4, net = wifi, referencedAsEntry = emptySet(),
                failedEndpointHosts = emptySet(), cooldownUntilElapsedMs = emptyMap(), nowElapsedMs = 0,
            )
        assertEquals(listOf(3, 2), result.map { it.id })
    }

    @Test
    fun `network bindings fail closed when current network unknown`() {
        val t = snap(1, networks = listOf("Home"))
        assertTrue(FailoverPolicy.matchesCurrentNetwork(t, wifi))
        assertTrue(!FailoverPolicy.matchesCurrentNetwork(t, unknown))
        assertTrue(!FailoverPolicy.matchesCurrentNetwork(t, cellular))
    }

    @Test
    fun `mobile-data tunnel requires cellular`() {
        val t = snap(1, mobile = true)
        assertTrue(FailoverPolicy.matchesCurrentNetwork(t, cellular))
        assertTrue(!FailoverPolicy.matchesCurrentNetwork(t, wifi))
    }

    @Test
    fun `multihop participants excluded both directions`() {
        val entry = snap(1, entry = null)
        val exit = snap(2, entry = 1)
        assertTrue(FailoverPolicy.participatesInMultihop(exit, setOf(1)))
        assertTrue(FailoverPolicy.participatesInMultihop(entry, setOf(1)))
        assertTrue(!FailoverPolicy.participatesInMultihop(snap(3), setOf(1)))
    }

    @Test
    fun `candidate sharing failed endpoint host excluded`() {
        val failed = snap(1, host = "vpn.example.com")
        val same = snap(2, host = "vpn.example.com") // same normalized host (ports stripped upstream)
        val other = snap(3, host = "other.example.com")
        val result =
            FailoverPolicy.eligibleCandidates(
                listOf(same, other), activeId = 1, net = wifi,
                referencedAsEntry = emptySet(),
                failedEndpointHosts = setOf("vpn.example.com"),
                cooldownUntilElapsedMs = emptyMap(), nowElapsedMs = 0,
            )
        assertEquals(listOf(3), result.map { it.id })
        assertTrue(failed.endpointHost != null)
    }

    @Test
    fun `cooldown filters candidate until elapsed`() {
        val tunnels = listOf(snap(2))
        val result =
            FailoverPolicy.eligibleCandidates(
                tunnels, activeId = 1, net = wifi, referencedAsEntry = emptySet(),
                failedEndpointHosts = emptySet(),
                cooldownUntilElapsedMs = mapOf(2 to 10_000L), nowElapsedMs = 5_000L,
            )
        assertTrue(result.isEmpty())
        val after =
            FailoverPolicy.eligibleCandidates(
                tunnels, activeId = 1, net = wifi, referencedAsEntry = emptySet(),
                failedEndpointHosts = emptySet(),
                cooldownUntilElapsedMs = mapOf(2 to 10_000L), nowElapsedMs = 10_000L,
            )
        assertEquals(1, after.size)
    }

    @Test
    fun `at most three candidates per decision`() {
        val tunnels = (1..6).map { snap(it, position = it) }
        val result =
            FailoverPolicy.eligibleCandidates(
                tunnels, activeId = 99, net = wifi, referencedAsEntry = emptySet(),
                failedEndpointHosts = emptySet(), cooldownUntilElapsedMs = emptyMap(), nowElapsedMs = 0,
            )
        assertEquals(FailoverPolicy.MAX_CANDIDATES_PER_DECISION, result.size)
    }
}
