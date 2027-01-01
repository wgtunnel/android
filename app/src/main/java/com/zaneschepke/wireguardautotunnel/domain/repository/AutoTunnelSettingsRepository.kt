package com.zaneschepke.wireguardautotunnel.domain.repository

import com.zaneschepke.wireguardautotunnel.domain.model.AutoTunnelSettings
import kotlinx.coroutines.flow.Flow

interface AutoTunnelSettingsRepository {
    suspend fun upsert(autoTunnelSettings: AutoTunnelSettings)

    val flow: Flow<AutoTunnelSettings>

    suspend fun getAutoTunnelSettings(): AutoTunnelSettings

    suspend fun updateAutoTunnelEnabled(enabled: Boolean)

    suspend fun updateDisableOnCaptivePortal(enabled: Boolean)

    suspend fun updateWifiWithoutInternetAsMobile(enabled: Boolean)

    suspend fun updateAndroidAutoSettle(enabled: Boolean)

    suspend fun updateRespectOtherVpn(enabled: Boolean)

    suspend fun updateTunnelFallback(enabled: Boolean)

    suspend fun updateWifiStopDelay(seconds: Int)

    /** Saves the home DNS check and makes it the Wi-Fi detection method */
    suspend fun useHomeDns(hostname: String, address: String)
}
