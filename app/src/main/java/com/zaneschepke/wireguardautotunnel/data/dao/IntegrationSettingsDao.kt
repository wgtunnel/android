package com.zaneschepke.wireguardautotunnel.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.zaneschepke.wireguardautotunnel.data.entity.IntegrationSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface IntegrationSettingsDao {
    @Query("SELECT * FROM integration_settings LIMIT 1") suspend fun get(): IntegrationSettings?

    @Query("SELECT * FROM integration_settings LIMIT 1") fun flow(): Flow<IntegrationSettings?>

    @Query("UPDATE integration_settings SET is_shortcuts_enabled = :value")
    suspend fun updateShortcuts(value: Boolean)

    @Query("UPDATE integration_settings SET is_restore_on_boot_enabled = :value")
    suspend fun updateRestoreOnBoot(value: Boolean)

    @Query("UPDATE integration_settings SET is_always_on_vpn_enabled = :value")
    suspend fun updateAlwaysOnVpn(value: Boolean)

    @Query("UPDATE integration_settings SET remote_key = :value")
    suspend fun updateRemoteKey(value: String?)

    @Query(
        "UPDATE integration_settings SET is_remote_control_enabled = :enabled, remote_key = :key",
    )
    suspend fun updateRemoteControl(enabled: Boolean, key: String?)
}
