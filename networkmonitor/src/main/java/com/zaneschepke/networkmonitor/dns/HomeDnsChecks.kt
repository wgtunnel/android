package com.zaneschepke.networkmonitor.dns

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

data class HomeDnsTiming(
    /** Waits before trying a failed lookup again, before anything is decided */
    val retries: List<Duration> = listOf(500.milliseconds, 500.milliseconds),
    /** Waits between later checks while the network isn't home. The last one repeats. */
    val rechecks: List<Duration> = listOf(5.seconds, 15.seconds, 1.minutes, 5.minutes),
)

/**
 * Whether one network is home, going by [lookup]. An answer decides right away, while a failed
 * lookup is retried first. A network that isn't home is checked again later, as the home DNS server
 * may only have been down for a moment. Ends once the network is home.
 */
fun homeDnsChecks(
    timing: HomeDnsTiming = HomeDnsTiming(),
    lookup: suspend () -> DnsProbeResult,
): Flow<Boolean> = flow {
    var result = lookup()
    for (wait in timing.retries) {
        if (result != DnsProbeResult.ERROR && result != DnsProbeResult.TIMEOUT) break
        delay(wait)
        result = lookup()
    }
    emit(result == DnsProbeResult.MATCH)

    var checks = 0
    while (result != DnsProbeResult.MATCH) {
        delay(timing.rechecks[checks.coerceAtMost(timing.rechecks.lastIndex)])
        checks++
        result = lookup()
        if (result == DnsProbeResult.MATCH) emit(true)
    }
}
