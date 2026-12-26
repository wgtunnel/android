package com.zaneschepke.wireguardautotunnel.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.zaneschepke.wireguardautotunnel.data.entity.SecuritySettings
import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod
import kotlinx.coroutines.flow.Flow

@Dao
interface SecuritySettingsDao {
    @Query("SELECT * FROM security_settings LIMIT 1") suspend fun get(): SecuritySettings?

    @Query("SELECT * FROM security_settings LIMIT 1") fun flow(): Flow<SecuritySettings?>

    @Query("UPDATE security_settings SET is_pin_lock_enabled = :enabled, app_lock_method = :method")
    suspend fun updateAppLock(enabled: Boolean, method: AppLockMethod)

    @Query("UPDATE security_settings SET lock_quick_controls = :value")
    suspend fun updateLockQuickControls(value: Boolean)

    @Query("UPDATE security_settings SET screen_recording_security = :value")
    suspend fun updateScreenRecordingSecurity(value: Boolean)
}
