package com.zaneschepke.wireguardautotunnel.data.repository

import com.zaneschepke.wireguardautotunnel.data.dao.FailoverSettingsDao
import com.zaneschepke.wireguardautotunnel.data.entity.FailoverSettings as Entity
import com.zaneschepke.wireguardautotunnel.data.mapper.toDomain
import com.zaneschepke.wireguardautotunnel.data.mapper.toEntity
import com.zaneschepke.wireguardautotunnel.domain.model.FailoverSettings as Domain
import com.zaneschepke.wireguardautotunnel.domain.repository.FailoverSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomFailoverSettingsRepository(private val dao: FailoverSettingsDao) :
    FailoverSettingsRepository {
    override val flow: Flow<Domain>
        get() = dao.getFailoverSettingsFlow().map { (it ?: Entity()).toDomain().clamp() }

    override suspend fun get(): Domain = (dao.getFailoverSettings() ?: Entity()).toDomain().clamp()

    override suspend fun upsert(settings: Domain) {
        dao.upsert(settings.toEntity())
    }

    // The UPDATEs below have no WHERE clause: they silently no-op if the singleton row is
    // missing, so guarantee the row exists before every mutation (F1 hardening).
    override suspend fun updateEnabled(enabled: Boolean) {
        dao.ensureRow()
        dao.updateEnabled(enabled)
    }

    override suspend fun updateFailureThreshold(seconds: Int) {
        dao.ensureRow()
        dao.updateFailureThreshold(seconds)
    }

    override suspend fun updateRecoveryAttemptsThreshold(attempts: Int) {
        dao.ensureRow()
        dao.updateRecoveryAttemptsThreshold(attempts)
    }

    override suspend fun updateMinFailoverInterval(seconds: Int) {
        dao.ensureRow()
        dao.updateMinFailoverInterval(seconds)
    }

    override suspend fun updatePerTunnelCooldown(seconds: Int) {
        dao.ensureRow()
        dao.updatePerTunnelCooldown(seconds)
    }

    override suspend fun recordFailover(
        wallMs: Long,
        elapsedMs: Long,
        bootId: String,
        recent: List<Long>,
    ) {
        dao.ensureRow()
        dao.recordFailover(wallMs, elapsedMs, bootId, recent.joinToString(","))
    }

    override suspend fun updateBootId(bootId: String) {
        dao.ensureRow()
        dao.updateBootId(bootId)
    }
}
