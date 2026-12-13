package com.zaneschepke.wireguardautotunnel.domain.repository

import com.zaneschepke.wireguardautotunnel.domain.model.SecuritySettings
import kotlinx.coroutines.flow.Flow

interface SecuritySettingsRepository {
    val flow: Flow<SecuritySettings>

    suspend fun getSecuritySettings(): SecuritySettings

    suspend fun updatePinLockEnabled(enabled: Boolean)

    suspend fun updateScreenRecordingSecurity(enabled: Boolean)
}
