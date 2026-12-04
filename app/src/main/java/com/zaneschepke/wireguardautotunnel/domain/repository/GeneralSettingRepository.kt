package com.zaneschepke.wireguardautotunnel.domain.repository

import com.zaneschepke.wireguardautotunnel.domain.enums.TunnelMode
import com.zaneschepke.wireguardautotunnel.domain.model.GeneralSettings
import kotlinx.coroutines.flow.Flow

interface GeneralSettingRepository {
    val flow: Flow<GeneralSettings>

    suspend fun getGeneralSettings(): GeneralSettings

    suspend fun updateAppMode(tunnelMode: TunnelMode)

    suspend fun updateMultiTunnel(enabled: Boolean)

    suspend fun updateGlobalSplitTunnel(enabled: Boolean)

    suspend fun updateGlobalAmneziaEnabled(enabled: Boolean)

    suspend fun updateStrictSplitTunnel(enabled: Boolean)

    suspend fun updateTunnelScripting(enabled: Boolean)

    suspend fun updatePacketTtl(ttl: Int?)
}
