package com.zaneschepke.wireguardautotunnel.data.repository

import com.zaneschepke.wireguardautotunnel.data.dao.SecuritySettingsDao
import com.zaneschepke.wireguardautotunnel.data.entity.SecuritySettings as Entity
import com.zaneschepke.wireguardautotunnel.data.mapper.toDomain
import com.zaneschepke.wireguardautotunnel.domain.enums.AppLockMethod
import com.zaneschepke.wireguardautotunnel.domain.model.SecuritySettings as Domain
import com.zaneschepke.wireguardautotunnel.domain.repository.SecuritySettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomSecuritySettingsRepository(private val dao: SecuritySettingsDao) :
    SecuritySettingsRepository {
    override val flow: Flow<Domain> = dao.flow().map { (it ?: Entity()).toDomain() }

    override suspend fun getSecuritySettings(): Domain = (dao.get() ?: Entity()).toDomain()

    override suspend fun updateAppLock(enabled: Boolean, method: AppLockMethod) =
        dao.updateAppLock(enabled, method)

    override suspend fun updateLockQuickControls(enabled: Boolean) =
        dao.updateLockQuickControls(enabled)

    override suspend fun updateScreenRecordingSecurity(enabled: Boolean) =
        dao.updateScreenRecordingSecurity(enabled)
}
