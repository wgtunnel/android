package com.zaneschepke.wireguardautotunnel.ui.state

import com.zaneschepke.wireguardautotunnel.domain.model.DisplaySettings
import com.zaneschepke.wireguardautotunnel.domain.model.FailoverSettings
import com.zaneschepke.wireguardautotunnel.domain.model.GeneralSettings
import com.zaneschepke.wireguardautotunnel.domain.model.IntegrationSettings
import com.zaneschepke.wireguardautotunnel.domain.model.MonitoringSettings
import com.zaneschepke.wireguardautotunnel.domain.model.NotificationSettings
import com.zaneschepke.wireguardautotunnel.domain.model.TunnelConfig

data class SettingUiState(
    val settings: GeneralSettings = GeneralSettings(),
    val display: DisplaySettings = DisplaySettings(),
    val notifications: NotificationSettings = NotificationSettings(),
    val integrations: IntegrationSettings = IntegrationSettings(),
    val monitoring: MonitoringSettings = MonitoringSettings(),
    val failover: FailoverSettings = FailoverSettings(),
    val isLoading: Boolean = true,
    val globalTunnelConfig: TunnelConfig? = null,
    val tunnels: List<TunnelConfig> = emptyList(),
    val tunnelActive: Boolean = false,
) {
    val remoteKey: String?
        get() = integrations.remoteKey

    val isRemoteEnabled: Boolean
        get() = integrations.isRemoteControlEnabled
}
