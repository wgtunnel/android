package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.picker

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hands a picked tunnel back to the screen that opened the picker, for kinds that return a choice
 * instead of saving it. Held until that screen consumes it, as it isn't composed while the picker
 * is on top.
 */
class TunnelPickResults {
    data class Pick(val kind: TunnelPickerKind, val tunnelId: Int)

    private val _pick = MutableStateFlow<Pick?>(null)
    val pick: StateFlow<Pick?> = _pick.asStateFlow()

    fun post(kind: TunnelPickerKind, tunnelId: Int) {
        _pick.value = Pick(kind, tunnelId)
    }

    /** The picked tunnel for [kind], once. */
    fun consume(kind: TunnelPickerKind): Int? {
        val current = _pick.value?.takeIf { it.kind == kind } ?: return null
        _pick.compareAndSet(current, null)
        return current.tunnelId
    }
}
