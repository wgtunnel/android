package com.zaneschepke.wireguardautotunnel.core.orchestration

import android.content.Context
import co.touchlab.kermit.Logger
import com.wgtunnel.backend.exception.BackendException
import com.zaneschepke.logcatter.LogReader
import com.zaneschepke.wireguardautotunnel.core.tunnel.TunnelProvider
import com.zaneschepke.wireguardautotunnel.domain.repository.DnsSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.LockdownSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.MonitoringSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.notification.TunnelNotificationService
import com.zaneschepke.wireguardautotunnel.service.tile.AutoTunnelTileRefresher
import com.zaneschepke.wireguardautotunnel.service.tile.TunnelTileRefresher
import com.zaneschepke.wireguardautotunnel.service.widget.TunnelWidgetRefresher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

private val log = Logger.withTag("AppBoostrapCoordinator")

class AppBoostrapCoordinator(
    private val monitoringRepository: MonitoringSettingsRepository,
    private val dnsRepository: DnsSettingsRepository,
    private val tunnelRepository: TunnelRepository,
    private val lockdownRepository: LockdownSettingsRepository,
    private val tunnelProvider: TunnelProvider,
    private val dnsSettingsCoordinator: DnsSettingsCoordinator,
    private val logReader: LogReader,
    private val notificationService: TunnelNotificationService,
) {

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    suspend fun bootstrap(context: Context) = coroutineScope {
        launch { bootstrapLogging() }

        val criticalTasks =
            listOf(
                async { bootstrapDns() },
                async { ensureGlobalConfig() },
                async { restoreBackendConfiguration() },
            )

        try {
            criticalTasks.awaitAll()
            _isReady.value = true
            log.d { "App bootstrap completed successfully" }
        } catch (e: Exception) {
            log.e(e) { "One or more critical bootstrap tasks failed" }
            _isReady.value = true
            ensureActive()
        } finally {
            TunnelTileRefresher.refresh(context)
            AutoTunnelTileRefresher.refresh(context)
            TunnelWidgetRefresher.refresh(context)
        }
    }

    private suspend fun bootstrapDns() {
        val dnsSettings = dnsRepository.getDnsSettings()
        dnsSettingsCoordinator.appyDnsSettings(dnsSettings)
    }

    private suspend fun bootstrapLogging() {
        monitoringRepository.flow
            .distinctUntilChangedBy { it.isLocalLogsEnabled }
            .collect { settings ->
                if (settings.isLocalLogsEnabled) {
                    logReader.start()
                } else {
                    logReader.stop()
                }
            }
    }

    private suspend fun ensureGlobalConfig() {
        tunnelRepository.ensureGlobalConfigExists()
    }

    private suspend fun restoreBackendConfiguration() {
        val killSwitch = lockdownRepository.getLockdownSettings()
        if (!killSwitch.enabled) return
        tunnelProvider.applyKillSwitch(killSwitch).onFailure {
            log.w(it) { "Failed to restore the kill switch on startup" }
            // Another VPN app took the permission so turning the setting off keeps it honest
            if (it is BackendException.Unauthorized) {
                lockdownRepository.upsert(killSwitch.copy(enabled = false))
                notificationService.showKillSwitchPermissionLost()
            }
        }
    }
}
