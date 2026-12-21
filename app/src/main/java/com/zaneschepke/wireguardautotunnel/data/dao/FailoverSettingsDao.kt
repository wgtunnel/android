package com.zaneschepke.wireguardautotunnel.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.zaneschepke.wireguardautotunnel.data.entity.FailoverSettings
import kotlinx.coroutines.flow.Flow

@Dao
interface FailoverSettingsDao {
    @Query("SELECT * FROM failover_settings LIMIT 1")
    suspend fun getFailoverSettings(): FailoverSettings?

    @Query("SELECT * FROM failover_settings LIMIT 1")
    fun getFailoverSettingsFlow(): Flow<FailoverSettings?>

    @Upsert suspend fun upsert(settings: FailoverSettings)

    /** The settings are a singleton row; mutators must not silently no-op if it is missing. */
    @Query("INSERT OR IGNORE INTO failover_settings (id) VALUES (1)")
    suspend fun ensureRow()

    @Query("UPDATE failover_settings SET enabled = :enabled")
    suspend fun updateEnabled(enabled: Boolean)

    @Query("UPDATE failover_settings SET failure_threshold_sec = :seconds")
    suspend fun updateFailureThreshold(seconds: Int)

    @Query("UPDATE failover_settings SET recovery_attempts_threshold = :attempts")
    suspend fun updateRecoveryAttemptsThreshold(attempts: Int)

    @Query("UPDATE failover_settings SET min_failover_interval_sec = :seconds")
    suspend fun updateMinFailoverInterval(seconds: Int)

    @Query("UPDATE failover_settings SET per_tunnel_cooldown_sec = :seconds")
    suspend fun updatePerTunnelCooldown(seconds: Int)

    @Query(
        "UPDATE failover_settings SET last_failover_wall_ms = :wallMs, last_failover_elapsed_ms = :elapsedMs, boot_id = :bootId, recent_failovers = :recent"
    )
    suspend fun recordFailover(wallMs: Long, elapsedMs: Long, bootId: String, recent: String)

    @Query("UPDATE failover_settings SET boot_id = :bootId")
    suspend fun updateBootId(bootId: String)
}
