package com.zaneschepke.wireguardautotunnel.core.integration

import android.content.Context
import co.touchlab.kermit.Logger
import com.wgtunnel.backend.model.BackendMode
import com.wgtunnel.backend.model.ProxyConfig
import com.wgtunnel.backend.state.BackendStatus
import com.zaneschepke.wireguardautotunnel.core.tunnel.TunnelProvider
import com.zaneschepke.wireguardautotunnel.domain.model.ProxySettings
import com.zaneschepke.wireguardautotunnel.domain.repository.ProxySettingsRepository
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val log = Logger.withTag("AdGuardAutomation")

class AdGuardAutomation(
    private val context: Context,
    private val proxySettingsRepository: ProxySettingsRepository,
    tunnelProvider: TunnelProvider,
    scope: CoroutineScope,
) {
    private val mutex = Mutex()

    // What AdGuard was last told, reset when the password changes
    private var lastEnabled: Boolean? = null
    private var lastServer: String? = null

    init {
        scope.launch {
            combine(
                    proxySettingsRepository.flow.map { it.adGuardPassword() },
                    tunnelProvider.backendStatus.map { it.runningSocks5() },
                ) { password, socks5 ->
                    password to socks5
                }
                .distinctUntilChanged()
                .collectLatest { [password, socks5] ->
                    if (password == null) {
                        mutex.withLock {
                            lastEnabled = null
                            lastServer = null
                        }
                        return@collectLatest
                    }
                    if (socks5 == null) {
                        // Switching tunnels stops one before starting the next, so only turn
                        // the proxy off once none came back
                        delay(HANDOFF_GRACE_MS.milliseconds)
                        setEnabled(password, false)
                    } else {
                        proxyUp(password, socks5)
                    }
                }
        }
    }

    suspend fun beforeProxyStop() {
        val password = proxySettingsRepository.flow.first().adGuardPassword() ?: return
        setEnabled(password, false)
    }

    private suspend fun proxyUp(password: String, socks5: ProxyConfig.Socks5) {
        val server = AdGuardController.socks5Server(socks5)
        if (server == null) {
            log.w { "Proxy credentials have characters AdGuard can't take, skipping" }
            return
        }
        mutex.withLock {
            // Selected again on every start, in case another server was picked in AdGuard since
            if (server != lastServer || lastEnabled != true) {
                if (!broadcast(AdGuardController.proxyDefaultIntent(password, server))) return
                lastServer = server
                log.i { "Pointed AdGuard's proxy at ${socks5.host}:${socks5.port}" }
            }
        }
        setEnabled(password, true)
    }

    private suspend fun setEnabled(password: String, enable: Boolean) = mutex.withLock {
        if (lastEnabled == enable) return@withLock
        if (broadcast(AdGuardController.proxyStateIntent(password, enable))) {
            lastEnabled = enable
            log.i { "Asked AdGuard to turn its proxy ${if (enable) "on" else "off"}" }
        }
    }

    private fun broadcast(intent: android.content.Intent): Boolean {
        if (!AdGuardController.isInstalled(context)) {
            log.d { "AdGuard isn't installed, skipping" }
            return false
        }
        return runCatching { context.sendBroadcast(intent) }
            .onFailure { log.e(it) { "Failed to reach AdGuard" } }
            .isSuccess
    }

    private fun ProxySettings.adGuardPassword(): String? = adGuardAutomationPassword?.takeIf {
        adGuardAutomationEnabled && it.isNotBlank()
    }

    private companion object {
        const val HANDOFF_GRACE_MS = 3_000L
    }
}

fun BackendStatus.hasProxyTunnel(): Boolean =
    activeTunnels.values.any { it.mode is BackendMode.Proxy }

private fun BackendStatus.runningSocks5(): ProxyConfig.Socks5? =
    activeTunnels.values.firstNotNullOfOrNull {
        (it.mode as? BackendMode.Proxy)?.proxyConfig?.socks5
    }
