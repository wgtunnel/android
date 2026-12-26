package com.zaneschepke.wireguardautotunnel.core.lock

import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod

enum class AppLockChange {
    TURN_OFF,
    USE_PIN,
    USE_DEVICE_LOCK,
    UNLOCK_QUICK_CONTROLS,
}

data class LockConfirmation(val change: AppLockChange, val method: AppLockMethod)
