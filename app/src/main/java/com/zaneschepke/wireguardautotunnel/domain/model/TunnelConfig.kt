package com.zaneschepke.wireguardautotunnel.domain.model

import com.wgtunnel.backend.Tunnel
import com.wgtunnel.backend.autotunnel.FailoverTiming
import com.wgtunnel.backend.autotunnel.UnreachableAction
import com.wgtunnel.parser.Config
import com.wgtunnel.parser.InterfaceSection
import com.wgtunnel.parser.PeerSection
import com.wgtunnel.parser.crypto.Key
import com.zaneschepke.wireguardautotunnel.data.entity.TunnelConfig.Companion.GLOBAL_CONFIG_NAME
import com.zaneschepke.wireguardautotunnel.ui.state.TunnelSummary
import com.zaneschepke.wireguardautotunnel.util.extensions.defaultName

data class TunnelConfig(
    val id: Int = 0,
    val name: String,
    val tunnelNetworks: List<String> = emptyList(),
    val isMobileDataTunnel: Boolean = false,
    val isPrimaryTunnel: Boolean = false,
    val quickConfig: String = "",
    val isEthernetTunnel: Boolean = false,
    val isIpv6Preferred: Boolean = false,
    val position: Int = 0,
    val autoTunnelApps: List<String> = listOf(),
    val isMetered: Boolean = false,
    val ipv6RestoreEnabled: Boolean = false,
    val tunnelBSSIDs: List<String> = emptyList(),
    val isDDNSTunnel: Boolean = false,
    val groupId: Int? = null,
    val entryTunnelId: Int? = null,
    val onUnreachable: UnreachableAction = UnreachableAction.KeepRetrying,
    val failoverTiming: FailoverTiming = FailoverTiming.AfterRecovery,
    val fallbackTunnelIds: List<Int> = emptyList(),
    val fallbackGroupId: Int? = null,
) {

    fun resolveFallbacks(tunnels: List<TunnelConfig>): List<TunnelConfig> {
        val others = tunnels.filter { it.id != id && !it.isGlobalConfig }
        return if (fallbackGroupId != null) {
            others.filter { it.groupId == fallbackGroupId }.sortedBy { it.position }
        } else {
            fallbackTunnelIds.mapNotNull { fallback -> others.firstOrNull { it.id == fallback } }
        }
    }

    fun toSummary() = TunnelSummary(id = id, name = name)

    /**
     * The config text for an export. DisallowedIPs is a WG Tunnel key, so a config that uses it is
     * written in the form other WireGuard apps can read, which WG Tunnel restores on import.
     */
    fun exportQuickConfig(): String {
        val config = runCatching { getConfig() }.getOrNull() ?: return quickConfig
        if (config.peers.none { !it.disallowedIPs.isNullOrBlank() }) return quickConfig
        return config.asCompatibleQuickString()
    }

    fun getConfig(): Config {
        return Config.parseQuickString(quickConfig)
    }

    val isGlobalConfig: Boolean
        get() = name == GLOBAL_CONFIG_NAME

    fun toBackendTunnel(
        monitoringSettings: MonitoringSettings,
        scriptsEnabled: Boolean,
        generalSettings: GeneralSettings,
        entry: TunnelConfig? = null,
    ): Tunnel = BackendTunnel(this, generalSettings, monitoringSettings, scriptsEnabled, entry)

    fun backendIpStrategy(): Tunnel.IpStrategy =
        if (isIpv6Preferred) Tunnel.IpStrategy.PreferIpv6(recoveryEnabled = ipv6RestoreEnabled)
        else Tunnel.IpStrategy.Ipv4Only

    private class BackendTunnel(
        private val config: TunnelConfig,
        private val generalSettings: GeneralSettings,
        private val monitoringSettings: MonitoringSettings,
        override val scriptsEnabled: Boolean,
        // The multihop entry tunnel, whose own setting picks its endpoint family
        private val entry: TunnelConfig?,
    ) : Tunnel {

        override val id: Int
            get() = config.id

        override val name: String
            get() = config.name

        override val isMetered: Boolean
            get() = config.isMetered

        override val strictSplitTunnel: Boolean
            get() = generalSettings.strictSplitTunnelEnabled

        override val ipStrategy: Tunnel.IpStrategy
            get() = config.backendIpStrategy()

        override val entryIpStrategy: Tunnel.IpStrategy
            get() = entry?.backendIpStrategy() ?: ipStrategy

        override val entryDynamicDnsRecovery: Boolean
            get() = entry?.isDDNSTunnel == true

        override val features: Set<Tunnel.Feature>
            get() = buildSet {
                if (monitoringSettings.tunnelStatisticsEnabled) {
                    add(
                        Tunnel.Feature.ActiveConfigMonitor(
                            monitoringSettings.tunnelStatisticsPollInterval,
                        ),
                    )
                }
                add(
                    Tunnel.Feature.Recovery(
                        seamlessRecovery = monitoringSettings.seamlessRecoveryEnabled,
                        dynamicDnsRecovery = config.isDDNSTunnel,
                        ipv4Fallback = config.isIpv6Preferred,
                        ipv6Recovery = config.ipv6RestoreEnabled,
                        bounceDelaySeconds = monitoringSettings.seamlessRecoveryBounceDelaySec,
                    ),
                )
            }

        override fun updateState(state: Tunnel.State) = Unit
    }

    companion object {
        const val MAX_FALLBACKS = 3

        fun fromConfig(config: Config, nameIfMissing: String? = null): TunnelConfig {
            return TunnelConfig(
                name = config.name ?: nameIfMissing ?: config.defaultName(),
                quickConfig = config.asQuickString(),
            )
        }

        fun generateDefaultGlobalConfig(): TunnelConfig {
            val privateKey: String = Key.generatePrivateKey().toBase64()
            val publicKey: String = Key.generatePrivateKey().toBase64()
            val config =
                Config(
                    `interface` =
                        InterfaceSection(address = "10.0.0.2/32", privateKey = privateKey),
                    peers =
                        listOf(
                            PeerSection(
                                publicKey = publicKey,
                                endpoint = "server.example.com:51820",
                                allowedIPs = "0.0.0.0/0",
                            ),
                        ),
                )
            return TunnelConfig(name = GLOBAL_CONFIG_NAME, quickConfig = config.asQuickString())
        }
    }
}
