package com.zaneschepke.wireguardautotunnel.service.autotunnel

import android.content.Intent
import android.net.Network
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import co.touchlab.kermit.Logger
import com.wgtunnel.backend.Backend
import com.wgtunnel.backend.autotunnel.AutoTunnelReconciler
import com.wgtunnel.backend.model.BackendMode
import com.wgtunnel.backend.state.BackendStatus
import com.zaneschepke.networkmonitor.ActiveNetwork
import com.zaneschepke.networkmonitor.AndroidNetworkMonitor
import com.zaneschepke.networkmonitor.StableNetworkEngine
import com.zaneschepke.networkmonitor.VpnState
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.di.Dispatcher
import com.zaneschepke.wireguardautotunnel.domain.enums.NotificationAction
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.model.AutoTunnelSettings
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.repository.AutoTunnelSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.state.AutoTunnelState
import com.zaneschepke.wireguardautotunnel.domain.state.toDomain
import com.zaneschepke.wireguardautotunnel.notification.AndroidNotificationService
import com.zaneschepke.wireguardautotunnel.notification.NotificationService
import com.zaneschepke.wireguardautotunnel.service.tile.AutoTunnelTileRefresher
import com.zaneschepke.wireguardautotunnel.util.Constants
import com.zaneschepke.wireguardautotunnel.util.extensions.debounceFalling
import com.zaneschepke.wireguardautotunnel.util.extensions.settle
import com.zaneschepke.wireguardautotunnel.util.extensions.to
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import org.koin.android.ext.android.inject
import org.koin.core.qualifier.named

private val log = Logger.withTag("AutoTunnelService")

class AutoTunnelService : LifecycleService() {

    private val networkEngine: StableNetworkEngine by inject()

    private val notificationService: NotificationService by inject()

    private val ioDispatcher: CoroutineDispatcher by inject(named(Dispatcher.IO))

    private val stateHolder: AutoTunnelStateHolder by inject()

    private val autoTunnelRepository: AutoTunnelSettingsRepository by inject()
    private val settingsRepository: GeneralSettingRepository by inject()
    private val tunnelsRepository: TunnelRepository by inject()
    private val tunnelCoordinator: TunnelCoordinator by inject()
    private val backend: Backend by inject()
    private val autoTunnelEvents: AutoTunnelEvents by inject()

    // Kept out of the network flow, so a VPN change never restarts its settle. Shared, as the auto
    // tunnel state has more than one collector.
    private val otherVpnActive: Flow<Boolean> by lazy {
        combine(networkEngine.stableState.map { it?.state?.vpnState }, backend.status) {
                vpnState,
                status ->
                vpnState to status
            }
            .scan(VpnOwnership()) { ownership, pair -> ownership.next(pair.first, pair.second) }
            .drop(1)
            .map { it.otherActive }
            .distinctUntilChanged()
            .onEach { log.i { "Another VPN connected: $it" } }
            .shareIn(lifecycleScope, SharingStarted.WhileSubscribed(), replay = 1)
    }

    private val reconciler by lazy {
        AutoTunnelReconciler(
            scope = CoroutineScope(lifecycleScope.coroutineContext + ioDispatcher),
            status = backend.status,
            host = AndroidAutoTunnelHost(tunnelCoordinator, tunnelsRepository, autoTunnelEvents),
            startupSettle = STARTUP_SETTLE_MS.milliseconds,
        )
    }

    private data class PermissionWarningState(
        val detectionMethod: AndroidNetworkMonitor.WifiDetectionMethod,
        val locationServicesEnabled: Boolean,
        val locationPermissionsEnabled: Boolean,
        val ssidReadRequired: Boolean,
    )

    private val androidAutoProjecting: Flow<Boolean> by lazy {
        AndroidAutoConnection.projecting(this)
            .onEach { log.i { "Android Auto projecting: $it" } }
            .shareIn(lifecycleScope, SharingStarted.WhileSubscribed(), replay = 1)
    }

    private val autoTunnelStateFlow: Flow<AutoTunnelState> by lazy {
        // Some head units drop and rejoin their Wi-Fi repeatedly, and each tunnel change can
        // restart Android Auto, so network changes must hold longer while it is connected
        val settleLonger =
            combine(
                    androidAutoProjecting,
                    autoTunnelRepository.flow.map { it.isAndroidAutoSettleEnabled },
                ) { projecting, enabled ->
                    projecting && enabled
                }
                .distinctUntilChanged()

        // Add stabilization to network identity
        val networkFlow =
            networkEngine.stableState
                .mapNotNull { it?.state?.toDomain() }
                .settle(
                    NETWORK_IDENTITY_SETTLE_MS.milliseconds,
                    ANDROID_AUTO_SETTLE_MS.milliseconds,
                    settleLonger,
                )

        val settingsFlow = combineSettings()

        // Detected captive portal state is trusted immediately, but cleared state
        // is only trusted once it's held for CAPTIVE_PORTAL_CLEAR_CONFIRM_MS without a change
        // to prevent flapping on flaky networks.
        val confirmedCaptivePortalFlow =
            networkFlow
                .map {
                    (it.activeNetwork as? ActiveNetwork.Wifi)?.requiresCaptivePortalLogin == true
                }
                .distinctUntilChanged()
                .debounceFalling(CAPTIVE_PORTAL_CLEAR_CONFIRM_MS.milliseconds)

        // Having a usable network is believed immediately, but losing it is only believed once
        // it's held false for NO_INTERNET_CONFIRM_MS without recovering as Android's connectivity
        // validation can flap for an extended period during network transitions
        val confirmedHasUsableNetworkFlow =
            networkFlow
                .map { it.hasUsableNetwork }
                .distinctUntilChanged()
                .debounceFalling(NO_INTERNET_CONFIRM_MS.milliseconds)

        combine(
                networkFlow,
                settingsFlow,
                confirmedCaptivePortalFlow,
                confirmedHasUsableNetworkFlow,
                otherVpnActive,
            ) {
                network,
                (val first, val second, val third),
                confirmedCaptivePortal,
                confirmedHasUsableNetwork,
                otherVpn ->
                AutoTunnelState(
                    networkState = network,
                    settings = second,
                    tunnelMode = first,
                    tunnels = third,
                    confirmedCaptivePortal = confirmedCaptivePortal,
                    confirmedHasUsableNetwork = confirmedHasUsableNetwork,
                    otherVpnActive = otherVpn,
                )
            }
            .distinctUntilChanged()
    }

    override fun onCreate() {
        super.onCreate()
        stateHolder.setActive(true)
        launchWatcherNotification()
        observeActiveState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        log.d { "onStartCommand executed with startId: $startId" }
        start()
        return START_STICKY
    }

    fun start() {
        stateHolder.setActive(true)
        AutoTunnelTileRefresher.refresh(this)
        launchWatcherNotification()
    }

    private fun observeActiveState() =
        lifecycleScope.launch(ioDispatcher) {
            stateHolder.active.collectLatest { isActive ->
                if (!isActive) return@collectLatest
                supervisorScope {
                    launch { runReconciler() }
                    launch { runLocationPermissionsNotificationJob() }
                }
            }
        }

    fun stop() {
        stateHolder.setActive(false)
        stopSelf()
    }

    override fun onDestroy() {
        reconciler.stop()
        tunnelCoordinator.userOverrideListener = null
        stateHolder.vpnRevokedListener = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stateHolder.setActive(false)
        AutoTunnelTileRefresher.refresh(this)
        super.onDestroy()
    }

    private suspend fun runReconciler() {
        // The wait is unbounded and the reconciler's actions are not cancellable, so it goes first
        tunnelCoordinator.awaitReady()
        tunnelCoordinator.userOverrideListener = { reconciler.notifyUserOverride() }
        stateHolder.vpnRevokedListener = { reconciler.notifyVpnRevoked() }
        reconciler.start(autoTunnelStateFlow.map { it.toCore() })
        try {
            awaitCancellation()
        } finally {
            reconciler.stop()
            tunnelCoordinator.userOverrideListener = null
            stateHolder.vpnRevokedListener = null
        }
    }

    private fun launchWatcherNotification(
        description: String = getString(R.string.monitoring_state_changes),
    ) {
        val notification =
            notificationService.createNotification(
                AndroidNotificationService.NotificationChannels.AutoTunnel,
                title = getString(R.string.auto_tunnel_title),
                description = description,
                actions =
                    listOf(
                        notificationService.createNotificationAction(
                            NotificationAction.AUTO_TUNNEL_OFF,
                        ),
                    ),
                onGoing = true,
                groupKey = NotificationService.AUTO_TUNNEL_GROUP_KEY,
                isGroupSummary = true,
            )
        ServiceCompat.startForeground(
            this,
            NotificationService.AUTO_TUNNEL_NOTIFICATION_ID,
            notification,
            Constants.SPECIAL_USE_SERVICE_TYPE_ID,
        )
    }

    private fun combineSettings():
        Flow<Triple<TunnelMode, AutoTunnelSettings, List<TunnelConfig>>> {
        return combine(
                settingsRepository.flow.map { it.tunnelMode }.distinctUntilChanged(),
                autoTunnelRepository.flow,
                tunnelsRepository.userTunnelsFlow,
            ) { appMode, autoTunnel, tunnels ->
                Triple(appMode, autoTunnel, tunnels)
            }
            .distinctUntilChanged()
    }

    private suspend fun runLocationPermissionsNotificationJob() {
        autoTunnelStateFlow
            .map { (val networkState, val settings, val tunnels) ->
                PermissionWarningState(
                    detectionMethod = settings.wifiDetectionMethod.to(),
                    locationServicesEnabled = networkState.locationServicesEnabled,
                    locationPermissionsEnabled = networkState.locationPermissionGranted,
                    ssidReadRequired =
                        tunnels.any { it.tunnelNetworks.isNotEmpty() } ||
                            settings.trustedNetworkSSIDs.isNotEmpty(),
                )
            }
            .distinctUntilChanged()
            .collect {
                (
                    val wifiMode = detectionMethod,
                    val locationServicesEnabled,
                    val locationPermissionsEnabled,
                    val ssidReadRequired) ->
                if (
                    wifiMode == AndroidNetworkMonitor.WifiDetectionMethod.DEFAULT ||
                        wifiMode == AndroidNetworkMonitor.WifiDetectionMethod.LEGACY
                ) {

                    if (!ssidReadRequired) {
                        notificationService.remove(
                            NotificationService.AUTO_TUNNEL_LOCATION_SERVICES_ID,
                        )
                        notificationService.remove(
                            NotificationService.AUTO_TUNNEL_LOCATION_PERMISSION_ID,
                        )
                        return@collect
                    }

                    if (!locationPermissionsEnabled) {
                        val notification =
                            notificationService.createNotification(
                                AndroidNotificationService.NotificationChannels.AutoTunnel,
                                title = getString(R.string.warning),
                                description = getString(R.string.location_permissions_missing),
                            )

                        notificationService.show(
                            NotificationService.AUTO_TUNNEL_LOCATION_PERMISSION_ID,
                            notification,
                        )
                    } else {
                        notificationService.remove(
                            NotificationService.AUTO_TUNNEL_LOCATION_PERMISSION_ID,
                        )
                    }

                    if (!locationServicesEnabled) {
                        val notification =
                            notificationService.createNotification(
                                AndroidNotificationService.NotificationChannels.AutoTunnel,
                                title = getString(R.string.warning),
                                description = getString(R.string.location_services_not_detected),
                            )

                        notificationService.show(
                            NotificationService.AUTO_TUNNEL_LOCATION_SERVICES_ID,
                            notification,
                        )
                    } else {
                        notificationService.remove(
                            NotificationService.AUTO_TUNNEL_LOCATION_SERVICES_ID,
                        )
                    }
                }
            }
    }

    /**
     * Below Android 11 a VPN's owner isn't shown. VPN networks that were up while we ran a VPN
     * tunnel or the kill switch are taken as ours, so our own VPN going down after a revoke isn't
     * mistaken for another app's.
     */
    private data class VpnOwnership(
        val ours: Set<Network> = emptySet(),
        val otherActive: Boolean = false,
    ) {
        fun next(vpnState: VpnState?, status: BackendStatus): VpnOwnership {
            if (vpnState !is VpnState.Active) return VpnOwnership()
            vpnState.isOtherApp?.let {
                return VpnOwnership(otherActive = it)
            }
            val running =
                status.killSwitch.enabled ||
                    status.activeTunnels.values.any { it.mode is BackendMode.Vpn }
            val known = if (running) ours + vpnState.networks else ours
            val stillUp = known intersect vpnState.networks
            return VpnOwnership(stillUp, otherActive = (vpnState.networks - stillUp).isNotEmpty())
        }
    }

    companion object {
        private const val CAPTIVE_PORTAL_CLEAR_CONFIRM_MS = 8_000L
        private const val NO_INTERNET_CONFIRM_MS = 8_000L
        private const val STARTUP_SETTLE_MS = 2_000L
        private const val NETWORK_IDENTITY_SETTLE_MS = 500L
        private const val ANDROID_AUTO_SETTLE_MS = 30_000L
    }
}
