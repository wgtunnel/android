package com.zaneschepke.wireguardautotunnel.data.repository

import com.zaneschepke.wireguardautotunnel.data.dao.NotificationSettingsDao
import com.zaneschepke.wireguardautotunnel.data.entity.NotificationSettings as Entity
import com.zaneschepke.wireguardautotunnel.data.mapper.toDomain
import com.zaneschepke.wireguardautotunnel.domain.model.NotificationSettings as Domain
import com.zaneschepke.wireguardautotunnel.domain.repository.NotificationSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomNotificationSettingsRepository(private val dao: NotificationSettingsDao) :
    NotificationSettingsRepository {
    override val flow: Flow<Domain> = dao.flow().map { (it ?: Entity()).toDomain() }

    override suspend fun getNotificationSettings(): Domain = (dao.get() ?: Entity()).toDomain()

    override suspend fun updateLiveUpdates(enabled: Boolean) = dao.updateLiveUpdates(enabled)

    override suspend fun updateShowOrigin(enabled: Boolean) = dao.updateShowOrigin(enabled)

    override suspend fun updateShowTransfer(enabled: Boolean) = dao.updateShowTransfer(enabled)

    override suspend fun updateShowRecovery(enabled: Boolean) = dao.updateShowRecovery(enabled)

    override suspend fun updateFailureTint(enabled: Boolean) = dao.updateFailureTint(enabled)
}
