package com.zaneschepke.wireguardautotunnel.data.mapper

import com.zaneschepke.wireguardautotunnel.data.entity.FailoverSettings as Entity
import com.zaneschepke.wireguardautotunnel.domain.model.FailoverSettings as Domain

fun Entity.toDomain(): Domain =
    Domain(
        id = id,
        enabled = enabled,
        failureThresholdSec = failureThresholdSec,
        recoveryAttemptsThreshold = recoveryAttemptsThreshold,
        minFailoverIntervalSec = minFailoverIntervalSec,
        perTunnelCooldownSec = perTunnelCooldownSec,
        maxFailoversPerWindow = maxFailoversPerWindow,
        windowSec = windowSec,
        lastFailoverWallMs = lastFailoverWallMs,
        lastFailoverElapsedMs = lastFailoverElapsedMs,
        bootId = bootId,
        recentFailovers =
            recentFailovers.split(',').mapNotNull { it.trim().toLongOrNull() },
    )

fun Domain.toEntity(): Entity =
    Entity(
        id = id,
        enabled = enabled,
        failureThresholdSec = failureThresholdSec,
        recoveryAttemptsThreshold = recoveryAttemptsThreshold,
        minFailoverIntervalSec = minFailoverIntervalSec,
        perTunnelCooldownSec = perTunnelCooldownSec,
        maxFailoversPerWindow = maxFailoversPerWindow,
        windowSec = windowSec,
        lastFailoverWallMs = lastFailoverWallMs,
        lastFailoverElapsedMs = lastFailoverElapsedMs,
        bootId = bootId,
        recentFailovers = recentFailovers.joinToString(","),
    )
