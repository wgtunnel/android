package com.zaneschepke.wireguardautotunnel.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notification_settings")
data class NotificationSettings(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "live_updates_enabled", defaultValue = "0")
    val isLiveUpdatesEnabled: Boolean = false,
    @ColumnInfo(name = "show_origin", defaultValue = "0") val showOrigin: Boolean = false,
    @ColumnInfo(name = "show_transfer", defaultValue = "0") val showTransfer: Boolean = false,
    @ColumnInfo(name = "show_recovery", defaultValue = "0") val showRecovery: Boolean = false,
    @ColumnInfo(name = "failure_tint", defaultValue = "0") val failureTint: Boolean = false,
)
