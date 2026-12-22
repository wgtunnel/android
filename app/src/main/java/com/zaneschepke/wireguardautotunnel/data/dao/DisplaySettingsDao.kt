package com.zaneschepke.wireguardautotunnel.data.dao

import androidx.room.Dao
import androidx.room.Query
import com.zaneschepke.wireguardautotunnel.data.entity.DisplaySettings
import kotlinx.coroutines.flow.Flow

@Dao
interface DisplaySettingsDao {
    @Query("SELECT * FROM display_settings LIMIT 1") suspend fun get(): DisplaySettings?

    @Query("SELECT * FROM display_settings LIMIT 1") fun flow(): Flow<DisplaySettings?>

    @Query("UPDATE display_settings SET theme = :value") suspend fun updateTheme(value: String)

    @Query("UPDATE display_settings SET dark_background = :value")
    suspend fun updateDarkBackground(value: String)

    @Query("UPDATE display_settings SET use_system_colors = :value")
    suspend fun updateUseSystemColors(value: Boolean)

    @Query("UPDATE display_settings SET custom_seed_color = :value")
    suspend fun updateCustomSeedColor(value: Int?)

    @Query("UPDATE display_settings SET locale = :value") suspend fun updateLocale(value: String?)

    @Query("UPDATE display_settings SET show_status = :value")
    suspend fun updateShowStatus(value: Boolean)

    @Query("UPDATE display_settings SET show_uptime = :value")
    suspend fun updateShowUptime(value: Boolean)

    @Query("UPDATE display_settings SET show_peer_details = :value")
    suspend fun updateShowPeerDetails(value: Boolean)

    @Query("UPDATE display_settings SET show_endpoint = :value")
    suspend fun updateShowEndpoint(value: Boolean)

    @Query("UPDATE display_settings SET show_proxy = :value")
    suspend fun updateShowProxy(value: Boolean)

    @Query("UPDATE display_settings SET show_restore_count = :value")
    suspend fun updateShowRestoreCount(value: Boolean)

    @Query("UPDATE display_settings SET already_donated = :value")
    suspend fun updateAlreadyDonated(value: Boolean)
}
