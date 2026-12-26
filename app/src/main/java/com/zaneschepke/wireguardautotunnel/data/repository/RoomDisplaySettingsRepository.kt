package com.zaneschepke.wireguardautotunnel.data.repository

import com.zaneschepke.wireguardautotunnel.data.dao.DisplaySettingsDao
import com.zaneschepke.wireguardautotunnel.data.entity.DisplaySettings as Entity
import com.zaneschepke.wireguardautotunnel.data.mapper.toDomain
import com.zaneschepke.wireguardautotunnel.domain.enums.MainScreenItem
import com.zaneschepke.wireguardautotunnel.domain.model.DisplaySettings as Domain
import com.zaneschepke.wireguardautotunnel.domain.repository.DisplaySettingsRepository
import com.zaneschepke.wireguardautotunnel.ui.theme.DarkBackground
import com.zaneschepke.wireguardautotunnel.ui.theme.Theme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomDisplaySettingsRepository(private val dao: DisplaySettingsDao) :
    DisplaySettingsRepository {
    override val flow: Flow<Domain> = dao.flow().map { (it ?: Entity()).toDomain() }

    override suspend fun getDisplaySettings(): Domain = (dao.get() ?: Entity()).toDomain()

    override suspend fun updateTheme(theme: Theme) = dao.updateTheme(theme.name)

    override suspend fun updateDarkBackground(darkBackground: DarkBackground) =
        dao.updateDarkBackground(darkBackground.name)

    override suspend fun updateUseSystemColors(enabled: Boolean) =
        dao.updateUseSystemColors(enabled)

    override suspend fun updateSeedColor(color: Int?) = dao.updateCustomSeedColor(color)

    override suspend fun updateLocale(locale: String?) = dao.updateLocale(locale)

    override suspend fun updateMainScreenItem(item: MainScreenItem, visible: Boolean) =
        when (item) {
            MainScreenItem.STATUS -> dao.updateShowStatus(visible)
            MainScreenItem.UPTIME -> dao.updateShowUptime(visible)
            MainScreenItem.RESTORE_COUNT -> dao.updateShowRestoreCount(visible)
            MainScreenItem.PEER_DETAILS -> dao.updateShowPeerDetails(visible)
            MainScreenItem.ENDPOINT -> dao.updateShowEndpoint(visible)
            MainScreenItem.PROXY -> dao.updateShowProxy(visible)
        }

    override suspend fun updateAlreadyDonated(donated: Boolean) = dao.updateAlreadyDonated(donated)
}
