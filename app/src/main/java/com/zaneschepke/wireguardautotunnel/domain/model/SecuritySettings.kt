package com.zaneschepke.wireguardautotunnel.domain.model

data class SecuritySettings(
    val id: Int = 0,
    val isPinLockEnabled: Boolean = false,
    val screenRecordingSecurityEnabled: Boolean = true,
)
