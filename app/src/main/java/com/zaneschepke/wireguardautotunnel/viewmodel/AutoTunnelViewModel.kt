package com.zaneschepke.wireguardautotunnel.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dokar.sonner.ToastType
import com.zaneschepke.networkmonitor.ActiveNetwork
import com.zaneschepke.networkmonitor.NetworkMonitor
import com.zaneschepke.networkmonitor.StableNetworkEngine
import com.zaneschepke.networkmonitor.dns.DnsProbe
import com.zaneschepke.networkmonitor.dns.DnsProbeResult
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.detection.WifiDetectionAccess
import com.zaneschepke.wireguardautotunnel.core.orchestration.AutoTunnelCoordinator
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import com.zaneschepke.wireguardautotunnel.domain.model.HomeDnsTarget
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.repository.AppStateRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.AutoTunnelSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GlobalEffectRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.GlobalSideEffect
import com.zaneschepke.wireguardautotunnel.domain.sideeffect.NotificationPendingAction
import com.zaneschepke.wireguardautotunnel.domain.state.ShizukuStatus
import com.zaneschepke.wireguardautotunnel.service.ServiceManager
import com.zaneschepke.wireguardautotunnel.service.autotunnel.AutoTunnelStateHolder
import com.zaneschepke.wireguardautotunnel.ui.screens.autotunnel.AutoTunnelScreenSideEffect
import com.zaneschepke.wireguardautotunnel.ui.state.AutoTunnelUiState
import com.zaneschepke.wireguardautotunnel.ui.state.HomeDnsTest
import com.zaneschepke.wireguardautotunnel.util.BssidUtils.isValidBssidPattern
import com.zaneschepke.wireguardautotunnel.util.BssidUtils.normalizeBssid
import com.zaneschepke.wireguardautotunnel.util.StringValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import org.orbitmvi.orbit.OrbitContainerHost
import org.orbitmvi.orbit.viewmodel.orbitContainer

class AutoTunnelViewModel(
    private val autoTunnelRepository: AutoTunnelSettingsRepository,
    private val serviceManager: ServiceManager,
    private val stableNetworkEngine: StableNetworkEngine,
    private val networkMonitor: NetworkMonitor,
    private val globalEffectRepository: GlobalEffectRepository,
    private val autoTunnelCoordinator: AutoTunnelCoordinator,
    private val tunnelsRepository: TunnelRepository,
    private val autoTunnelStateHolder: AutoTunnelStateHolder,
    private val appStateRepository: AppStateRepository,
    private val detectionAccess: WifiDetectionAccess,
    private val dnsProbe: DnsProbe,
) :
    OrbitContainerHost<AutoTunnelUiState, AutoTunnelUiState, AutoTunnelScreenSideEffect>,
    ViewModel() {

    init {
        networkMonitor.checkPermissionsAndUpdateState()
    }

    override val container =
        orbitContainer<AutoTunnelUiState, AutoTunnelScreenSideEffect>(
            AutoTunnelUiState(),
            buildSettings = { repeatOnSubscribedStopTimeout = 5000L },
        ) {
            intent {
                combine(
                        stableNetworkEngine.stableState.mapNotNull { it?.state },
                        autoTunnelRepository.flow,
                        tunnelsRepository.userTunnelsFlow,
                        autoTunnelStateHolder.active,
                        combine(detectionAccess.shizuku, detectionAccess.rootGranted, ::Pair),
                    ) { connectivity, autoTunnel, tunnels, active, [shizuku, rootGranted] ->
                        state.copy(
                            shizukuStatus = shizuku,
                            rootGranted = rootGranted,
                            autoTunnelActive = active,
                            connectivityState = connectivity,
                            autoTunnelSettings = autoTunnel,
                            tunnels = tunnels,
                            isLoading = false,
                        )
                    }
                    .collect { reduce { it } }
            }
        }

    suspend fun postSideEffect(globalSideEffect: GlobalSideEffect) {
        globalEffectRepository.post(globalSideEffect)
    }

    fun toggleAutoTunnel(tunnelMode: TunnelMode) = intent {
        if (!state.autoTunnelActive) {
            when (tunnelMode) {
                TunnelMode.VPN ->
                    if (!serviceManager.hasVpnPermission())
                        return@intent postSideEffect(
                            GlobalSideEffect.RequestVpnPermission(TunnelMode.VPN, null),
                        )

                else -> Unit
            }
            if (
                !serviceManager.hasNotificationPermission() &&
                    !appStateRepository.isNotificationPermissionRequested()
            ) {
                appStateRepository.setNotificationPermissionRequested(true)
                return@intent postSideEffect(
                    GlobalSideEffect.RequestNotificationPermission(
                        NotificationPendingAction.ToggleAutoTunnel,
                    ),
                )
            }
        }
        autoTunnelCoordinator.toggle()
    }

    val wildcardEnabled: Boolean
        get() = container.stateFlow.value.autoTunnelSettings.isWildcardsEnabled

    val ssidHints: List<String>
        get() =
            if (wildcardEnabled) {
                listOf("Office_WiFi", "Home*", "*Guest*", "!Hotel_WiFi", "Cafe?", "\\(Office\\) 5G")
            } else {
                listOf("Home_WiFi")
            }

    val bssidHints: List<String>
        get() =
            if (wildcardEnabled) {
                listOf("AA:BB:CC:DD:EE:FF", "AA:BB:CC:*", "!AA:BB:CC:DD:EE:FF")
            } else {
                listOf("AA:BB:CC:DD:EE:FF")
            }

    fun setAutoTunnelOnWifiEnabled(to: Boolean) = intent {
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(isTunnelOnWifiEnabled = to))
    }

    fun setWildcardsEnabled(to: Boolean) = intent {
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(isWildcardsEnabled = to))
    }

    fun setStopOnNoInternetEnabled(to: Boolean) = intent {
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(isStopOnNoInternetEnabled = to))
    }

    fun saveTrustedNetworkName(name: String) = intent {
        if (name.isEmpty()) return@intent
        val trimmed = name.trim()
        if (state.autoTunnelSettings.trustedNetworkSSIDs.contains(name)) {
            return@intent postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.network_name_in_use),
                    ToastType.Error,
                ),
            )
        }
        setTrustedNetworkNames(
            (state.autoTunnelSettings.trustedNetworkSSIDs + trimmed).toMutableList(),
        )
        postSideEffect(AutoTunnelScreenSideEffect.SSID_SAVED)
    }

    fun setTrustedNetworkNames(to: List<String>) = intent {
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(trustedNetworkSSIDs = to))
    }

    fun removeTrustedNetworkName(name: String) = intent {
        setTrustedNetworkNames(
            (state.autoTunnelSettings.trustedNetworkSSIDs - name).toMutableList(),
        )
    }

    fun setTunnelOnCellular(to: Boolean) = intent {
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(isTunnelOnMobileDataEnabled = to))
    }

    fun setTunnelOnEthernet(to: Boolean) = intent {
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(isTunnelOnEthernetEnabled = to))
    }

    fun setStartAtBoot(to: Boolean) = intent {
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(startOnBoot = to))
    }

    fun saveTrustedBssid(bssid: String) = intent {
        if (bssid.isBlank()) return@intent

        val normalized = normalizeBssid(bssid)

        if (!isValidBssidPattern(normalized)) {
            return@intent postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.invalid_bssid_format),
                    ToastType.Error,
                ),
            )
        }

        val current = state.autoTunnelSettings.trustedNetworkBSSIDs

        if (current.contains(normalized)) {
            return@intent postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.bssid_in_use),
                    ToastType.Error,
                ),
            )
        }

        setTrustedNetworkBSSIDs(current + normalized)
        postSideEffect(AutoTunnelScreenSideEffect.BSSID_SAVED)
    }

    fun setTrustedNetworkBSSIDs(to: List<String>) = intent {
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(trustedNetworkBSSIDs = to))
    }

    fun removeTrustedBssid(bssid: String) = intent {
        val current = state.autoTunnelSettings.trustedNetworkBSSIDs
        setTrustedNetworkBSSIDs(current - bssid)
    }

    fun saveTunnelNetwork(tunnel: TunnelConfig, ssid: String) = intent {
        if (ssid.isBlank()) return@intent

        val trimmed = ssid.trim()

        val alreadyExists = state.tunnels.any { t -> t.tunnelNetworks.contains(trimmed) }

        if (alreadyExists) {
            return@intent postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.network_name_in_use),
                    ToastType.Error,
                ),
            )
        }

        tunnelsRepository.save(
            tunnel.copy(
                tunnelNetworks = tunnel.tunnelNetworks.toMutableList().apply { add(trimmed) },
            ),
        )
        postSideEffect(AutoTunnelScreenSideEffect.SSID_SAVED)
    }

    fun saveTunnelBSSID(tunnel: TunnelConfig, bssid: String) = intent {
        if (bssid.isBlank()) return@intent

        val normalized = normalizeBssid(bssid)

        if (!isValidBssidPattern(normalized)) {
            return@intent postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.invalid_bssid_format),
                    ToastType.Error,
                ),
            )
        }

        val alreadyExists = state.tunnels.any { t -> t.tunnelBSSIDs.contains(normalized) }

        if (alreadyExists) {
            return@intent postSideEffect(
                GlobalSideEffect.Snackbar(
                    StringValue.StringResource(R.string.bssid_in_use),
                    ToastType.Error,
                ),
            )
        }

        tunnelsRepository.save(
            tunnel.copy(
                tunnelBSSIDs = tunnel.tunnelBSSIDs.toMutableList().apply { add(normalized) },
            ),
        )
        postSideEffect(AutoTunnelScreenSideEffect.BSSID_SAVED)
    }

    fun setDisabledOnCaptivePortal(enabled: Boolean) = intent {
        autoTunnelRepository.updateDisableOnCaptivePortal(enabled)
    }

    fun setWifiWithoutInternetAsMobile(enabled: Boolean) = intent {
        autoTunnelRepository.updateWifiWithoutInternetAsMobile(enabled)
    }

    fun setWifiStopDelay(seconds: Int) = intent {
        autoTunnelRepository.updateWifiStopDelay(seconds)
    }

    fun setAndroidAutoSettle(enabled: Boolean) = intent {
        autoTunnelRepository.updateAndroidAutoSettle(enabled)
    }

    fun setRespectOtherVpn(enabled: Boolean) = intent {
        autoTunnelRepository.updateRespectOtherVpn(enabled)
    }

    fun setTunnelFallback(enabled: Boolean) = intent {
        autoTunnelRepository.updateTunnelFallback(enabled)
    }

    fun removeTunnelNetwork(tunnel: TunnelConfig, ssid: String) = intent {
        tunnelsRepository.save(
            tunnel.copy(
                tunnelNetworks = tunnel.tunnelNetworks.toMutableList().apply { remove(ssid) },
            ),
        )
    }

    fun removeTunnelBSSID(tunnel: TunnelConfig, bssid: String) = intent {
        tunnelsRepository.save(
            tunnel.copy(tunnelBSSIDs = tunnel.tunnelBSSIDs.toMutableList().apply { remove(bssid) }),
        )
    }

    fun setWifiDetectionMethod(method: WifiDetectionMethod) = intent {
        when (method) {
            WifiDetectionMethod.ROOT -> {
                if (!detectionAccess.requestRoot()) {
                    return@intent snackbar(R.string.error_root_denied, ToastType.Error)
                }
                snackbar(R.string.root_accepted, ToastType.Success)
            }
            WifiDetectionMethod.SHIZUKU -> {
                if (detectionAccess.shizuku.value == ShizukuStatus.NOT_RUNNING) {
                    return@intent snackbar(R.string.shizuku_not_detected, ToastType.Error)
                }
                if (!detectionAccess.requestShizuku()) {
                    return@intent snackbar(R.string.shizuku_permission_denied, ToastType.Error)
                }
            }
            WifiDetectionMethod.DEFAULT,
            WifiDetectionMethod.LEGACY -> {
                if (state.connectivityState?.locationPermissionsGranted == false) {
                    postSideEffect(AutoTunnelScreenSideEffect.LOCATION_NEEDED)
                }
            }
            // Picked by saving its settings, as it can't work without them
            WifiDetectionMethod.DNS -> return@intent
        }
        autoTunnelRepository.upsert(state.autoTunnelSettings.copy(wifiDetectionMethod = method))
    }

    private val _homeDnsTest = MutableStateFlow<HomeDnsTest?>(null)
    val homeDnsTest: StateFlow<HomeDnsTest?> = _homeDnsTest.asStateFlow()
    private var homeDnsTestJob: Job? = null

    /** Checks the current Wi-Fi without saving anything */
    fun testHomeDns(target: HomeDnsTarget) {
        homeDnsTestJob?.cancel()
        homeDnsTestJob = viewModelScope.launch {
            val network =
                (stableNetworkEngine.stableState.value?.state?.activeNetwork as? ActiveNetwork.Wifi)
                    ?.network
            if (network == null) {
                _homeDnsTest.value = HomeDnsTest.NO_WIFI
                return@launch
            }
            _homeDnsTest.value = HomeDnsTest.RUNNING
            _homeDnsTest.value =
                when (dnsProbe.probe(network, target.hostname, target.address)) {
                    DnsProbeResult.MATCH -> HomeDnsTest.HOME
                    DnsProbeResult.MISMATCH -> HomeDnsTest.OTHER_ANSWER
                    DnsProbeResult.ERROR,
                    DnsProbeResult.TIMEOUT -> HomeDnsTest.NO_ANSWER
                }
        }
    }

    fun clearHomeDnsTest() {
        homeDnsTestJob?.cancel()
        _homeDnsTest.value = null
    }

    fun saveHomeDns(target: HomeDnsTarget) = intent {
        autoTunnelRepository.useHomeDns(
            target.hostname,
            target.address.hostAddress.orEmpty(),
        )
        postSideEffect(AutoTunnelScreenSideEffect.HOME_DNS_SAVED)
    }

    fun refreshDetection() {
        networkMonitor.checkPermissionsAndUpdateState()
    }

    private suspend fun snackbar(message: Int, type: ToastType) {
        postSideEffect(GlobalSideEffect.Snackbar(StringValue.StringResource(message), type))
    }
}
