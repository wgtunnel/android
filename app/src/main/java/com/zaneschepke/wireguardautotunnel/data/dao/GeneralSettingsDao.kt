package com.zaneschepke.wireguardautotunnel.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.zaneschepke.wireguardautotunnel.data.entity.GeneralSettings
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import kotlinx.coroutines.flow.Flow

@Dao
interface GeneralSettingsDao {
    @Query("SELECT * FROM general_settings LIMIT 1") suspend fun get(): GeneralSettings?

    @Query("SELECT * FROM general_settings LIMIT 1") fun flow(): Flow<GeneralSettings?>

    @Query("UPDATE general_settings SET app_mode = :value")
    suspend fun updateTunnelMode(value: TunnelMode)

    @Query("UPDATE general_settings SET is_multi_tunnel_enabled = :value")
    suspend fun updateMultiTunnel(value: Boolean)

    @Query("UPDATE general_settings SET global_split_tunnel_enabled = :value")
    suspend fun updateGlobalSplitTunnel(value: Boolean)

    @Query("UPDATE general_settings SET global_amnezia_enabled = :value")
    suspend fun updateGlobalAmnezia(value: Boolean)

    @Query("UPDATE general_settings SET strict_split_tunnel_enabled = :value")
    suspend fun updateStrictSplitTunnel(value: Boolean)

    @Query("UPDATE general_settings SET tunnel_scripting_enabled = :value")
    suspend fun updateTunnelScripting(value: Boolean)

    @Query("UPDATE general_settings SET packet_ttl = :value")
    suspend fun updatePacketTtl(value: Int?)
}
