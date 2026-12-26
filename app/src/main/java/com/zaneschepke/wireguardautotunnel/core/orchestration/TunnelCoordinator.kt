package com.zaneschepke.wireguardautotunnel.core.orchestration

import co.touchlab.kermit.Logger
import com.dokar.sonner.ToastType
import com.wgtunnel.backend.model.BackendMode
import com.wgtunnel.parser.AmneziaConfigNormalizer
import com.wgtunnel.parser.Config
import com.wgtunnel.parser.ConfigReconciler
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.event.TunnelErrorEvent
import com.zaneschepke.wireguardautotunnel.core.integration.AdGuardAutomation
import com.zaneschepke.wireguardautotunnel.core.integration.hasProxyTunnel
import com.zaneschepke.wireguardautotunnel.core.tunnel.StrictSplitDefaults
import com.zaneschepke.wireguardautotunnel.core.tunnel.TunnelProvider
import com.zaneschepke.wireguardautotunnel.data.repository.RoomDnsSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelActionSource
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.events.TunnelActionEvent
import com.zaneschepke.wireguardautotunnel.domain.model.DnsSettings
import com.zaneschepke.wireguardautotunnel.domain.model.GeneralSettings
import com.zaneschepke.wireguardautotunnel.domain.model.LockdownSettings
import com.zaneschepke.wireguardautotunnel.domain.model.MonitoringSettings
import com.zaneschepke.wireguardautotunnel.domain.model.ProxySettings
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.repository.AppStateRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GlobalEffectRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.LockdownSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.MonitoringSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.ProxySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect
import com.zaneschepke.wireguardautotunnel.service.ServiceManager
import com.zaneschepke.wireguardautotunnel.util.StringValue
import com.zaneschepke.wireguardautotunnel.util.extensions.toTunnelDnsConfigOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val log = Logger.withTag("TunnelCoordinator")

class TunnelCoordinator(
    private val tunnelProvider: TunnelProvider,
    private val serviceManager: ServiceManager,
    private val bootstrapCoordinator: AppBoostrapCoordinator,
    settingsRepository: GeneralSettingRepository,
    private val tunnelRepository: TunnelRepository,
    dnsSettingsRepository: RoomDnsSettingsRepository,
    monitoringSettingsRepository: MonitoringSettingsRepository,
    globalEffectRepository: GlobalEffectRepository,
    proxyRepository: ProxySettingsRepository,
    lockdownModeRepository: LockdownSettingsRepository,
    private val appStateRepository: AppStateRepository,
    private val strictSplitDefaults: StrictSplitDefaults,
    private val adGuardAutomation: AdGuardAutomation,
    scope: CoroutineScope,
) {

    // Invoked synchronously inside the user action's lock, so an auto tunnel action queued behind
    // it already sees the override when it checks its guard
    @Volatile var userOverrideListener: (() -> Unit)? = null

    private fun markUserOverride() {
        userOverrideListener?.invoke()
    }

    data class RuntimeSettingsSnapshot(
        val general: GeneralSettings,
        val dns: DnsSettings,
        val monitoring: MonitoringSettings,
        val proxy: ProxySettings,
        val lockdown: LockdownSettings,
    )

    private val runtimeSettingsSnapshot =
        combine(
            settingsRepository.flow,
            dnsSettingsRepository.flow,
            monitoringSettingsRepository.flow,
            proxyRepository.flow,
            lockdownModeRepository.flow,
        ) { general, dns, monitoring, proxy, lockdown ->
            RuntimeSettingsSnapshot(
                general = general,
                dns = dns,
                monitoring = monitoring,
                proxy = proxy,
                lockdown = lockdown,
            )
        }

    private val _actions = MutableSharedFlow<TunnelActionEvent>(extraBufferCapacity = 8)
    val actions = _actions.asSharedFlow()

    private val runtimeSettingsSnapshotState =
        runtimeSettingsSnapshot.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = null,
        )

    val backendStatus = tunnelProvider.backendStatus

    init {
        scope.launch {
            combine(
                    runtimeSettingsSnapshot,
                    tunnelRepository.userTunnelsFlow,
                    backendStatus,
                ) { (val general, val monitoring), tunnels, status ->
                    val activeIds = status.activeTunnels.keys
                    LiveTunnelFeatureKey(
                        statsEnabled = monitoring.tunnelStatisticsEnabled,
                        statsInterval = monitoring.tunnelStatisticsPollInterval,
                        seamlessRecovery = monitoring.seamlessRecoveryEnabled,
                        bounceDelaySec = monitoring.seamlessRecoveryBounceDelaySec,
                        perTunnel =
                            tunnels.associate {
                                (
                                    val id,
                                    val isIpv6Preferred,
                                    val ipv6RestoreEnabled,
                                    val isDDNSTunnel) ->
                                id to
                                    Triple(
                                        isDDNSTunnel,
                                        isIpv6Preferred,
                                        ipv6RestoreEnabled,
                                    )
                            },
                    ) to
                        LiveTunnelFeaturePayload(
                            general = general,
                            monitoring = monitoring,
                            tunnels = tunnels.filter { it.id in activeIds },
                        )
                }
                .distinctUntilChangedBy { it.first }
                .drop(1)
                .collect { [_, payload] ->
                    payload.tunnels.forEach { config ->
                        tunnelProvider
                            .updateTunnel(
                                config.toBackendTunnel(
                                    payload.monitoring,
                                    payload.general.tunnelScriptingEnabled,
                                    payload.general,
                                    entry = entryTunnelOf(config),
                                ),
                            )
                            .onFailure {
                                log.e(it) {
                                    "Failed to apply live tunnel features to tunnel ${config.id}"
                                }
                            }
                            .onSuccess {
                                globalEffectRepository.post(
                                    GlobalSideEffect.Snackbar(
                                        message =
                                            StringValue.StringResource(
                                                R.string.active_tunnel_updated,
                                            ),
                                        ToastType.Success,
                                    ),
                                )
                            }
                    }
                }
        }
    }

    private data class LiveTunnelFeatureKey(
        val statsEnabled: Boolean,
        val statsInterval: Int,
        val seamlessRecovery: Boolean,
        val bounceDelaySec: Int,
        val perTunnel: Map<Int, Triple<Boolean, Boolean, Boolean>>,
    )

    private data class LiveTunnelFeaturePayload(
        val general: GeneralSettings,
        val monitoring: MonitoringSettings,
        val tunnels: List<TunnelConfig>,
    )

    private suspend fun getSnapshot(): RuntimeSettingsSnapshot {
        return runtimeSettingsSnapshotState.filterNotNull().first()
    }

    private val tunnelMutex = Mutex()
    private val _errors = MutableSharedFlow<TunnelErrorEvent>()
    val errors = _errors.asSharedFlow()

    suspend fun awaitReady() {
        bootstrapCoordinator.isReady.first { it }
    }

    suspend fun startTunnel(
        config: TunnelConfig,
        source: TunnelActionSource = TunnelActionSource.USER,
    ) = tunnelMutex.withLock {
        // wait for app to be bootstrapped
        bootstrapCoordinator.isReady.first { it }

        if (source == TunnelActionSource.USER) {
            markUserOverride()
        }

        startExclusive(config, source)
    }

    /**
     * For system start triggers. Boot and Always-on can both fire for the same start, and a start
     * on an active tunnel would restart it, so this keeps whatever is already active or starting.
     */
    suspend fun startTunnelIfIdle(config: TunnelConfig) = tunnelMutex.withLock {
        bootstrapCoordinator.isReady.first { it }

        if (backendStatus.value.activeTunnels.isNotEmpty()) {
            log.d { "Tunnel already active, skipping start of ${config.name}" }
            return@withLock
        }

        markUserOverride()
        startExclusive(config, TunnelActionSource.USER)
    }

    // enforce single tunnel, for now. We do not clear the last active here as start success
    // replaces it
    private suspend fun startExclusive(config: TunnelConfig, source: TunnelActionSource) {
        if (backendStatus.value.activeTunnels.isNotEmpty()) {
            stopActiveTunnelsInternal(source, persistLastActive = false, handOff = true)
        }

        startTunnelInternal(config, source)
    }

    suspend fun stopTunnel(id: Int, source: TunnelActionSource = TunnelActionSource.USER) =
        tunnelMutex.withLock {
            if (source == TunnelActionSource.USER) {
                markUserOverride()
            }
            stopTunnelInternal(id, source)
        }

    /** Start/stop without taking [tunnelMutex], only reachable through [exclusively]. */
    inner class Exclusive internal constructor() {
        suspend fun start(config: TunnelConfig, source: TunnelActionSource) =
            startExclusive(config, source)

        suspend fun stop(id: Int, source: TunnelActionSource) = stopTunnelInternal(id, source)
    }

    private val exclusive = Exclusive()

    /**
     * Runs [block] holding the lock every start/stop holds, so a caller can decide and act without
     * anything changing in between.
     */
    suspend fun <T> exclusively(block: suspend (Exclusive) -> T): T = tunnelMutex.withLock {
        block(exclusive)
    }

    suspend fun stopActiveTunnels(source: TunnelActionSource = TunnelActionSource.USER) =
        tunnelMutex.withLock {
            if (source == TunnelActionSource.USER) {
                markUserOverride()
            }
            stopActiveTunnelsInternal(source, persistLastActive = true)
        }

    private suspend fun startTunnelInternal(
        tunnelConfig: TunnelConfig,
        source: TunnelActionSource,
    ) {

        val snapshot = getSnapshot()
        var settings = snapshot.general
        val dnsSettings = snapshot.dns
        val proxySettings = snapshot.proxy
        val monitoringSettings = snapshot.monitoring
        val lockdownSettings = snapshot.lockdown

        var config = tunnelConfig.getConfig()

        // makes sure Amnezia configs are 2.0 compatible
        config = AmneziaConfigNormalizer.ensureAmneziaCompatibility(config)

        val policy =
            ConfigReconciler.ConfigReconcilePolicy(
                dnsSettings.isGlobalTunnelConfigDnsEnabled,
                settings.isGlobalSplitTunnelEnabled,
                settings.isGlobalAmneziaEnabled,
            )

        val globalConfig =
            if (policy.hasAnyOverrides) {
                tunnelRepository.globalTunnelFlow.firstOrNull()?.getConfig()
            } else {
                null
            }

        val runConfig =
            if (policy.hasAnyOverrides) {
                ConfigReconciler.reconcileConfig(config, globalConfig, policy)
            } else config

        settings = strictSplitDefaults.beforeStart(settings, runConfig, lockdownSettings.enabled)

        val tunnelDnsConfig = dnsSettings.toTunnelDnsConfigOrNull(runConfig)
        val outerConfig = resolveOuterConfig(tunnelConfig, globalConfig, policy)

        val backendMode =
            when (settings.tunnelMode) {
                TunnelMode.VPN -> {

                    if (!serviceManager.hasVpnPermission()) {
                        _errors.emit(TunnelErrorEvent.VpnPermissionDenied(tunnelConfig.id))
                        return
                    }

                    BackendMode.Vpn(runConfig)
                }

                TunnelMode.PROXY -> {
                    if (lockdownSettings.enabled && !serviceManager.hasVpnPermission()) {
                        _errors.emit(TunnelErrorEvent.VpnPermissionDenied(tunnelConfig.id))
                        return
                    }
                    BackendMode.Proxy(
                        config = runConfig,
                        proxyConfig = proxySettings.toProxyConfig(),
                    )
                }
            }

        tunnelProvider
            .startTunnel(
                tunnel =
                    tunnelConfig.toBackendTunnel(
                        monitoringSettings,
                        settings.tunnelScriptingEnabled,
                        settings,
                        entry = outerConfig?.let { entryTunnelOf(tunnelConfig) },
                    ),
                mode = backendMode,
                tunnelDnsConfig = tunnelDnsConfig,
                outerConfig = outerConfig,
            )
            .onSuccess {
                _actions.emit(
                    TunnelActionEvent.Started(tunnelId = tunnelConfig.id, source = source),
                )
                replaceLastActiveTunnelIds(
                    tunnelProvider.backendStatus.value.activeTunnels.keys + tunnelConfig.id,
                )
            }
            .onFailure {
                log.e(it) { it.message ?: "Error" }
                _errors.emit(TunnelErrorEvent.from(it, tunnelConfig.id))
            }
    }

    private suspend fun entryTunnelOf(exit: TunnelConfig): TunnelConfig? =
        exit.entryTunnelId?.takeIf { it != exit.id }?.let { tunnelRepository.getById(it) }

    private suspend fun resolveOuterConfig(
        exit: TunnelConfig,
        globalConfig: Config?,
        policy: ConfigReconciler.ConfigReconcilePolicy,
    ): Config? {
        val entryId = exit.entryTunnelId ?: return null
        if (entryId == exit.id) {
            log.w { "Ignoring self-referential entry tunnel on ${exit.name}" }
            return null
        }
        val entry = tunnelRepository.getById(entryId)
        if (entry == null) {
            log.w { "Entry tunnel id=$entryId missing for ${exit.name}; starting one-hop" }
            return null
        }
        return runCatching {
            var outer = AmneziaConfigNormalizer.ensureAmneziaCompatibility(entry.getConfig())
            // Core merges the entry's excluded apps into the VPN's app list, so a global app
            // list replaces the entry's too
            if (policy.amnezia || policy.splitTunnel) {
                outer =
                    ConfigReconciler.reconcileConfig(
                        outer,
                        globalConfig,
                        ConfigReconciler.ConfigReconcilePolicy(
                            dns = false,
                            splitTunnel = policy.splitTunnel,
                            amnezia = policy.amnezia,
                        ),
                    )
            }
            outer
        }
            .onFailure {
                log.e(it) { "Failed to load entry tunnel ${entry.name} for ${exit.name}" }
            }
            .getOrNull()
    }

    suspend fun restartActiveTunnels() = tunnelMutex.withLock {
        val configs =
            backendStatus.value.activeTunnels.keys.mapNotNull { tunnelRepository.getById(it) }
        if (configs.isEmpty()) return@withLock
        stopActiveTunnelsInternal(TunnelActionSource.USER, persistLastActive = true, handOff = true)
        configs.forEach { startTunnelInternal(it, TunnelActionSource.USER) }
    }

    /**
     * Turns the kill switch on or off, or rebuilds its interface for new settings. Running tunnels
     * keep going, moved behind it or out from it by the backend.
     */
    // Not cancellable so leaving the screen mid rebuild can't leave the kill switch half applied
    suspend fun applyKillSwitch(settings: LockdownSettings): Result<Unit> =
        withContext(NonCancellable) {
            tunnelMutex.withLock {
                tunnelProvider.applyKillSwitch(settings).onFailure {
                    log.e(it) { "Failed to apply the kill switch settings" }
                }
            }
        }

    suspend fun toggleTunnel(
        tunnelConfig: TunnelConfig,
        source: TunnelActionSource = TunnelActionSource.USER,
    ) = tunnelMutex.withLock {
        if (source == TunnelActionSource.USER) {
            markUserOverride()
        }

        val isActive =
            tunnelProvider.backendStatus.value.activeTunnels.keys.contains(tunnelConfig.id)
        if (isActive) {
            stopTunnelInternal(tunnelConfig.id, source)
            return@withLock
        }
        startTunnelInternal(tunnelConfig, source)
    }

    // for quick settings tile
    suspend fun toggleActiveTunnels(source: TunnelActionSource = TunnelActionSource.USER) =
        tunnelMutex.withLock {
            // A cold start from the tile has no status yet and would start instead of stop
            bootstrapCoordinator.isReady.first { it }
            if (source == TunnelActionSource.USER) {
                markUserOverride()
            }

            val active = tunnelProvider.backendStatus.value.activeTunnels
            if (active.isNotEmpty()) {
                active.keys.forEach { id ->
                    _actions.emit(TunnelActionEvent.Stopped(tunnelId = id, source = source))
                }

                stopActiveTunnelsInternal(source, persistLastActive = true)
                return@withLock
            }

            quickStartTunnels().forEach { startTunnelInternal(it, source) }
        }

    suspend fun quickStart(source: TunnelActionSource = TunnelActionSource.USER) =
        tunnelMutex.withLock {
            bootstrapCoordinator.isReady.first { it }
            if (tunnelProvider.backendStatus.value.activeTunnels.isNotEmpty()) return@withLock
            if (source == TunnelActionSource.USER) {
                markUserOverride()
            }
            quickStartTunnels().forEach { startTunnelInternal(it, source) }
        }

    suspend fun quickStartTunnels(): List<TunnelConfig> =
        appStateRepository
            .getLastUsedTunnelIds()
            .mapNotNull { tunnelRepository.getById(it) }
            .ifEmpty { listOfNotNull(tunnelRepository.getDefaultTunnel()) }

    private suspend fun stopTunnelInternal(id: Int, source: TunnelActionSource) {
        val active = backendStatus.value.activeTunnels
        val isLastProxyTunnel =
            active[id]?.mode is BackendMode.Proxy &&
                active.none { [otherId, tunnel] ->
                    otherId != id && tunnel.mode is BackendMode.Proxy
                }
        if (isLastProxyTunnel) adGuardAutomation.beforeProxyStop()
        tunnelProvider
            .stopTunnel(id)
            .onSuccess {
                _actions.emit(TunnelActionEvent.Stopped(tunnelId = id, source = source))
                replaceLastActiveTunnelIds(
                    tunnelProvider.backendStatus.value.activeTunnels.keys - id,
                )
            }
            .onFailure { _errors.emit(TunnelErrorEvent.from(it, id)) }
    }

    /**
     * [handOff] means a start follows right away, so AdGuard keeps pointing at the proxy instead of
     * sending traffic outside the tunnel for a moment.
     */
    private suspend fun stopActiveTunnelsInternal(
        source: TunnelActionSource = TunnelActionSource.USER,
        persistLastActive: Boolean,
        handOff: Boolean = false,
    ) {
        val active = tunnelProvider.backendStatus.value.activeTunnels
        if (!handOff && tunnelProvider.backendStatus.value.hasProxyTunnel()) {
            adGuardAutomation.beforeProxyStop()
        }

        active.keys.forEach { id ->
            _actions.emit(TunnelActionEvent.Stopped(tunnelId = id, source = source))
        }

        tunnelProvider.stopActiveTunnels()
        if (persistLastActive) {
            replaceLastActiveTunnelIds(emptySet())
        }
    }

    private suspend fun replaceLastActiveTunnelIds(ids: Set<Int>) {
        if (ids.isEmpty()) {
            appStateRepository.clearLastActiveTunnelIds()
        } else {
            appStateRepository.setLastActiveTunnelIds(ids.toList())
            appStateRepository.setLastUsedTunnelIds(ids.toList())
        }
    }
}
