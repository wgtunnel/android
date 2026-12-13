package com.zaneschepke.wireguardautotunnel.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.zaneschepke.wireguardautotunnel.data.entity.SecuritySettings
import kotlinx.coroutines.flow.Flow

@Dao
interface SecuritySettingsDao {
    @Query("SELECT * FROM security_settings LIMIT 1") suspend fun get(): SecuritySettings?

    @Query("SELECT * FROM security_settings LIMIT 1") fun flow(): Flow<SecuritySettings?>

    @Query("UPDATE security_settings SET is_pin_lock_enabled = :value")
    suspend fun updatePinLock(value: Boolean)

    @Query("UPDATE security_settings SET screen_recording_security = :value")
    suspend fun updateScreenRecordingSecurity(value: Boolean)
}
