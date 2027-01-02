package com.zaneschepke.wireguardautotunnel.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.zaneschepke.wireguardautotunnel.data.entity.AutoTunnelSettings
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod
import kotlinx.coroutines.flow.Flow

@Dao
interface AutoTunnelSettingsDao {
    @Query("SELECT * FROM auto_tunnel_settings LIMIT 1")
    suspend fun getAutoTunnelSettings(): AutoTunnelSettings?

    @Upsert suspend fun upsert(autoTunnelSettings: AutoTunnelSettings)

    @Query("SELECT * FROM auto_tunnel_settings LIMIT 1")
    fun getAutoTunnelSettingsFlow(): Flow<AutoTunnelSettings?>

    @Query("UPDATE auto_tunnel_settings SET is_tunnel_enabled = :enabled")
    suspend fun updateAutoTunnelEnabled(enabled: Boolean)

    @Query("UPDATE auto_tunnel_settings SET disable_on_captive_portal = :enabled")
    suspend fun updateDisableOnCaptivePortal(enabled: Boolean)

    @Query("UPDATE auto_tunnel_settings SET is_wifi_without_internet_as_mobile_enabled = :enabled")
    suspend fun updateWifiWithoutInternetAsMobile(enabled: Boolean)

    @Query("UPDATE auto_tunnel_settings SET is_android_auto_settle_enabled = :enabled")
    suspend fun updateAndroidAutoSettle(enabled: Boolean)

    @Query("UPDATE auto_tunnel_settings SET is_respect_other_vpn_enabled = :enabled")
    suspend fun updateRespectOtherVpn(enabled: Boolean)

    @Query("UPDATE auto_tunnel_settings SET is_tunnel_fallback_enabled = :enabled")
    suspend fun updateTunnelFallback(enabled: Boolean)

    @Query(
        "UPDATE auto_tunnel_settings SET home_dns_hostname = :hostname, " +
            "home_dns_address = :address, wifi_detection_method = :method",
    )
    suspend fun updateHomeDns(hostname: String, address: String, method: WifiDetectionMethod)

    @Query("UPDATE auto_tunnel_settings SET wifi_stop_delay_sec = :seconds")
    suspend fun updateWifiStopDelay(seconds: Int)
}
