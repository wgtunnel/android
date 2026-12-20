package com.zaneschepke.wireguardautotunnel.core.tunnel

import com.wgtunnel.backend.Backend
import com.wgtunnel.backend.Tunnel
import com.wgtunnel.backend.model.BackendMode
import com.wgtunnel.backend.model.dns.TunnelDnsConfig
import com.wgtunnel.backend.state.BackendStatus
import com.wgtunnel.parser.Config
import com.zaneschepke.wireguardautotunnel.BuildConfig
import com.zaneschepke.wireguardautotunnel.domain.model.LockdownSettings
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.util.Constants
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.plus

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalAtomicApi::class)
class TunnelBackendProvider(
    private val backend: Backend,
    private val settingsRepository: GeneralSettingRepository,
    applicationScope: CoroutineScope,
    ioDispatcher: CoroutineDispatcher,
) : TunnelProvider {

    override val backendStatus: StateFlow<BackendStatus> =
        backend.status.stateIn(
            scope = applicationScope.plus(ioDispatcher),
            started = SharingStarted.Eagerly,
            initialValue = BackendStatus(),
        )

    override val events = backend.events

    override suspend fun startTunnel(
        tunnel: Tunnel,
        mode: BackendMode,
        tunnelDnsConfig: TunnelDnsConfig?,
        outerConfig: Config?,
    ): Result<Unit> {
        // Read at start, so a restart always picks up a TTL that was just saved
        backend.setPacketTtl(
            if (BuildConfig.FLAVOR == Constants.GOOGLE_PLAY_FLAVOR) null
            else settingsRepository.getGeneralSettings().packetTtl,
        )
        return backend.start(
            tunnel = tunnel,
            mode = mode,
            tunnelDnsConfig = tunnelDnsConfig,
            outerConfig = outerConfig,
        )
    }

    override suspend fun stopTunnel(tunnelId: Int): Result<Unit> {
        return backend.stop(tunnelId)
    }

    override suspend fun stopActiveTunnels(): Result<Unit> {
        return backend.stopAllActiveTunnels()
    }

    override suspend fun applyKillSwitch(settings: LockdownSettings): Result<Unit> {
        if (!settings.enabled) return backend.disableKillSwitch()
        return backend.setAllowedLocalNetworks(settings.localNetworks()).mapCatching {
            backend.setKillSwitch(settings.toKillSwitchConfig()).getOrThrow()
        }
    }

    override suspend fun disableKillSwitch(): Result<Unit> {
        return backend.disableKillSwitch()
    }

    override suspend fun updateTunnel(tunnel: Tunnel): Result<Unit> {
        return backend.updateTunnel(tunnel)
    }
}
