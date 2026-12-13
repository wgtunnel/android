package com.zaneschepke.wireguardautotunnel.util.extensions

import com.wgtunnel.backend.exception.BackendException
import com.wgtunnel.backend.model.dns.DnsSplitMode
import com.wgtunnel.backend.model.dns.DnsValidator
import com.wgtunnel.backend.model.dns.TunnelDnsConfig
import com.wgtunnel.backend.util.DnsHostUtils
import com.wgtunnel.backend.util.parseDnsServersOnly
import com.wgtunnel.backend.util.searchDomainSuffixes
import com.wgtunnel.parser.Config
import com.wgtunnel.parser.ConfigParseException
import com.wgtunnel.parser.InterfaceSection
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsMode
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsProtocol
import com.zaneschepke.wireguardautotunnel.domain.model.DnsSettings
import com.zaneschepke.wireguardautotunnel.util.NumberUtils
import com.zaneschepke.wireguardautotunnel.util.StringValue
import java.net.URI

fun ConfigParseException.asStringValue(): StringValue {
    return StringValue.StringResource(
        R.string.config_error_template,
        this.errorType.name,
        this.field,
    )
}

fun Config.defaultName(): String {
    return this.peers[0].host ?: NumberUtils.generateRandomTunnelName()
}

fun InterfaceSection.isAmneziaEnabled(): Boolean {
    return listOfNotNull(
            jC?.toString(),
            jMin?.toString(),
            jMax?.toString(),
            s1?.toString(),
            s2?.toString(),
            s3?.toString(),
            s4?.toString(),
            h1,
            h2,
            h3,
            h4,
            i1,
            i2,
            i3,
            i4,
            i5,
            headerProtectionKey,
            contentPaddingAddition,
            rekeyAfterTime,
            rekeyTimeout,
            rejectAfterTime,
            keepaliveTimeout,
            maxHandshakeAttempts,
        )
        .any { it.isNotBlank() }
}

fun DnsSettings.toTunnelDnsConfigOrNull(config: Config): TunnelDnsConfig? {
    fun getHost(endpoint: String): String =
        TunnelDnsConfig.splitHostPort(
                endpoint.removePrefix("https://").removePrefix("http://").substringBefore("/"),
            )
            ?.first
            ?: runCatching { URI(endpoint).host }.getOrNull()
            ?: endpoint.substringBefore(':')

    // The tunnel's DNS servers, asked for the encrypted server they designate
    fun designatingResolvers(): List<String> =
        config
            .parseDnsServersOnly()
            .filter { DnsHostUtils.isIpAddress(it) }
            .map { DnsHostUtils.ensurePort53(it) }
            .ifEmpty {
                throw BackendException.ConfigMissingDNS(
                    "Automatic DNS requires DNS servers in the tunnel config",
                )
            }

    // When set, discovery accepts only this server and never falls back to plain DNS
    fun expectedServerName(): String? = tunnelDnsServerName?.trim()?.ifEmpty { null }

    fun splitUpstream(): Triple<String, String?, List<String>> {
        return if (tunnelDnsProtocol == TunnelDnsProtocol.Auto) {
            Triple("ddr", expectedServerName(), designatingResolvers())
        } else if (tunnelDnsProtocol == TunnelDnsProtocol.Plain && useTunnelDnsServersInSplit) {
            val endpoints = config.parseDnsServersOnly().map { DnsHostUtils.ensurePort53(it) }
            if (endpoints.isEmpty()) {
                throw BackendException.ConfigMissingDNS(
                    "Split with tunnel DNS requires DNS servers in the tunnel config",
                )
            }
            Triple("plain", null, endpoints)
        } else {
            val endpoint =
                tunnelDnsEndpoint
                    ?: throw BackendException.ConfigMissingDNS(
                        "Endpoint missing for split DNS mode",
                    )
            when (tunnelDnsProtocol) {
                TunnelDnsProtocol.Doh -> Triple("doh", getHost(endpoint), listOf(endpoint))
                TunnelDnsProtocol.Dot -> Triple("dot", getHost(endpoint), listOf(endpoint))
                TunnelDnsProtocol.Plain ->
                    Triple("plain", null, listOf(DnsHostUtils.ensurePort53(endpoint)))
                TunnelDnsProtocol.Auto ->
                    Triple("ddr", expectedServerName(), designatingResolvers())
            }
        }
    }

    // The endpoint hostname is resolved inside the tunnel: by the servers entered in settings,
    // or else by the tunnel's own DNS servers. With neither, bootstrap DNS resolves it.
    fun upstreamResolver(): List<String> =
        when (tunnelDnsProtocol) {
            TunnelDnsProtocol.Doh,
            TunnelDnsProtocol.Dot ->
                DnsValidator.parseUpstreamResolvers(tunnelDnsResolver).ifEmpty {
                    // DNS lines may also carry search domains, only servers are usable here
                    config.parseDnsServersOnly().filter { DnsHostUtils.isIpAddress(it) }
                }
            TunnelDnsProtocol.Plain,
            TunnelDnsProtocol.Auto -> emptyList()
        }

    fun parseSuffixes(): List<String> =
        localSuffixes?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

    return when (tunnelDnsMode) {
        TunnelDnsMode.Off -> null
        TunnelDnsMode.AllLocal ->
            TunnelDnsConfig(
                defaultTransport = "local",
                foreignDnsPolicy = foreignDnsPolicy.toCore(),
            )

        TunnelDnsMode.Encrypted if tunnelDnsProtocol == TunnelDnsProtocol.Auto ->
            TunnelDnsConfig(
                defaultTransport = "ddr",
                upstream = designatingResolvers(),
                serverName = expectedServerName(),
                foreignDnsPolicy = foreignDnsPolicy.toCore(),
            )

        TunnelDnsMode.Encrypted -> {
            val endpoint =
                tunnelDnsEndpoint
                    ?: throw BackendException.ConfigMissingDNS(
                        "No upstream endpoint configured for encrypted DNS mode",
                    )
            val (transport, host) =
                when (tunnelDnsProtocol) {
                    TunnelDnsProtocol.Doh -> "doh" to getHost(endpoint)
                    TunnelDnsProtocol.Dot -> "dot" to getHost(endpoint)
                    TunnelDnsProtocol.Plain,
                    TunnelDnsProtocol.Auto ->
                        throw BackendException.ConfigMissingDNS(
                            "Plain is invalid for encrypted mode",
                        )
                }
            TunnelDnsConfig(
                defaultTransport = transport,
                upstream = listOf(endpoint),
                serverName = host,
                foreignDnsPolicy = foreignDnsPolicy.toCore(),
                upstreamResolver = upstreamResolver(),
            )
        }

        TunnelDnsMode.Split -> {
            val (transport, host, endpoints) = splitUpstream()
            val splitMode = splitSuffixTarget.toCore()
            // Names under the tunnel's search domains belong to the far network, so they go to
            // its DNS servers when the suffixes are routed there.
            val usesTunnelServers =
                tunnelDnsProtocol == TunnelDnsProtocol.Plain && useTunnelDnsServersInSplit
            val suffixes =
                if (usesTunnelServers && splitMode == DnsSplitMode.TUNNEL) {
                    (parseSuffixes() + config.searchDomainSuffixes()).distinctBy {
                        it.lowercase().trim('.')
                    }
                } else {
                    parseSuffixes()
                }
            TunnelDnsConfig(
                defaultTransport = transport,
                localSuffixes = suffixes,
                upstream = endpoints,
                serverName = host,
                foreignDnsPolicy = foreignDnsPolicy.toCore(),
                splitMode = splitMode,
                upstreamResolver = if (host != null) upstreamResolver() else emptyList(),
            )
        }
    }
}
