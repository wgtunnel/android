package com.zaneschepke.wireguardautotunnel.data.repository

import com.zaneschepke.wireguardautotunnel.data.dao.GeneralSettingsDao
import com.zaneschepke.wireguardautotunnel.data.entity.GeneralSettings as Entity
import com.zaneschepke.wireguardautotunnel.data.mapper.toDomain
import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.model.GeneralSettings as Domain
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomSettingsRepository(private val dao: GeneralSettingsDao) : GeneralSettingRepository {
    override val flow: Flow<Domain> = dao.flow().map { (it ?: Entity()).toDomain() }

    override suspend fun getGeneralSettings(): Domain = (dao.get() ?: Entity()).toDomain()

    override suspend fun updateAppMode(tunnelMode: TunnelMode) = dao.updateTunnelMode(tunnelMode)

    override suspend fun updateMultiTunnel(enabled: Boolean) = dao.updateMultiTunnel(enabled)

    override suspend fun updateGlobalSplitTunnel(enabled: Boolean) =
        dao.updateGlobalSplitTunnel(enabled)

    override suspend fun updateGlobalAmneziaEnabled(enabled: Boolean) =
        dao.updateGlobalAmnezia(enabled)

    override suspend fun updateStrictSplitTunnel(enabled: Boolean) =
        dao.updateStrictSplitTunnel(enabled)

    override suspend fun updateTunnelScripting(enabled: Boolean) =
        dao.updateTunnelScripting(enabled)

    override suspend fun updatePacketTtl(ttl: Int?) = dao.updatePacketTtl(ttl)
}
