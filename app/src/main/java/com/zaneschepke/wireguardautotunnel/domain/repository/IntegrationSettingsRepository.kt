package com.zaneschepke.wireguardautotunnel.domain.repository

import com.zaneschepke.wireguardautotunnel.domain.model.IntegrationSettings
import kotlinx.coroutines.flow.Flow

interface IntegrationSettingsRepository {
    val flow: Flow<IntegrationSettings>

    suspend fun getIntegrationSettings(): IntegrationSettings

    suspend fun updateShortcuts(enabled: Boolean)

    suspend fun updateRestoreOnBoot(enabled: Boolean)

    suspend fun updateAlwaysOnVpn(enabled: Boolean)

    suspend fun updateRemoteControl(enabled: Boolean, key: String?)

    suspend fun updateRemoteKey(key: String?)
}
