package com.zaneschepke.wireguardautotunnel.service.autotunnel

import co.touchlab.kermit.Logger
import com.wgtunnel.backend.autotunnel.AutoTunnelHost
import com.wgtunnel.backend.autotunnel.TunnelActions
import com.wgtunnel.backend.event.TunnelEvent
import com.zaneschepke.wireguardautotunnel.core.orchestration.TunnelCoordinator
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelActionSource
import com.zaneschepke.wireguardautotunnel.domain.repository.TunnelRepository

private val log = Logger.withTag("AndroidAutoTunnelHost")

class AndroidAutoTunnelHost(
    private val tunnelCoordinator: TunnelCoordinator,
    private val tunnelsRepository: TunnelRepository,
    private val autoTunnelEvents: AutoTunnelEvents,
) : AutoTunnelHost {

    override suspend fun emit(event: TunnelEvent) = autoTunnelEvents.emit(event)

    override suspend fun <T> exclusively(block: suspend (TunnelActions) -> T): T =
        tunnelCoordinator.exclusively { locked ->
            block(
                object : TunnelActions {
                    override suspend fun start(id: Long) {
                        val config = tunnelsRepository.getById(id.toInt())
                        if (config == null) {
                            log.w { "Auto tunnel wanted tunnel $id but it no longer exists" }
                            return
                        }
                        log.d { "Starting tunnel: ${config.name}" }
                        locked.start(config, TunnelActionSource.AUTO_TUNNEL)
                    }

                    override suspend fun stop(id: Long) {
                        log.d { "Stopping tunnel: $id" }
                        locked.stop(id.toInt(), TunnelActionSource.AUTO_TUNNEL)
                    }
                },
            )
        }
}
