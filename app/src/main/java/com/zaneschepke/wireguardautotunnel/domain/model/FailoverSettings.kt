package com.zaneschepke.wireguardautotunnel.domain.model

/**
 * Global fail-over settings. All thresholds are clamped on read via [clamp].
 *
 * [recentFailovers] is a comma-separated list of wall-clock ms of recent fail-overs, used for the
 * sliding-window budget. [lastFailoverElapsedMs] + [bootId] anchor the monotonic min-interval
 * across process restarts; wall clock covers reboots.
 */
data class FailoverSettings(
    val id: Int = 0,
    val enabled: Boolean = false,
    val failureThresholdSec: Int = 180,
    val recoveryAttemptsThreshold: Int = 8,
    val minFailoverIntervalSec: Int = 300,
    val perTunnelCooldownSec: Int = 1800,
    val maxFailoversPerWindow: Int = 3,
    val windowSec: Int = 21600,
    val lastFailoverWallMs: Long = 0L,
    val lastFailoverElapsedMs: Long = 0L,
    val bootId: String = "",
    val recentFailovers: List<Long> = emptyList(),
) {
    fun clamp(): FailoverSettings =
        copy(
            failureThresholdSec = failureThresholdSec.coerceIn(30, 3600),
            recoveryAttemptsThreshold = recoveryAttemptsThreshold.coerceIn(1, 64),
            minFailoverIntervalSec = minFailoverIntervalSec.coerceIn(60, 86400),
            perTunnelCooldownSec = perTunnelCooldownSec.coerceIn(300, 86400),
            maxFailoversPerWindow = maxFailoversPerWindow.coerceIn(1, 10),
            windowSec = windowSec.coerceIn(600, 604800),
        )
}
