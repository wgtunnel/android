package com.zaneschepke.wireguardautotunnel.util.extensions

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallSplit
import androidx.compose.material.icons.automirrored.outlined.Forward
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.Https
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NoEncryption
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.wgtunnel.backend.model.BackendMode
import com.wgtunnel.backend.model.dns.DnsValidationError
import com.wgtunnel.backend.model.dns.TunnelDnsStatus
import com.wgtunnel.backend.state.ActiveTunnel
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.domain.enums.BootstrapDnsProtocol
import com.zaneschepke.wireguardautotunnel.domain.enums.SplitDnsSuffixTarget
import com.zaneschepke.wireguardautotunnel.domain.enums.StatisticRefresh
import com.zaneschepke.wireguardautotunnel.domain.enums.TransitDnsPolicy
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsMode
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelDnsProtocol
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelGroup
import com.zaneschepke.wireguardautotunnel.domain.state.WifiDetectionIssue
import com.zaneschepke.wireguardautotunnel.ui.state.DisplayTunnelState
import com.zaneschepke.wireguardautotunnel.util.FileUtils
import java.time.Instant
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

fun WifiDetectionMethod.asTitleString(context: Context): String {
    return when (this) {
        WifiDetectionMethod.DEFAULT -> context.getString(R.string._default)
        WifiDetectionMethod.LEGACY -> context.getString(R.string.legacy)
        WifiDetectionMethod.ROOT -> context.getString(R.string.root)
        WifiDetectionMethod.SHIZUKU -> context.getString(R.string.shizuku)
    }
}

fun WifiDetectionMethod.to(): AndroidNetworkMonitor.WifiDetectionMethod {
    return when (this) {
        WifiDetectionMethod.DEFAULT -> AndroidNetworkMonitor.WifiDetectionMethod.DEFAULT
        WifiDetectionMethod.LEGACY -> AndroidNetworkMonitor.WifiDetectionMethod.LEGACY
        WifiDetectionMethod.ROOT -> AndroidNetworkMonitor.WifiDetectionMethod.ROOT
        WifiDetectionMethod.SHIZUKU -> AndroidNetworkMonitor.WifiDetectionMethod.SHIZUKU
    }
}

fun WifiDetectionMethod.asDescriptionString(context: Context): String? {
    return when (this) {
        WifiDetectionMethod.LEGACY -> context.getString(R.string.legacy_api_description)
        WifiDetectionMethod.ROOT -> context.getString(R.string.use_root_shell_for_wifi)
        WifiDetectionMethod.SHIZUKU -> context.getString(R.string.use_shell_via_shizuku)
        WifiDetectionMethod.DEFAULT -> context.getString(R.string.use_android_recommended)
    }
}

fun TunnelMode.asTitleString(context: Context): String {
    return when (this) {
        TunnelMode.VPN -> asString(context)
        TunnelMode.PROXY -> asString(context)
    }
}

fun TunnelMode.asString(context: Context): String {
    return when (this) {
        TunnelMode.VPN -> context.getString(R.string.vpn)
        TunnelMode.PROXY -> context.getString(R.string.local_proxy)
    }
}

@Composable
fun TunnelMode.asIcon(): ImageVector {
    return when (this) {
        TunnelMode.VPN -> Icons.Outlined.VpnKey
        TunnelMode.PROXY -> ImageVector.vectorResource(R.drawable.proxy)
    }
}

@Composable
fun TunnelDnsMode.asIcon(): ImageVector {
    return when (this) {
        TunnelDnsMode.Off -> Icons.Outlined.NoEncryption
        TunnelDnsMode.Encrypted -> Icons.Outlined.EnhancedEncryption
        TunnelDnsMode.Split -> Icons.AutoMirrored.Outlined.CallSplit
        TunnelDnsMode.AllLocal -> Icons.Outlined.Wifi
    }
}

fun BootstrapDnsProtocol.asIcon(): ImageVector {
    return when (this) {
        BootstrapDnsProtocol.SYSTEM -> Icons.Outlined.PhoneAndroid
        BootstrapDnsProtocol.DOH -> Icons.Outlined.Https
        BootstrapDnsProtocol.DOT -> Icons.Outlined.EnhancedEncryption
        BootstrapDnsProtocol.UDP -> Icons.Outlined.NoEncryption
    }
}

fun TunnelDnsProtocol.asIcon(): ImageVector {
    return when (this) {
        TunnelDnsProtocol.Doh -> Icons.Outlined.Https
        TunnelDnsProtocol.Dot -> Icons.Outlined.EnhancedEncryption
        TunnelDnsProtocol.Plain -> Icons.Outlined.NoEncryption
        TunnelDnsProtocol.Auto -> Icons.Outlined.AutoMode
    }
}

fun TransitDnsPolicy.asIcon(): ImageVector {
    return when (this) {
        TransitDnsPolicy.Redirect -> Icons.AutoMirrored.Outlined.Forward
        TransitDnsPolicy.Block -> Icons.Outlined.Block
        TransitDnsPolicy.Allow -> Icons.Outlined.LockOpen
    }
}

fun SplitDnsSuffixTarget.asIcon(): ImageVector {
    return when (this) {
        SplitDnsSuffixTarget.System -> Icons.Outlined.PhoneAndroid
        SplitDnsSuffixTarget.Tunnel -> Icons.Outlined.VpnKey
    }
}

fun StatisticRefresh.asIcon(): ImageVector {
    return when (this) {
        StatisticRefresh.LIVE -> Icons.Outlined.Bolt
        StatisticRefresh.BALANCED -> Icons.Outlined.Balance
        StatisticRefresh.BATTERY_SAVER -> Icons.Outlined.BatterySaver
    }
}

// Building a MeasureFormat loads plural rules and number formats, which is too costly for fast
// stats ticks. Immutable and thread-safe, so one per locale is reused.
private val measureFormats = ConcurrentHashMap<Locale, MeasureFormat>()

private fun shortMeasureFormat(locale: Locale): MeasureFormat =
    measureFormats.getOrPut(locale) {
        MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT)
    }

fun Duration.localized(locale: Locale = Locale.getDefault()): String {
    require(this >= Duration.ZERO) { "Duration cannot be negative" }

    if (this < 1.seconds) {
        return shortMeasureFormat(locale).format(Measure(0, MeasureUnit.SECOND))
    }

    val measures = buildList {
        if (inWholeDays > 0) add(Measure(inWholeDays, MeasureUnit.DAY))
        if (inWholeHours % 24 > 0) add(Measure(inWholeHours % 24, MeasureUnit.HOUR))
        if (inWholeMinutes % 60 > 0) add(Measure(inWholeMinutes % 60, MeasureUnit.MINUTE))
        if (inWholeSeconds % 60 > 0) add(Measure(inWholeSeconds % 60, MeasureUnit.SECOND))
    }

    return shortMeasureFormat(locale).formatMeasures(*measures.toTypedArray())
}

fun Long?.toAgoDisplay(currentTimeMillis: Long = System.currentTimeMillis()): String? {
    val timestamp = this ?: return null
    if (timestamp <= 0L) return null

    val nowSeconds = currentTimeMillis / 1000
    val secondsAgo = (nowSeconds - timestamp).coerceAtLeast(0L)

    return secondsAgo.seconds.localized()
}

fun Long.toUptimeDisplay(currentTimeMillis: Long = System.currentTimeMillis()): String {
    val elapsedMillis = (currentTimeMillis - this).coerceAtLeast(0L)
    return elapsedMillis.milliseconds.localized()
}

@StringRes
fun DnsValidationError.labelRes(): Int {
    return when (this) {
        DnsValidationError.Empty -> R.string.dns_error_empty
        DnsValidationError.InvalidUrl -> R.string.dns_error_invalid_url
        DnsValidationError.InvalidScheme -> R.string.dns_error_invalid_scheme
        DnsValidationError.InvalidHost -> R.string.dns_error_invalid_host
        DnsValidationError.InvalidPort -> R.string.dns_error_invalid_port
        DnsValidationError.InvalidIpOrHost -> R.string.dns_error_invalid_ip_or_host
        DnsValidationError.InvalidIp -> R.string.dns_error_invalid_ip
    }
}

fun ActiveTunnel.statusText(context: Context): String {
    return context.getString(
        R.string.status_template,
        DisplayTunnelState.from(this).asLocalizedString(context),
    )
}

/** A byte total, followed by the current speed once it's known, like "1.2 GB · 5.0 MB/s". */
fun Context.transferText(bytes: Long, bytesPerSecond: Long?): String {
    val total = Formatter.formatFileSize(this, bytes)
    bytesPerSecond ?: return total
    val speed = getString(R.string.speed_per_second, Formatter.formatFileSize(this, bytesPerSecond))
    return getString(R.string.transfer_with_speed, total, speed)
}

fun ActiveTunnel.uptimeText(context: Context, now: Long): String? {

    val startedAt = uptime ?: return null

    val uptimeDisplay = startedAt.toUptimeDisplay(now)

    return context.getString(R.string.uptime_template, uptimeDisplay)
}

// What the tunnel DNS is using: the server, how it is protected, and a warning when queries
// stop getting answers.
fun ActiveTunnel.dnsStatusTexts(context: Context): List<String> {
    val status = dnsStatus ?: return emptyList()
    val protocol =
        when (status.protocol) {
            "doh" -> context.getString(R.string.dns_status_doh)
            "dot" -> context.getString(R.string.dns_status_dot)
            "plain" -> context.getString(R.string.dns_status_plain)
            "system" -> context.getString(R.string.dns_status_system)
            else -> null
        }
    val server =
        when {
            status.server != null && status.address != null ->
                "${status.server} (${status.address})"
            else -> status.server ?: status.address
        }
    val security =
        when (status.security) {
            TunnelDnsStatus.Security.AUTHENTICATED -> R.string.dns_security_authenticated
            // Automatic discovery can verify it once an expected server name is set
            TunnelDnsStatus.Security.OPPORTUNISTIC ->
                if (status.mode == "ddr") R.string.dns_security_opportunistic_auto
                else R.string.dns_security_opportunistic
            TunnelDnsStatus.Security.UNENCRYPTED -> R.string.dns_security_unencrypted
            null -> null
        }
    // Automatic discovery: say why there is no encrypted server
    val discovery =
        when (status.discovery) {
            TunnelDnsStatus.Discovery.PENDING -> context.getString(R.string.dns_discovery_pending)
            TunnelDnsStatus.Discovery.NONE -> context.getString(R.string.dns_discovery_none)
            TunnelDnsStatus.Discovery.UNREACHABLE ->
                context.getString(R.string.dns_discovery_unreachable)
            TunnelDnsStatus.Discovery.EXPECTED_NAME_UNAVAILABLE ->
                context.getString(R.string.dns_discovery_expected_unavailable, status.server ?: "")
            else -> null
        }
    return buildList {
        if (protocol != null) {
            add(
                context.getString(
                    R.string.dns_status_template,
                    listOfNotNull(protocol, server).joinToString(" "),
                ),
            )
        }
        listOfNotNull(security?.let { context.getString(it) }, discovery)
            .joinToString(" • ")
            .takeIf { it.isNotEmpty() }
            ?.let { add(context.getString(R.string.dns_status_template, it)) }
        if (!status.healthy) add(context.getString(R.string.dns_status_failing))
        // Reported only, any change is left to the user. Unknown codes are skipped
        status.hints.forEach { hint ->
            val value = hint.value ?: return@forEach
            when (hint.code) {
                TunnelDnsStatus.Hint.EXPECTED_NAME_AVAILABLE ->
                    add(context.getString(R.string.dns_hint_expected_name_available, value))
                TunnelDnsStatus.Hint.DDR_AVAILABLE ->
                    add(context.getString(R.string.dns_hint_ddr_available, value))
                TunnelDnsStatus.Hint.RESOLVER_UNREACHABLE ->
                    add(context.getString(R.string.dns_hint_resolver_unreachable, value))
            }
        }
    }
}

fun ActiveTunnel.proxyStatusTexts(context: Context): List<String> {
    (val socks5, val http) = (mode as? BackendMode.Proxy)?.proxyConfig ?: return emptyList()
    return buildList {
        socks5?.let { (val host, val port, val username, val password) ->
            val protected = !username.isNullOrBlank() || !password.isNullOrBlank()
            add(
                context.getString(
                    if (protected) R.string.socks5_proxy_protected_template
                    else R.string.socks5_proxy_template,
                    "$host:$port",
                ),
            )
        }
        http?.let { (val host, val port, val username, val password) ->
            val protected = !username.isNullOrBlank() || !password.isNullOrBlank()
            add(
                context.getString(
                    if (protected) R.string.http_proxy_protected_template
                    else R.string.http_proxy_template,
                    "$host:$port",
                ),
            )
        }
    }
}

fun List<TunnelConfig>.asFileExportName(): Pair<String, String> {
    return if (size == 1) {
        val tunnel = first()
        "${tunnel.name}.conf" to FileUtils.ALL_FILE_TYPES
    } else {
        "wgtunnel_export_${Instant.now().toUserFriendlyTimestamp()}.zip" to
            FileUtils.ZIP_FILE_MIME_TYPE
    }
}

// Always a zip, even with a single tunnel inside, and named for the group rather than the tunnel
fun TunnelGroup.asExportFileName(): Pair<String, String> =
    "$name.zip" to FileUtils.ZIP_FILE_MIME_TYPE

/** Why Wi-Fi detection isn't working, as shown in notices and notifications */
val WifiDetectionIssue.labelRes: Int
    get() =
        when (this) {
            WifiDetectionIssue.LOCATION_PERMISSION ->
                R.string.wifi_detection_issue_location_permission
            WifiDetectionIssue.LOCATION_SERVICES -> R.string.wifi_detection_issue_location_services
            WifiDetectionIssue.SHIZUKU_NOT_RUNNING ->
                R.string.wifi_detection_issue_shizuku_not_running
            WifiDetectionIssue.SHIZUKU_PERMISSION ->
                R.string.wifi_detection_issue_shizuku_permission
            WifiDetectionIssue.ROOT_DENIED -> R.string.wifi_detection_issue_root
        }
