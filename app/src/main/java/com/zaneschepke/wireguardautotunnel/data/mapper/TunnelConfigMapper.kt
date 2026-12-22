package com.zaneschepke.wireguardautotunnel.data.mapper

import com.wgtunnel.backend.autotunnel.FailoverTiming
import com.wgtunnel.backend.autotunnel.UnreachableAction
import com.zaneschepke.wireguardautotunnel.data.entity.TunnelConfig as Entity
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig as Domain

fun Entity.toDomain(): Domain =
    Domain(
        id = id,
        name = name,
        tunnelNetworks = tunnelNetworks,
        isMobileDataTunnel = isMobileDataTunnel,
        isPrimaryTunnel = isPrimaryTunnel,
        quickConfig = quickConfig,
        isEthernetTunnel = isEthernetTunnel,
        isIpv6Preferred = isIpv6Preferred,
        position = position,
        autoTunnelApps = autoTunnelApps,
        isMetered = isMetered,
        ipv6RestoreEnabled = ipv6RestoreEnabled,
        tunnelBSSIDs = tunnelBSSIDs,
        isDDNSTunnel = isDDNSTunnel,
        groupId = groupId,
        entryTunnelId = entryTunnelId,
        onUnreachable =
            UnreachableAction.entries.getOrElse(onUnreachable) { UnreachableAction.KeepRetrying },
        failoverTiming =
            FailoverTiming.entries.getOrElse(failoverTiming) { FailoverTiming.AfterRecovery },
        fallbackTunnelIds = fallbackTunnelIds.split(',').mapNotNull { it.trim().toIntOrNull() },
        fallbackGroupId = fallbackGroupId,
    )

fun Domain.toEntity(): Entity =
    Entity(
        id = id,
        name = name,
        tunnelNetworks = tunnelNetworks,
        isMobileDataTunnel = isMobileDataTunnel,
        isPrimaryTunnel = isPrimaryTunnel,
        quickConfig = quickConfig,
        isEthernetTunnel = isEthernetTunnel,
        isIpv6Preferred = isIpv6Preferred,
        position = position,
        autoTunnelApps = autoTunnelApps,
        isMetered = isMetered,
        ipv6RestoreEnabled = ipv6RestoreEnabled,
        tunnelBSSIDs = tunnelBSSIDs,
        isDDNSTunnel = isDDNSTunnel,
        groupId = groupId,
        entryTunnelId = entryTunnelId,
        onUnreachable = onUnreachable.ordinal,
        failoverTiming = failoverTiming.ordinal,
        fallbackTunnelIds = fallbackTunnelIds.joinToString(","),
        fallbackGroupId = fallbackGroupId,
    )
