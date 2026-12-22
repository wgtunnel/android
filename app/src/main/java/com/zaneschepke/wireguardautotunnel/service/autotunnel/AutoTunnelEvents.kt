package com.zaneschepke.wireguardautotunnel.service.autotunnel

import com.wgtunnel.backend.event.TunnelEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class AutoTunnelEvents {
    private val _events = MutableSharedFlow<TunnelEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<TunnelEvent> = _events.asSharedFlow()

    suspend fun emit(event: TunnelEvent) = _events.emit(event)
}
