package com.zaneschepke.wireguardautotunnel.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.zaneschepke.wireguardautotunnel.domain.enums.WifiDetectionMethod

@Entity(tableName = "auto_tunnel_settings")
data class AutoTunnelSettings(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "is_tunnel_enabled", defaultValue = "0")
    val isAutoTunnelEnabled: Boolean = false,
    @ColumnInfo(name = "is_tunnel_on_mobile_data_enabled", defaultValue = "0")
    val isTunnelOnMobileDataEnabled: Boolean = false,
    @ColumnInfo(name = "trusted_network_ssids", defaultValue = "[]")
    val trustedNetworkSSIDs: List<String> = emptyList(),
    @ColumnInfo(name = "is_tunnel_on_ethernet_enabled", defaultValue = "0")
    val isTunnelOnEthernetEnabled: Boolean = false,
    @ColumnInfo(name = "is_tunnel_on_wifi_enabled", defaultValue = "0")
    val isTunnelOnWifiEnabled: Boolean = false,
    @ColumnInfo(name = "is_wildcards_enabled", defaultValue = "0")
    val isWildcardsEnabled: Boolean = false,
    @ColumnInfo(name = "is_stop_on_no_internet_enabled", defaultValue = "0")
    val isStopOnNoInternetEnabled: Boolean = false,
    @ColumnInfo(name = "is_tunnel_on_unsecure_enabled", defaultValue = "0")
    val isTunnelOnUnsecureEnabled: Boolean = false,
    @ColumnInfo(name = "wifi_detection_method", defaultValue = "0")
    val wifiDetectionMethod: WifiDetectionMethod = WifiDetectionMethod.fromValue(0),
    @ColumnInfo(name = "start_on_boot", defaultValue = "0") val startOnBoot: Boolean = false,
    @ColumnInfo(name = "disable_on_captive_portal", defaultValue = "1")
    val disableTunnelOnCaptivePortal: Boolean = true,
    @ColumnInfo(name = "trusted_network_bssids", defaultValue = "[]")
    val trustedNetworkBSSIDs: List<String> = emptyList(),
    @ColumnInfo(name = "is_wifi_without_internet_as_mobile_enabled", defaultValue = "1")
    val isWifiWithoutInternetAsMobileEnabled: Boolean = true,
    @ColumnInfo(name = "is_android_auto_settle_enabled", defaultValue = "1")
    val isAndroidAutoSettleEnabled: Boolean = true,
    @ColumnInfo(name = "wifi_stop_delay_sec", defaultValue = "10") val wifiStopDelaySec: Int = 10,
    @ColumnInfo(name = "is_respect_other_vpn_enabled", defaultValue = "0")
    val isRespectOtherVpnEnabled: Boolean = false,
    @ColumnInfo(name = "is_tunnel_fallback_enabled", defaultValue = "1")
    val isTunnelFallbackEnabled: Boolean = true,
    @ColumnInfo(name = "home_dns_hostname", defaultValue = "") val homeDnsHostname: String = "",
    @ColumnInfo(name = "home_dns_address", defaultValue = "") val homeDnsAddress: String = "",
)
