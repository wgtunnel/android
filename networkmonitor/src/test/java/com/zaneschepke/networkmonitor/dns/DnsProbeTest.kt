package com.zaneschepke.networkmonitor.dns

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DnsProbeTest {

    private val home = ip("192.168.1.10")

    private fun ip(value: String): InetAddress = requireNotNull(parseIpLiteral(value))

    @Test
    fun expectedAddressMatches() {
        assertEquals(DnsProbeResult.MATCH, evaluateDnsAnswer(listOf(ip("10.0.0.1"), home), home))
    }

    @Test
    fun captivePortalAnswerIsNotHome() {
        assertEquals(DnsProbeResult.MISMATCH, evaluateDnsAnswer(listOf(ip("10.0.0.1")), home))
    }

    @Test
    fun emptyAnswerIsNotHome() {
        assertEquals(DnsProbeResult.MISMATCH, evaluateDnsAnswer(emptyList(), home))
    }

    @Test
    fun ipv6SpellingDoesNotMatter() {
        assertEquals(
            DnsProbeResult.MATCH,
            evaluateDnsAnswer(listOf(ip("fd00:0:0:0:0:0:0:1")), ip("FD00::1")),
        )
    }

    @Test
    fun onlyIpLiteralsParse() {
        assertNotNull(parseIpLiteral(" 192.168.1.10 "))
        listOf("", "example.com", "192.168.1", "192.168.1.256", "dead.beef", ":::").forEach {
            assertNull(it, parseIpLiteral(it))
        }
    }
}
