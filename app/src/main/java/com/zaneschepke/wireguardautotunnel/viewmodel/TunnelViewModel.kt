package com.zaneschepke.wireguardautotunnel.viewmodel

import androidx.lifecycle.ViewModel
import com.wgtunnel.backend.autotunnel.FailoverTiming
import com.wgtunnel.backend.autotunnel.UnreachableAction
import com.wgtunnel.backend.model.BackendMode
import com.wgtunnel.backend.state.ActiveTunnel
import com.wgtunnel.parser.ActiveConfig
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.model.GeneralSettings
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelGroup
import com.zaneschepke.wireguardautotunnel.domain.repository.AutoTunnelSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.MonitoringSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelGroupRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.service.autotunnel.AutoTunnelStateHolder
import com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.settings.ipv6.IPv6Intent
import com.zaneschepke.wireguardautotunnel.ui.state.AppliedSplitApps
import com.zaneschepke.wireguardautotunnel.ui.state.TunnelUiState
import com.zaneschepke.wireguardautotunnel.ui.state.multihopSplitNote
import com.zaneschepke.wireguardautotunnel.ui.state.splitAppListSummary
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class TunnelViewModel(
    private val tunnelRepository: TunnelRepository,
    private val tunnelCoordinator: TunnelCoordinator,
    private val settingsRepository: GeneralSettingRepository,
    private val groupRepository: TunnelGroupRepository,
    private val autoTunnelSettingsRepository: AutoTunnelSettingsRepository,
    private val monitoringSettingsRepository: MonitoringSettingsRepository,
    private val autoTunnelStateHolder: AutoTunnelStateHolder,
    val tunnelId: Int,
) : OrbitContainerHost<TunnelUiState, TunnelUiState, Nothing>, ViewModel() {

    override val container =
        orbitContainer<TunnelUiState, Nothing>(
            TunnelUiState(),
            buildSettings = { repeatOnSubscribedStopTimeout = 5000L },
        ) {
            combine(
                    tunnelRepository.userTunnelsFlow,
                    tunnelRepository.globalTunnelFlow,
                    settingsRepository.flow,
                    tunnelCoordinator.backendStatus.map { it.activeTunnels[tunnelId] },
                    combine(
                        groupRepository.flow,
                        combine(
                            autoTunnelSettingsRepository.flow.map { it.isTunnelFallbackEnabled },
                            // Whether it's running, as the rest of the UI shows it
                            autoTunnelStateHolder.active,
                            monitoringSettingsRepository.flow.map { it.seamlessRecoveryEnabled },
                            ::FallbackState,
                        ),
                        ::Pair,
                    ),
                ) { tunnels, global, settings, active, [groups, fallback] ->
                    TunnelSplitSnapshot(
                        tunnels,
                        global,
                        settings,
                        active,
                        groups,
                        fallback,
                    )
                }
                .collect {
                    (val tunnels, val global, val settings, val active, val groups, val fallback) ->
                    reduce {
                        val tunnel = tunnels.firstOrNull { tun -> tun.id == tunnelId }
                        state.copy(
                            tunnel = tunnel,
                            userTunnels = tunnels,
                            groups = groups.sortedBy { it.position },
                            isFallbackEnabled = fallback.fallbackEnabled,
                            isAutoTunnelEnabled = fallback.autoTunnelEnabled,
                            isSeamlessRecoveryEnabled = fallback.seamlessRecovery,
                            appliedSplit =
                                appliedSplit(
                                    tunnel,
                                    tunnels.firstOrNull { it.id == tunnel?.entryTunnelId },
                                    global,
                                    settings,
                                ),
                            activeConfig = active?.let(::liveConfigWithApps),
                            outerActiveConfig = active?.outerActiveConfig,
                            lastStatsAtMs = active?.lastStatsAtMs ?: 0L,
                            isLoading = false,
                        )
                    }
                }
        }

    private fun appliedSplit(
        tunnel: TunnelConfig?,
        entry: TunnelConfig?,
        global: TunnelConfig?,
        settings: GeneralSettings,
    ): AppliedSplitApps? {
        // A missing global tunnel leaves this tunnel's own lists in effect.
        val managedGlobally = settings.isGlobalSplitTunnelEnabled && global != null
        val multihopNote =
            tunnel
                ?.takeIf { settings.tunnelMode == TunnelMode.VPN }
                ?.let { multihopSplitNote(it, entry, managedGlobally) }
        val iface = (if (managedGlobally) global else tunnel)?.getConfig()?.`interface`
        val summary =
            splitAppListSummary(
                includedCount = iface?.allIncludedApps?.size ?: 0,
                excludedCount = iface?.allExcludedApps?.size ?: 0,
                emptyMeansAllTunneled = managedGlobally || multihopNote != null,
            ) ?: return null
        return AppliedSplitApps(
            summary = summary,
            managedGlobally = managedGlobally,
            multihopNote = multihopNote,
        )
    }

    // The engine doesn't report app lists, so show the ones core applied, multihop merge included
    private fun liveConfigWithApps(active: ActiveTunnel): ActiveConfig? {
        val live = active.activeConfig ?: return null
        val mode = active.mode as? BackendMode.Vpn ?: return live
        (val includedApplications, val excludedApplications) = mode.config.`interface`
        return live.copy(
            interfaceSection =
                live.interfaceSection.copy(
                    includedApplications = includedApplications,
                    excludedApplications = excludedApplications,
                ),
        )
    }

    private data class TunnelSplitSnapshot(
        val tunnels: List<TunnelConfig>,
        val global: TunnelConfig?,
        val settings: GeneralSettings,
        val active: ActiveTunnel?,
        val groups: List<TunnelGroup>,
        val fallback: FallbackState,
    )

    private data class FallbackState(
        val fallbackEnabled: Boolean,
        val autoTunnelEnabled: Boolean,
        val seamlessRecovery: Boolean,
    )

    fun togglePrimaryTunnel() = intent {
        val tunnel = state.tunnel ?: return@intent
        val update = if (tunnel.isPrimaryTunnel) null else tunnel
        tunnelRepository.updatePrimaryTunnel(update)
    }

    fun onMetered(to: Boolean) = intent { tunnelRepository.setMetered(tunnelId, to) }

    fun onDDNSTunnel(to: Boolean) = intent { tunnelRepository.setDDNSTunnel(tunnelId, to) }

    fun onEntryTunnel(entryId: Int?) = intent {
        val tunnel = state.tunnel ?: return@intent
        if (entryId == tunnel.id || entryId == tunnel.entryTunnelId) return@intent
        if (entryId != null) {
            val entry = state.userTunnels.firstOrNull { it.id == entryId } ?: return@intent
            if (entry.entryTunnelId != null) return@intent
        }
        val updated = tunnel.copy(entryTunnelId = entryId)
        tunnelRepository.save(updated)
        if (state.activeConfig != null) {
            tunnelCoordinator.stopTunnel(tunnelId)
            tunnelCoordinator.startTunnel(updated)
        }
    }

    fun onUnreachableAction(action: UnreachableAction) = updateFailover {
        it.copy(onUnreachable = action)
    }

    fun onFailoverTiming(timing: FailoverTiming) = updateFailover {
        it.copy(failoverTiming = timing)
    }

    fun onToggleFallback(fallbackId: Int) = updateFailover { tunnel ->
        val current = tunnel.fallbackTunnelIds
        val updated =
            when {
                fallbackId in current -> current - fallbackId
                current.size >= TunnelConfig.MAX_FALLBACKS -> return@updateFailover tunnel
                else -> current + fallbackId
            }
        tunnel.copy(fallbackTunnelIds = updated, fallbackGroupId = null)
    }

    fun onFallbackGroup(groupId: Int?) = updateFailover { it.copy(fallbackGroupId = groupId) }

    private fun updateFailover(change: (TunnelConfig) -> TunnelConfig) = intent {
        val tunnel = state.tunnel ?: return@intent
        val updated = change(tunnel)
        if (updated != tunnel) tunnelRepository.save(updated)
    }

    fun onIPv6Action(iPv6Intent: IPv6Intent) = intent {
        val tunnel = state.tunnel ?: return@intent

        val updated =
            when (iPv6Intent) {
                is IPv6Intent.ToggleIpv6Preferred -> {
                    if (!iPv6Intent.value) {
                        tunnel.copy(isIpv6Preferred = false, ipv6RestoreEnabled = false)
                    } else {
                        tunnel.copy(isIpv6Preferred = true)
                    }
                }

                is IPv6Intent.ToggleRestore -> {
                    tunnel.copy(ipv6RestoreEnabled = iPv6Intent.value)
                }
            }

        tunnelRepository.save(updated)
    }
}
