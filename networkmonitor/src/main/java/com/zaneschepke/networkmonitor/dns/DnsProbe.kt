package com.zaneschepke.networkmonitor.dns

import android.net.DnsResolver
import android.net.Network
import android.os.Build
import android.os.CancellationSignal
import android.system.ErrnoException
import androidx.annotation.RequiresApi
import co.touchlab.kermit.Logger
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.Executor
import kotlin.concurrent.thread
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

private val log = Logger.withTag("DnsProbe")

enum class DnsProbeResult {
    /** The name resolved to the expected address */
    MATCH,
    /** The DNS server answered, but not with the expected address */
    MISMATCH,
    /** The lookup failed, so nothing is known about the DNS server */
    ERROR,
    TIMEOUT,
}

/**
 * Looks up a name only the home DNS server answers, to tell the home network apart without reading
 * its SSID.
 */
class DnsProbe {

    private val directExecutor = Executor { it.run() }

    /**
     * Looks up [hostname] with the DNS servers of [network], even while our own VPN is up. Passing
     * the underlying network is what keeps a home DNS server reached through the tunnel from
     * looking like the home network.
     */
    suspend fun probe(
        network: Network,
        hostname: String,
        expected: InetAddress,
        timeout: Duration = 2.seconds,
    ): DnsProbeResult {
        val lookup =
            withTimeoutOrNull(timeout) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    query(network, hostname, expected)
                } else {
                    queryLegacy(network, hostname)
                }
            } ?: return DnsProbeResult.TIMEOUT
        return lookup.fold(
            onSuccess = { evaluateDnsAnswer(it, expected) },
            onFailure = {
                // Android's error code only, never the name
                log.i { "Lookup failed: ${describe(it)}" }
                DnsProbeResult.ERROR
            },
        )
    }

    private fun describe(error: Throwable): String {
        val code =
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && error is DnsResolver.DnsException
            ) {
                " code=${error.code}"
            } else ""
        val cause = (error.cause as? ErrnoException)?.let { " errno=${it.errno}" }.orEmpty()
        return "${error::class.simpleName}$code$cause"
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun query(
        network: Network,
        hostname: String,
        expected: InetAddress,
    ): Result<List<InetAddress>> = suspendCancellableCoroutine { continuation ->
        val signal = CancellationSignal()
        continuation.invokeOnCancellation { signal.cancel() }
        try {
            DnsResolver.getInstance()
                .query(
                    network,
                    hostname,
                    if (expected is Inet6Address) DnsResolver.TYPE_AAAA else DnsResolver.TYPE_A,
                    // A cached answer says nothing about the DNS server being there now
                    DnsResolver.FLAG_NO_CACHE_LOOKUP,
                    directExecutor,
                    signal,
                    object : DnsResolver.Callback<List<InetAddress>> {
                        override fun onAnswer(answer: List<InetAddress>, rcode: Int) {
                            if (continuation.isActive) continuation.resume(Result.success(answer))
                        }

                        override fun onError(error: DnsResolver.DnsException) {
                            if (continuation.isActive) continuation.resume(Result.failure(error))
                        }
                    },
                )
        } catch (e: RuntimeException) {
            if (continuation.isActive) continuation.resume(Result.failure(e))
        }
    }

    // The lookup blocks and can't be interrupted, so it gets a thread a timeout can leave behind
    private suspend fun queryLegacy(
        network: Network,
        hostname: String,
    ): Result<List<InetAddress>> = suspendCancellableCoroutine { continuation ->
        thread(name = "dns-probe", isDaemon = true) {
            val result = runCatching {
                network.getAllByName(hostname).toList()
            }
            if (continuation.isActive) continuation.resume(result)
        }
    }
}

// Captive portals answer every name, so an answer only counts when it is the expected address
internal fun evaluateDnsAnswer(answer: List<InetAddress>, expected: InetAddress): DnsProbeResult =
    if (expected in answer) DnsProbeResult.MATCH else DnsProbeResult.MISMATCH

private val IPV4_LITERAL = Regex("""(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})""")
private val IPV6_LITERAL = Regex("""[0-9a-fA-F:.]*:[0-9a-fA-F:.]*""")

/** Parses an IP address, or null for anything else. Never does a DNS lookup. */
fun parseIpLiteral(value: String): InetAddress? {
    val trimmed = value.trim()
    val isIpv4 =
        IPV4_LITERAL.matchEntire(trimmed)?.groupValues?.drop(1)?.all { it.toInt() <= 255 } == true
    if (!isIpv4 && !IPV6_LITERAL.matches(trimmed)) return null
    return runCatching { InetAddress.getByName(trimmed) }.getOrNull()
}
