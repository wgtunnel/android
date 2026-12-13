package com.zaneschepke.wireguardautotunnel.domain.repository

import com.zaneschepke.wireguardautotunnel.domain.model.NotificationSettings
import kotlinx.coroutines.flow.Flow

interface NotificationSettingsRepository {
    val flow: Flow<NotificationSettings>

    suspend fun getNotificationSettings(): NotificationSettings

    suspend fun updateLiveUpdates(enabled: Boolean)

    suspend fun updateShowOrigin(enabled: Boolean)

    suspend fun updateShowTransfer(enabled: Boolean)

    suspend fun updateShowRecovery(enabled: Boolean)

    suspend fun updateFailureTint(enabled: Boolean)
}
