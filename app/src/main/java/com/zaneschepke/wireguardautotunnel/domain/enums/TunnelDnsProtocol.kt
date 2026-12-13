package com.zaneschepke.wireguardautotunnel.domain.enums

import android.content.Context
import com.wgtunnel.backend.model.dns.DnsEndpointProtocol
import com.zaneschepke.wireguardautotunnel.R

enum class TunnelDnsProtocol(val value: Int) {
    Doh(0),
    Dot(1),
    Plain(2),
    // The encrypted server the tunnel's DNS servers designate (DDR, RFC 9462)
    Auto(3);

    fun asString(context: Context): String {
        return when (this) {
            Doh -> context.getString(R.string.doh)
            Dot -> context.getString(R.string.dot)
            Plain -> context.getString(R.string.plain_dns)
            Auto -> context.getString(R.string.auto_dns)
        }
    }

    fun asDescription(context: Context): String {
        return when (this) {
            Doh -> context.getString(R.string.doh_desc)
            Dot -> context.getString(R.string.dot_desc)
            Plain -> context.getString(R.string.plain_dns_desc)
            Auto -> context.getString(R.string.auto_dns_desc)
        }
    }

    fun toCore(): DnsEndpointProtocol =
        when (this) {
            Doh -> DnsEndpointProtocol.DOH
            Dot -> DnsEndpointProtocol.DOT
            Plain -> DnsEndpointProtocol.UDP
            // No endpoint is entered, there is nothing to validate
            Auto -> DnsEndpointProtocol.SYSTEM
        }

    companion object {
        fun fromValue(value: Int): TunnelDnsProtocol = entries.find { it.value == value } ?: Doh
    }
}
