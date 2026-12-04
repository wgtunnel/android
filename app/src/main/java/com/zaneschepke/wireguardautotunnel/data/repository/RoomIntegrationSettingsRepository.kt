package com.zaneschepke.wireguardautotunnel.data.repository

import com.zaneschepke.wireguardautotunnel.data.dao.IntegrationSettingsDao
import com.zaneschepke.wireguardautotunnel.data.entity.IntegrationSettings as Entity
import com.zaneschepke.wireguardautotunnel.data.mapper.toDomain
import com.zaneschepke.wireguardautotunnel.domain.model.IntegrationSettings as Domain
import com.zaneschepke.wireguardautotunnel.domain.repository.IntegrationSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomIntegrationSettingsRepository(private val dao: IntegrationSettingsDao) :
    IntegrationSettingsRepository {
    override val flow: Flow<Domain> = dao.flow().map { (it ?: Entity()).toDomain() }

    override suspend fun getIntegrationSettings(): Domain = (dao.get() ?: Entity()).toDomain()

    override suspend fun updateShortcuts(enabled: Boolean) = dao.updateShortcuts(enabled)

    override suspend fun updateRestoreOnBoot(enabled: Boolean) = dao.updateRestoreOnBoot(enabled)

    override suspend fun updateAlwaysOnVpn(enabled: Boolean) = dao.updateAlwaysOnVpn(enabled)

    override suspend fun updateRemoteControl(enabled: Boolean, key: String?) =
        dao.updateRemoteControl(enabled, key)

    override suspend fun updateRemoteKey(key: String?) = dao.updateRemoteKey(key)
}
