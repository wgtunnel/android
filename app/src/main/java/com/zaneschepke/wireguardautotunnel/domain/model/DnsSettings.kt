package com.zaneschepke.wireguardautotunnel.domain.model

import com.zaneschepke.wireguardautotunnel.domain.enums.BootstrapDnsProtocol
import com.zaneschepke.wireguardautotunnel.domain.enums.ForeignDnsPolicy
import com.zaneschepke.wireguardautotunnel.domain.enums.SplitDnsSuffixTarget
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsMode
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsProtocol

data class DnsSettings(
    val id: Int = 0,
    val bootstrapDnsProtocol: BootstrapDnsProtocol = BootstrapDnsProtocol.fromValue(0),
    val bootstrapDnsEndpoint: String? = null,
    val isGlobalTunnelConfigDnsEnabled: Boolean = false,
    val tunnelDnsMode: TunnelDnsMode = TunnelDnsMode.Off,
    val tunnelDnsProtocol: TunnelDnsProtocol = TunnelDnsProtocol.Doh,
    val tunnelDnsEndpoint: String? = null,
    // Plain DNS server IPs used, through the tunnel, to resolve a DoH/DoT endpoint hostname
    val tunnelDnsResolver: String? = null,
    // The only server automatic discovery may pick. Empty accepts what the DNS servers point to
    val tunnelDnsServerName: String? = null,
    val useTunnelDnsServersInSplit: Boolean = true,
    val localSuffixes: String? = null,
    val foreignDnsPolicy: ForeignDnsPolicy = ForeignDnsPolicy.Redirect,
    val splitSuffixTarget: SplitDnsSuffixTarget = SplitDnsSuffixTarget.System,
)
