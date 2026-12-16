package com.zaneschepke.wireguardautotunnel.viewmodel

internal data class TunnelListSummary(
    val loading: Boolean,
    val selectedTunCount: Int,
    val canMoveToGroup: Boolean,
    val isReorderMode: Boolean,
    val reorderScopeTitle: String?,
    val hasGroups: Boolean,
    val canReorder: Boolean,
    val hasActiveTunnel: Boolean,
)
