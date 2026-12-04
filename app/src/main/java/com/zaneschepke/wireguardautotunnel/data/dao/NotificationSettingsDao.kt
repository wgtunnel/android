package com.zaneschepke.wireguardautotunnel.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.zaneschepke.wireguardautotunnel.data.entity.NotificationSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationSettingsDao {
    @Query("SELECT * FROM notification_settings LIMIT 1") suspend fun get(): NotificationSettings?

    @Query("SELECT * FROM notification_settings LIMIT 1") fun flow(): Flow<NotificationSettings?>

    @Query("UPDATE notification_settings SET live_updates_enabled = :value")
    suspend fun updateLiveUpdates(value: Boolean)

    @Query("UPDATE notification_settings SET show_origin = :value")
    suspend fun updateShowOrigin(value: Boolean)

    @Query("UPDATE notification_settings SET show_transfer = :value")
    suspend fun updateShowTransfer(value: Boolean)

    @Query("UPDATE notification_settings SET show_recovery = :value")
    suspend fun updateShowRecovery(value: Boolean)

    @Query("UPDATE notification_settings SET failure_tint = :value")
    suspend fun updateFailureTint(value: Boolean)
}
