package com.zaneschepke.wireguardautotunnel.core.orchestration

import co.touchlab.kermit.Logger
import com.zaneschepke.wireguardautotunnel.domain.repository.AppStateRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.IntegrationSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import kotlinx.coroutines.flow.first

private val log = Logger.withTag("StartupCoordinator")

class StartupCoordinator(
    private val tunnelCoordinator: TunnelCoordinator,
    private val integrationRepository: IntegrationSettingsRepository,
    private val autoTunnelCoordinator: AutoTunnelCoordinator,
    private val tunnelRepository: TunnelRepository,
    private val bootstrapCoordinator: AppBoostrapCoordinator,
    private val appStateRepository: AppStateRepository,
) {

    @Volatile private var vpnRevokedThisProcess = false
    @Volatile private var stickyRestoreRequested = false

    suspend fun applyStartupPolicy(): Result<Unit> = runCatching {
        val shouldRestoreAutoTunnel = autoTunnelCoordinator.shouldRestoreOnBoot()
        val settings = integrationRepository.getIntegrationSettings()
        val shouldRestoreDefaultTunnel = settings.isRestoreOnBootEnabled

        if (!shouldRestoreAutoTunnel && !shouldRestoreDefaultTunnel) {
            log.d { "Boot policy: nothing to restore" }
            return@runCatching
        }

        bootstrapCoordinator.isReady.first { it }

        if (shouldRestoreAutoTunnel) {
            log.d { "Boot policy: restoring auto-tunnel" }
            autoTunnelCoordinator.start()
            return@runCatching
        }

        val defaultTunnel = tunnelRepository.getDefaultTunnel() ?: return@runCatching
        log.d { "Boot policy: starting default tunnel ${defaultTunnel.name}" }
        tunnelCoordinator.startTunnelIfIdle(defaultTunnel)
    }

    suspend fun restoreAfterPackageReplace(): Result<Unit> = restoreRuntimeState("package replace")

    suspend fun restoreAfterStickyRestart(): Result<Unit> {
        if (stickyRestoreRequested) {
            log.d { "sticky restart: restore already requested" }
            return Result.success(Unit)
        }
        stickyRestoreRequested = true
        return restoreRuntimeState("sticky restart")
    }

    fun markVpnRevoked() {
        vpnRevokedThisProcess = true
    }

    suspend fun handleVpnRevoked() {
        vpnRevokedThisProcess = true
        log.d { "VPN revoked — clearing last-active tunnels so sticky restart does not take over" }
        appStateRepository.clearLastActiveTunnelIds()
    }

    private suspend fun restoreRuntimeState(reason: String): Result<Unit> = runCatching {
        if (vpnRevokedThisProcess) {
            log.d { "$reason: skipping restore after VPN revoke" }
            return@runCatching
        }

        bootstrapCoordinator.isReady.first { it }

        if (autoTunnelCoordinator.isEnabled()) {
            log.d { "$reason: resuming auto-tunnel" }
            autoTunnelCoordinator.start()
            return@runCatching
        }

        val lastIds = appStateRepository.getLastActiveTunnelIds()
        val tunnels = lastIds.mapNotNull { tunnelRepository.getById(it) }
        if (tunnels.size != lastIds.size) {
            appStateRepository.setLastActiveTunnelIds(tunnels.map { it.id })
        }
        if (tunnels.isEmpty()) {
            appStateRepository.clearLastActiveTunnelIds()
            log.d { "$reason: no active tunnels to restore" }
            return@runCatching
        }

        log.d { "$reason: restoring tunnels ${tunnels.map { it.id }}" }
        tunnels.forEach { tunnelCoordinator.startTunnel(it) }
    }

    suspend fun handleAlwaysOnTrigger() {
        val settings = integrationRepository.getIntegrationSettings()
        if (!settings.isAlwaysOnVpnEnabled) {
            log.d { "Always-On trigger ignored: support is disabled" }
            return
        }

        bootstrapCoordinator.isReady.first { it }

        // Auto-tunnel decides which tunnel, if any, so Always-on does not override it
        if (autoTunnelCoordinator.isEnabled()) {
            log.d { "Always-On trigger: starting auto-tunnel" }
            autoTunnelCoordinator.start()
            return
        }

        val defaultTunnel = tunnelRepository.getDefaultTunnel() ?: return
        log.d { "Always-On trigger: starting default tunnel ${defaultTunnel.name}" }
        tunnelCoordinator.startTunnelIfIdle(defaultTunnel)
    }
}
