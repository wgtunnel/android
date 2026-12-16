package com.zaneschepke.wireguardautotunnel.service.widget

import com.zaneschepke.wireguardautotunnel.core.lock.AppLockManager
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.domain.repository.DisplaySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.ui.state.DisplayTunnelState
import com.zaneschepke.wireguardautotunnel.ui.theme.Theme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

data class WidgetTunnel(val id: Int, val name: String, val state: DisplayTunnelState?) {
    val isActive: Boolean
        get() = state != null
}

data class TunnelWidgetState(
    val tunnels: List<WidgetTunnel>,
    // What connect starts when nothing is active
    val quickStartNames: List<String>,
    val lockEnabled: Boolean,
    val theme: Theme,
) {
    val active: List<WidgetTunnel> = tunnels.filter { it.isActive }

    /** The worst state across active tunnels, or null when none are */
    val overall: DisplayTunnelState? =
        active
            .mapNotNull { it.state }
            .let { states ->
                when {
                    states.isEmpty() -> null
                    DisplayTunnelState.HandshakeFailure in states ->
                        DisplayTunnelState.HandshakeFailure
                    else ->
                        states.firstOrNull { it != DisplayTunnelState.Connected }
                            ?: DisplayTunnelState.Connected
                }
            }

    companion object {
        val Empty =
            TunnelWidgetState(
                tunnels = emptyList(),
                quickStartNames = emptyList(),
                lockEnabled = false,
                theme = Theme.AUTOMATIC,
            )
    }
}

object TunnelWidgetStateSource : KoinComponent {
    private val tunnelRepository: TunnelRepository by inject()
    private val tunnelCoordinator: TunnelCoordinator by inject()
    private val appLockManager: AppLockManager by inject()
    private val displaySettingsRepository: DisplaySettingsRepository by inject()

    @OptIn(ExperimentalCoroutinesApi::class)
    val flow: Flow<TunnelWidgetState>
        get() =
            combine(
                    tunnelRepository.userTunnelsFlow,
                    tunnelCoordinator.backendStatus.map { it.activeTunnels }.distinctUntilChanged(),
                    appLockManager.state.map { it.quickControlsLocked }.distinctUntilChanged(),
                    displaySettingsRepository.flow.map { it.theme }.distinctUntilChanged(),
                ) { tunnels, active, lockEnabled, theme ->
                    val widgetTunnels = tunnels.map { (val id, val name) ->
                        WidgetTunnel(
                            id = id,
                            name = name,
                            state = active[id]?.let { DisplayTunnelState.from(it) },
                        )
                    }
                    TunnelWidgetState(widgetTunnels, emptyList(), lockEnabled, theme)
                }
                .mapLatest { state ->
                    if (state.active.isNotEmpty() || state.tunnels.isEmpty()) state
                    else
                        state.copy(
                            quickStartNames = tunnelCoordinator.quickStartTunnels().map { it.name },
                        )
                }
                .distinctUntilChanged()
}
