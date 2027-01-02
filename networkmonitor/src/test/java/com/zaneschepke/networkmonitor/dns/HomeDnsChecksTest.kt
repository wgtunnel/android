package com.zaneschepke.networkmonitor.dns

import com.zaneschepke.networkmonitor.dns.DnsProbeResult.ERROR
import com.zaneschepke.networkmonitor.dns.DnsProbeResult.MATCH
import com.zaneschepke.networkmonitor.dns.DnsProbeResult.MISMATCH
import com.zaneschepke.networkmonitor.dns.DnsProbeResult.TIMEOUT
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeDnsChecksTest {

    private val timing =
        HomeDnsTiming(
            retries = listOf(1.milliseconds, 1.milliseconds),
            rechecks = listOf(1.milliseconds),
        )
    private var lookups = 0

    private fun checks(vararg results: DnsProbeResult) =
        homeDnsChecks(timing) { results[lookups++] }

    @Test
    fun matchIsHomeAfterOneLookup() = runBlocking {
        assertEquals(listOf(true), checks(MATCH).toList())
        assertEquals(1, lookups)
    }

    @Test
    fun failedLookupAtHomeDoesNotCountAsAway() = runBlocking {
        assertEquals(listOf(true), checks(ERROR, TIMEOUT, MATCH).toList())
    }

    @Test
    fun wrongAnswerIsAwayWithoutRetrying() = runBlocking {
        assertEquals(false, checks(MISMATCH).first())
        assertEquals(1, lookups)
    }

    @Test
    fun repeatedFailuresAreAway() = runBlocking {
        assertEquals(false, checks(ERROR, ERROR, ERROR).first())
        assertEquals(3, lookups)
    }

    @Test
    fun homeIsFoundOnceItsDnsServerIsBack() = runBlocking {
        assertEquals(
            listOf(false, true),
            checks(ERROR, ERROR, ERROR, ERROR, MISMATCH, MATCH).toList(),
        )
    }
}
