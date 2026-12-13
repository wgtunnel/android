package com.zaneschepke.wireguardautotunnel.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode

@Entity(tableName = "general_settings")
data class GeneralSettings(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "app_mode", defaultValue = "0")
    val tunnelMode: TunnelMode = TunnelMode.fromValue(0),
    @ColumnInfo(name = "is_multi_tunnel_enabled", defaultValue = "0")
    val isMultiTunnelEnabled: Boolean = false,
    @ColumnInfo(name = "global_split_tunnel_enabled", defaultValue = "0")
    val isGlobalSplitTunnelEnabled: Boolean = false,
    @ColumnInfo(name = "global_amnezia_enabled", defaultValue = "0")
    val isGlobalAmneziaEnabled: Boolean = false,
    @ColumnInfo(name = "strict_split_tunnel_enabled", defaultValue = "0")
    val strictSplitTunnelEnabled: Boolean = false,
    @ColumnInfo(name = "tunnel_scripting_enabled", defaultValue = "0")
    val tunnelScriptingEnabled: Boolean = false,
    @ColumnInfo(name = "packet_ttl") val packetTtl: Int? = null,
)
