package com.zaneschepke.wireguardautotunnel.domain.repository

import com.zaneschepke.wireguardautotunnel.domain.model.FailoverSettings
import kotlinx.coroutines.flow.Flow

interface FailoverSettingsRepository {
    val flow: Flow<FailoverSettings>

    suspend fun get(): FailoverSettings

    suspend fun upsert(settings: FailoverSettings)

    suspend fun updateEnabled(enabled: Boolean)

    suspend fun updateFailureThreshold(seconds: Int)

    suspend fun updateRecoveryAttemptsThreshold(attempts: Int)

    suspend fun updateMinFailoverInterval(seconds: Int)

    suspend fun updatePerTunnelCooldown(seconds: Int)

    suspend fun recordFailover(wallMs: Long, elapsedMs: Long, bootId: String, recent: List<Long>)

    suspend fun updateBootId(bootId: String)
}
