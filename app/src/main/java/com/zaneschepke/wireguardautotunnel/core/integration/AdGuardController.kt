package com.zaneschepke.wireguardautotunnel.core.integration

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.wgtunnel.backend.model.ProxyConfig

object AdGuardController {
    const val PACKAGE = "com.adguard.android"
    private const val RECEIVER = "com.adguard.android.receiver.AutomationReceiver"
    private const val ACTION_PROXY_STATE = "proxy_state"
    private const val ACTION_PROXY_DEFAULT = "proxy_default"

    fun isInstalled(context: Context): Boolean =
        try {
            context.packageManager.getPackageInfo(PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    fun proxyStateIntent(password: String, enable: Boolean): Intent =
        automationIntent(ACTION_PROXY_STATE, password)
            .putExtra("enable", enable)
            .putExtra("quiet", true)

    fun proxyDefaultIntent(password: String, server: String): Intent =
        automationIntent(ACTION_PROXY_DEFAULT, password)
            .putExtra("server", server)
            .putExtra("quiet", true)

    fun socks5Server(socks5: ProxyConfig.Socks5): String? {
        val credentials = listOfNotNull(socks5.username, socks5.password)
        if (credentials.any { value -> value.any { it == '&' || it == '=' } }) return null
        // AdGuard connects to the proxy, so a listen-on-all address becomes loopback
        val host =
            when (socks5.host) {
                "0.0.0.0" -> "127.0.0.1"
                "::" -> "::1"
                else -> socks5.host
            }
        return buildList {
                add("type=SOCKS5")
                add("host=$host")
                add("port=${socks5.port}")
                socks5.username?.let { add("username=$it") }
                socks5.password?.let { add("password=$it") }
                add("udp=true")
            }
            .joinToString("&")
    }

    private fun automationIntent(action: String, password: String): Intent =
        Intent(action).setClassName(PACKAGE, RECEIVER).putExtra("password", password)
}
