package com.zaneschepke.wireguardautotunnel.ui.state

import com.wgtunnel.parser.ActiveConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelGroup

data class TunnelUiState(
    val tunnel: TunnelConfig? = null,
    val userTunnels: List<TunnelConfig> = emptyList(),
    val groups: List<TunnelGroup> = emptyList(),
    val isFallbackEnabled: Boolean = true,
    val isAutoTunnelEnabled: Boolean = false,
    val isSeamlessRecoveryEnabled: Boolean = true,
    val activeConfig: ActiveConfig? = null,
    val outerActiveConfig: ActiveConfig? = null,
    val lastStatsAtMs: Long = 0L,
    val appliedSplit: AppliedSplitApps? = null,
    val isLoading: Boolean = true,
)
