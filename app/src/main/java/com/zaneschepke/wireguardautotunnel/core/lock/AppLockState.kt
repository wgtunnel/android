package com.zaneschepke.wireguardautotunnel.core.lock

import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod
import com.zaneschepke.wireguardautotunnel.domain.model.SecuritySettings

data class AppLockState(
    val enabled: Boolean = false,
    val method: AppLockMethod = AppLockMethod.PIN,
    val lockQuickControls: Boolean = true,
    val deviceLockAvailable: Boolean = false,
) {
    /**
     * The method that locks the app, or null when app lock is off. Device lock that the device can
     * no longer provide due to the user removing it from their own leaves the app unlocked
     */
    val activeMethod: AppLockMethod?
        get() =
            when {
                !enabled -> null
                method == AppLockMethod.DEVICE && !deviceLockAvailable -> null
                else -> method
            }

    /** The method chosen in settings, or null when app lock is off */
    val selectedMethod: AppLockMethod?
        get() = if (enabled) method else null

    val quickControlsLocked: Boolean
        get() = activeMethod != null && lockQuickControls

    /** Device lock is chosen, but the device no longer has a screen lock */
    val deviceLockMissing: Boolean
        get() = enabled && method == AppLockMethod.DEVICE && !deviceLockAvailable

    companion object {
        fun from(settings: SecuritySettings, deviceLockAvailable: Boolean) =
            AppLockState(
                enabled = settings.isAppLockEnabled,
                method = settings.appLockMethod,
                lockQuickControls = settings.lockQuickControls,
                deviceLockAvailable = deviceLockAvailable,
            )
    }
}
