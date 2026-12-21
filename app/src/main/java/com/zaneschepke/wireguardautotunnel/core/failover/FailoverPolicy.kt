package com.zaneschepke.wireguardautotunnel.core.failover

/**
 * Pure fail-over decision helpers. Operate on [TunnelSnapshot] — a redacted view of a tunnel that
 * carries NO key material — so nothing here can leak `quickConfig`. Unit-tested in FailoverPolicyTest.
 */
data class TunnelSnapshot(
    val id: Int,
    val name: String,
    val position: Int,
    val isPrimary: Boolean,
    val failoverEligible: Boolean,
    val tunnelNetworks: List<String>,
    val tunnelBSSIDs: List<String>,
    val isMobileDataTunnel: Boolean,
    val entryTunnelId: Int?,
    val endpointHost: String?,
) {
    /** Never stringify network bindings or endpoint host into logs. */
    override fun toString(): String =
        "TunnelSnapshot(id=$id, position=$position, isPrimary=$isPrimary, failoverEligible=$failoverEligible)"
}

data class NetworkContext(val ssid: String?, val bssid: String?, val isCellular: Boolean) {
    /** Never stringify SSID/BSSID — they are location identifiers and must stay out of logs. */
    override fun toString(): String =
        "NetworkContext(isCellular=$isCellular, hasSsid=${ssid != null}, hasBssid=${bssid != null})"
}

object FailoverPolicy {

    const val MAX_CANDIDATES_PER_DECISION = 3

    /**
     * Fail-closed network match: if the tunnel is bound to networks/BSSIDs and we cannot read the
     * current ones (e.g. location permission revoked), the tunnel is NOT eligible.
     */
    fun matchesCurrentNetwork(t: TunnelSnapshot, net: NetworkContext): Boolean {
        if (t.isMobileDataTunnel && !net.isCellular) return false
        val ssidRequired = t.tunnelNetworks.isNotEmpty()
        val bssidRequired = t.tunnelBSSIDs.isNotEmpty()
        if (!ssidRequired && !bssidRequired) return true
        // fail closed: configured but unreadable (e.g. location permission revoked) => ineligible
        if (ssidRequired && net.ssid == null) return false
        if (bssidRequired && net.bssid == null) return false
        // AND semantics: every configured binding must match (SSID alone is evil-twin spoofable)
        if (ssidRequired && net.ssid !in t.tunnelNetworks) return false
        if (bssidRequired && net.bssid !in t.tunnelBSSIDs) return false
        return true
    }

    fun participatesInMultihop(t: TunnelSnapshot, referencedAsEntry: Set<Int>): Boolean =
        t.entryTunnelId != null || t.id in referencedAsEntry

    /**
     * Ordered eligible candidates: opt-in only, not active, not in cooldown, not multihop, network
     * match, and not sharing an endpoint host with a just-failed tunnel (diversity).
     * Order: primary first, then position, then id (deterministic).
     */
    fun eligibleCandidates(
        tunnels: List<TunnelSnapshot>,
        activeId: Int?,
        net: NetworkContext,
        referencedAsEntry: Set<Int>,
        failedEndpointHosts: Set<String>,
        cooldownUntilElapsedMs: Map<Int, Long>,
        nowElapsedMs: Long,
    ): List<TunnelSnapshot> =
        tunnels
            .filter { it.failoverEligible }
            .filter { it.id != activeId }
            .filter { !participatesInMultihop(it, referencedAsEntry) }
            .filter { matchesCurrentNetwork(it, net) }
            .filter { (cooldownUntilElapsedMs[it.id] ?: 0L) <= nowElapsedMs }
            // endpointHost arrives pre-normalized (bare host, lowercase) from the coordinator
            .filter { t -> t.endpointHost == null || t.endpointHost !in failedEndpointHosts }
            .sortedWith(
                compareByDescending<TunnelSnapshot> { it.isPrimary }
                    .thenBy { it.position }
                    .thenBy { it.id }
            )
            .take(MAX_CANDIDATES_PER_DECISION)
}
