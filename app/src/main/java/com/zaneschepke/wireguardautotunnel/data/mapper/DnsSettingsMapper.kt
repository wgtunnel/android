package com.zaneschepke.wireguardautotunnel.data.mapper

import com.zaneschepke.wireguardautotunnel.data.entity.DnsSettings as Entity
import com.zaneschepke.wireguardautotunnel.domain.model.DnsSettings as Domain

fun Entity.toDomain(): Domain =
    Domain(
        id = id,
        bootstrapDnsProtocol = bootstrapDnsProtocol,
        bootstrapDnsEndpoint = bootstrapDnsEndpoint,
        isGlobalTunnelConfigDnsEnabled = isGlobalTunnelConfigDnsEnabled,
        tunnelDnsMode = tunnelDnsMode,
        tunnelDnsProtocol = tunnelDnsProtocol,
        tunnelDnsEndpoint = tunnelDnsEndpoint,
        tunnelDnsResolver = tunnelDnsResolver,
        tunnelDnsServerName = tunnelDnsServerName,
        useTunnelDnsServersInSplit = useTunnelDnsServersInSplit,
        localSuffixes = localSuffixes,
        foreignDnsPolicy = foreignDnsPolicy,
        splitSuffixTarget = splitSuffixTarget,
    )

fun Domain.toEntity(): Entity =
    Entity(
        id = id,
        bootstrapDnsProtocol = bootstrapDnsProtocol,
        bootstrapDnsEndpoint = bootstrapDnsEndpoint,
        isGlobalTunnelConfigDnsEnabled = isGlobalTunnelConfigDnsEnabled,
        tunnelDnsMode = tunnelDnsMode,
        tunnelDnsProtocol = tunnelDnsProtocol,
        useTunnelDnsServersInSplit = useTunnelDnsServersInSplit,
        tunnelDnsEndpoint = tunnelDnsEndpoint,
        tunnelDnsResolver = tunnelDnsResolver,
        tunnelDnsServerName = tunnelDnsServerName,
        localSuffixes = localSuffixes,
        foreignDnsPolicy = foreignDnsPolicy,
        splitSuffixTarget = splitSuffixTarget,
    )
