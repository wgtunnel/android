package com.zaneschepke.wireguardautotunnel.domain.model

import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod

data class SecuritySettings(
    val id: Int = 0,
    val isAppLockEnabled: Boolean = false,
    val screenRecordingSecurityEnabled: Boolean = true,
    val appLockMethod: AppLockMethod = AppLockMethod.PIN,
    val lockQuickControls: Boolean = true,
)
