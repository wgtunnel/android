package com.zaneschepke.wireguardautotunnel.viewmodel

import androidx.lifecycle.ViewModel
import com.dokar.sonner.ToastType
import com.wgtunnel.backend.shell.ShellExecutor
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.core.shortcut.ShortcutManager
import com.zaneschepke.wireguardautotunnel.domain.repository.AppStateRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.DisplaySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.FailoverSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GlobalEffectRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.IntegrationSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.MonitoringSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.NotificationSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SettingsStore
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect
import com.zaneschepke.wireguardautotunnel.ui.state.SettingUiState
import com.zaneschepke.wireguardautotunnel.util.StringValue
import java.util.UUID
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class SettingsViewModel(
    settingsStore: SettingsStore,
    private val settingsRepository: GeneralSettingRepository,
    private val displayRepository: DisplaySettingsRepository,
    private val notificationRepository: NotificationSettingsRepository,
    private val integrationRepository: IntegrationSettingsRepository,
    private val shortcutManager: ShortcutManager,
    private val tunnelsRepository: TunnelRepository,
    private val monitoringRepository: MonitoringSettingsRepository,
    private val failoverRepository: FailoverSettingsRepository,
    private val globalEffectRepository: GlobalEffectRepository,
    private val tunnelCoordinator: TunnelCoordinator,
    private val appStateRepository: AppStateRepository,
) : OrbitContainerHost<SettingUiState, SettingUiState, Nothing>, ViewModel() {

    override val container =
        orbitContainer<SettingUiState, Nothing>(
            SettingUiState(),
            buildSettings = { repeatOnSubscribedStopTimeout = 5000L },
        ) {
            intent {
                combine(
                        settingsStore.flow,
                        tunnelsRepository.globalTunnelFlow,
                        tunnelsRepository.userTunnelsFlow,
                        tunnelCoordinator.backendStatus
                            .map { it.activeTunnels.isNotEmpty() }
                            .distinctUntilChanged(),
                    ) { settings, global, tunnels, tunnelActive ->
                        state.copy(
                            settings = settings.general,
                            display = settings.display,
                            notifications = settings.notifications,
                            integrations = settings.integrations,
                            monitoring = settings.monitoring,
                            failover = settings.failover,
                            isLoading = false,
                            tunnelActive = tunnelActive,
                            globalTunnelConfig = global,
                            tunnels = tunnels,
                        )
                    }
                    .collect { reduce { it } }
            }
        }

    fun setShortcutsEnabled(to: Boolean) = intent {
        if (to) shortcutManager.addShortcuts() else shortcutManager.removeShortcuts()
        integrationRepository.updateShortcuts(to)
    }

    suspend fun postSideEffect(globalSideEffect: GlobalSideEffect) {
        globalEffectRepository.post(globalSideEffect)
    }

    fun setAlwaysOnVpnEnabled(to: Boolean) = intent { integrationRepository.updateAlwaysOnVpn(to) }

    fun setLiveUpdatesEnabled(to: Boolean) = intent { notificationRepository.updateLiveUpdates(to) }

    fun setNotificationOriginEnabled(to: Boolean) = intent {
        notificationRepository.updateShowOrigin(to)
    }

    fun setNotificationTransferEnabled(to: Boolean) = intent {
        notificationRepository.updateShowTransfer(to)
    }

    fun setNotificationRecoveryEnabled(to: Boolean) = intent {
        notificationRepository.updateShowRecovery(to)
    }

    fun setNotificationFailureTintEnabled(to: Boolean) = intent {
        notificationRepository.updateFailureTint(to)
    }

    fun setRestoreOnBootEnabled(to: Boolean) = intent {
        integrationRepository.updateRestoreOnBoot(to)
    }

    fun setGlobalSplitTunneling(to: Boolean, restart: Boolean = false) = intent {
        settingsRepository.updateGlobalSplitTunnel(to)
        if (restart) {
            settingsRepository.flow.first { it.isGlobalSplitTunnelEnabled == to }
            tunnelCoordinator.restartActiveTunnels()
        }
    }

    fun setGlobalAmneziaEnabled(to: Boolean) = intent {
        settingsRepository.updateGlobalAmneziaEnabled(to)
    }

    fun setStrictSplitTunnel(to: Boolean, restart: Boolean) = intent {
        appStateRepository.setStrictSplitDecided(true)
        settingsRepository.updateStrictSplitTunnel(to)
        if (restart) {
            settingsRepository.flow.first { it.strictSplitTunnelEnabled == to }
            tunnelCoordinator.restartActiveTunnels()
        }
    }

    fun setLocalLogging(to: Boolean) = intent { monitoringRepository.updateLocalLogs(to) }

    fun setRemoteEnabled(to: Boolean) = intent {
        val key =
            state.integrations.remoteKey?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        integrationRepository.updateRemoteControl(to, key)
    }

    fun rotateRemoteKey() = intent {
        integrationRepository.updateRemoteKey(UUID.randomUUID().toString())
        postSideEffect(
            GlobalSideEffect.Snackbar(
                StringValue.StringResource(R.string.remote_key_rotated),
                ToastType.Success,
            ),
        )
    }

    fun setTunnelScriptedEnabled(to: Boolean) = intent {
        if (to) {
            val accepted = ShellExecutor.requestPrivilegedAccess()
            if (!accepted)
                return@intent postSideEffect(
                    GlobalSideEffect.Snackbar(
                        StringValue.StringResource(R.string.error_root_denied),
                        ToastType.Error,
                    ),
                )
            postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.root_accepted),
                    ToastType.Success,
                ),
            )
        }
        settingsRepository.updateTunnelScripting(to)
    }

    fun setSeamlessRecovery(enabled: Boolean) = intent {
        monitoringRepository.updateSeamlessRecovery(enabled)
    }

    fun setSeamlessRecoveryBounceDelay(seconds: Int) = intent {
        monitoringRepository.updateSeamlessRecoveryBounceDelay(seconds)
    }

    fun setFailoverEnabled(enabled: Boolean) = intent {
        failoverRepository.updateEnabled(enabled)
    }

    fun setFailoverThreshold(seconds: Int) = intent {
        failoverRepository.updateFailureThreshold(seconds)
    }

    fun setPacketTtl(ttl: Int?, restart: Boolean) = intent {
        settingsRepository.updatePacketTtl(ttl)
        if (restart) {
            settingsRepository.flow.first { it.packetTtl == ttl }
            tunnelCoordinator.restartActiveTunnels()
        }
    }

    fun setAlreadyDonated(to: Boolean) = intent { displayRepository.updateAlreadyDonated(to) }
}
