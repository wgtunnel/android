package com.zaneschepke.wireguardautotunnel.domain.model

import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode

data class GeneralSettings(
    val id: Int = 0,
    val tunnelMode: TunnelMode = TunnelMode.fromValue(0),
    val isMultiTunnelEnabled: Boolean = false,
    val isGlobalSplitTunnelEnabled: Boolean = false,
    val isGlobalAmneziaEnabled: Boolean = false,
    val strictSplitTunnelEnabled: Boolean = false,
    val tunnelScriptingEnabled: Boolean = false,
    val packetTtl: Int? = null,
)
