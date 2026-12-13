package com.zaneschepke.wireguardautotunnel.domain.model

data class IntegrationSettings(
    val id: Int = 0,
    val isShortcutsEnabled: Boolean = false,
    val isRestoreOnBootEnabled: Boolean = false,
    val isAlwaysOnVpnEnabled: Boolean = true,
    val isRemoteControlEnabled: Boolean = false,
    val remoteKey: String? = null,
)
