package com.zaneschepke.wireguardautotunnel.core.lock

import android.content.Context
import android.os.SystemClock
import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod
import com.zaneschepke.wireguardautotunnel.domain.repository.SecuritySettingsRepository
import com.zaneschepke.wireguardautotunnel.lifecyle.AppVisibilityObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import xyz.teamgravity.pin_lock_compose.PinManager

class AppLockManager(
    private val context: Context,
    private val securityRepository: SecuritySettingsRepository,
    appVisibilityObserver: AppVisibilityObserver,
    applicationScope: CoroutineScope,
) {

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    // The screen lock can be added or removed while the app is in the background
    private val _deviceLockAvailable = MutableStateFlow(DeviceLock.isAvailable(context))
    val deviceLockAvailable: StateFlow<Boolean> = _deviceLockAvailable.asStateFlow()

    val state: StateFlow<AppLockState> =
        combine(securityRepository.flow, _deviceLockAvailable, AppLockState::from)
            .stateIn(applicationScope, SharingStarted.Eagerly, AppLockState())

    @Volatile private var backgroundedAt: Long? = null

    init {
        applicationScope.launch {
            appVisibilityObserver.isForeground.collect { foreground ->
                if (foreground) {
                    refreshDeviceLock()
                    relockIfExpired()
                    backgroundedAt = null
                } else {
                    backgroundedAt = SystemClock.elapsedRealtime()
                }
            }
        }
    }

    fun unlock() {
        _unlocked.value = true
    }

    /** True when tiles, the widget, shortcuts and notification actions require unlocking */
    suspend fun isQuickControlLockRequired(): Boolean = quickControlLockMethod() != null

    /** The method to unlock with before a quick control runs, or null when none is needed */
    suspend fun quickControlLockMethod(): AppLockMethod? {
        refreshDeviceLock()
        val lock =
            AppLockState.from(securityRepository.getSecuritySettings(), _deviceLockAvailable.value)
        if (!lock.quickControlsLocked) return null
        relockIfExpired()
        return if (_unlocked.value) null else lock.activeMethod
    }

    fun relockIfExpired() {
        val since = backgroundedAt ?: return
        if (SystemClock.elapsedRealtime() - since >= RELOCK_AFTER_MS) _unlocked.value = false
    }

    /** Removes the app PIN, which device lock or turning app lock off leaves unused */
    fun clearPin() {
        // Initialized only when a PIN screen shows
        PinManager.initialize(context)
        PinManager.clearPin()
    }

    private fun refreshDeviceLock() {
        _deviceLockAvailable.value = DeviceLock.isAvailable(context)
    }

    companion object {
        // Short trips out of the app, like a file picker or the VPN consent dialog, stay unlocked
        const val RELOCK_AFTER_MS = 60_000L
    }
}
