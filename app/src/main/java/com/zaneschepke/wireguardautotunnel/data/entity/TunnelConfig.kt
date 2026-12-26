package com.zaneschepke.wireguardautotunnel.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tunnel_config",
    foreignKeys =
        [
            ForeignKey(
                entity = TunnelConfig::class,
                parentColumns = ["id"],
                childColumns = ["entry_tunnel_id"],
                onDelete = ForeignKey.SET_NULL,
            ),
        ],
    indices =
        [
            Index(value = ["name"], unique = true),
            Index(value = ["group_id"]),
            Index(value = ["entry_tunnel_id"]),
        ],
)
data class TunnelConfig(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "tunnel_networks", defaultValue = "[]")
    val tunnelNetworks: List<String> = emptyList(),
    @ColumnInfo(name = "is_mobile_data_tunnel", defaultValue = "0")
    val isMobileDataTunnel: Boolean = false,
    @ColumnInfo(name = "is_primary_tunnel", defaultValue = "0")
    val isPrimaryTunnel: Boolean = false,
    @ColumnInfo(name = "quick_config", defaultValue = "") val quickConfig: String = "",
    @ColumnInfo(name = "is_ethernet_tunnel", defaultValue = "0")
    val isEthernetTunnel: Boolean = false,
    @ColumnInfo(name = "prefer_ipv6", defaultValue = "0") val isIpv6Preferred: Boolean = false,
    @ColumnInfo(name = "position", defaultValue = "0") val position: Int = 0,
    @ColumnInfo(name = "auto_tunnel_apps", defaultValue = "[]")
    val autoTunnelApps: List<String> = emptyList(),
    @ColumnInfo(name = "is_metered", defaultValue = "0") val isMetered: Boolean = false,
    @ColumnInfo(name = "ipv6_restore", defaultValue = "0") val ipv6RestoreEnabled: Boolean = false,
    @ColumnInfo(name = "tunnel_bssids", defaultValue = "[]")
    val tunnelBSSIDs: List<String> = emptyList(),
    @ColumnInfo(name = "is_ddns_tunnel", defaultValue = "0") val isDDNSTunnel: Boolean = false,
    @ColumnInfo(name = "group_id", defaultValue = "NULL") val groupId: Int? = null,
    @ColumnInfo(name = "entry_tunnel_id", defaultValue = "NULL") val entryTunnelId: Int? = null,
    @ColumnInfo(name = "on_unreachable", defaultValue = "0") val onUnreachable: Int = 0,
    @ColumnInfo(name = "failover_timing", defaultValue = "0") val failoverTiming: Int = 0,
    @ColumnInfo(name = "fallback_tunnel_ids", defaultValue = "") val fallbackTunnelIds: String = "",
    @ColumnInfo(name = "fallback_group_id", defaultValue = "NULL") val fallbackGroupId: Int? = null,
) {
    companion object {
        const val GLOBAL_CONFIG_NAME = "4675ab06-903a-438b-8485-6ea4187a9512"
    }
}
