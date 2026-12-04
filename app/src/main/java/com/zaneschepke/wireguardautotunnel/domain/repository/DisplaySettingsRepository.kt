package com.zaneschepke.wireguardautotunnel.domain.repository

import com.zaneschepke.wireguardautotunnel.domain.enums.MainScreenItem
import com.zaneschepke.wireguardautotunnel.domain.model.DisplaySettings
import com.zaneschepke.wireguardautotunnel.ui.theme.Theme
import kotlinx.coroutines.flow.Flow

interface DisplaySettingsRepository {
    val flow: Flow<DisplaySettings>

    suspend fun getDisplaySettings(): DisplaySettings

    suspend fun updateTheme(theme: Theme)

    suspend fun updateLocale(locale: String?)

    suspend fun updateMainScreenItem(item: MainScreenItem, visible: Boolean)

    suspend fun updateAlreadyDonated(donated: Boolean)
}
