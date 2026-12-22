package com.zaneschepke.wireguardautotunnel.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "display_settings")
data class DisplaySettings(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "theme", defaultValue = "SYSTEM") val theme: String = "SYSTEM",
    @ColumnInfo(name = "dark_background", defaultValue = "DEFAULT")
    val darkBackground: String = "DEFAULT",
    @ColumnInfo(name = "use_system_colors", defaultValue = "0")
    val useSystemColors: Boolean = false,
    @ColumnInfo(name = "custom_seed_color") val customSeedColor: Int? = null,
    @ColumnInfo(name = "locale") val locale: String? = null,
    @ColumnInfo(name = "show_status", defaultValue = "1") val showStatus: Boolean = true,
    @ColumnInfo(name = "show_uptime", defaultValue = "1") val showUptime: Boolean = true,
    @ColumnInfo(name = "show_peer_details", defaultValue = "1") val showPeerDetails: Boolean = true,
    @ColumnInfo(name = "show_endpoint", defaultValue = "1") val showEndpoint: Boolean = true,
    @ColumnInfo(name = "show_proxy", defaultValue = "1") val showProxy: Boolean = true,
    @ColumnInfo(name = "show_restore_count", defaultValue = "0")
    val showRestoreCount: Boolean = false,
    @ColumnInfo(name = "already_donated", defaultValue = "0") val alreadyDonated: Boolean = false,
)
