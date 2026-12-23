package com.zaneschepke.wireguardautotunnel.core.orchestration

import com.zaneschepke.wireguardautotunnel.core.integration.AdGuardAutomation
import com.zaneschepke.wireguardautotunnel.core.integration.hasProxyTunnel
import com.zaneschepke.wireguardautotunnel.core.tunnel.TunnelProvider
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.LockdownSettingsRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class TunnelBackendCoordinator(
    private val tunnelCoordinator: TunnelCoordinator,
    private val tunnelProvider: TunnelProvider,
    private val settingsRepository: GeneralSettingRepository,
    private val lockdownRepository: LockdownSettingsRepository,
    private val adGuardAutomation: AdGuardAutomation,
) {

    suspend fun changeMode(newMode: TunnelMode): Result<Unit> {

        val settings = settingsRepository.getGeneralSettings()
        val oldMode = settings.tunnelMode

        if (oldMode == newMode) {
            return Result.success(Unit)
        }

        // Holds the tunnel lock so a lockdown save or tunnel start can't rebuild the kill switch
        // in between, and is not cancellable so a half finished switch can't be left behind
        return withContext(NonCancellable) {
            tunnelCoordinator.exclusively {
                runCatching {
                    if (tunnelProvider.backendStatus.value.hasProxyTunnel()) {
                        adGuardAutomation.beforeProxyStop()
                    }
                    // The kill switch stays up through the switch
                    tunnelProvider.stopActiveTunnels().getOrThrow()
                    settingsRepository.updateAppMode(newMode)
                }
            }
        }
    }

    suspend fun setKillSwitchEnabled(enabled: Boolean): Result<Unit> =
        withContext(NonCancellable) {
            val updated = lockdownRepository.getLockdownSettings().copy(enabled = enabled)
            tunnelCoordinator.applyKillSwitch(updated).onSuccess {
                lockdownRepository.upsert(updated)
            }
        }
}
