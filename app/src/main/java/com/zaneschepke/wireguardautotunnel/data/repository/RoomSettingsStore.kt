package com.zaneschepke.wireguardautotunnel.data.repository

import com.zaneschepke.wireguardautotunnel.domain.model.AppSettings
import com.zaneschepke.wireguardautotunnel.domain.repository.AutoTunnelSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.DisplaySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.DnsSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.FailoverSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.GeneralSettingRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.IntegrationSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.LockdownSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.MonitoringSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.NotificationSettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.ProxySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SecuritySettingsRepository
import com.zaneschepke.wireguardautotunnel.domain.repository.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn

class RoomSettingsStore(
    general: GeneralSettingRepository,
    display: DisplaySettingsRepository,
    notifications: NotificationSettingsRepository,
    security: SecuritySettingsRepository,
    integrations: IntegrationSettingsRepository,
    monitoring: MonitoringSettingsRepository,
    dns: DnsSettingsRepository,
    lockdown: LockdownSettingsRepository,
    autoTunnel: AutoTunnelSettingsRepository,
    proxy: ProxySettingsRepository,
    failover: FailoverSettingsRepository,
    scope: CoroutineScope,
) : SettingsStore {

    private val app =
        combine(general.flow, display.flow, notifications.flow, security.flow, integrations.flow) {
            g,
            d,
            n,
            s,
            i ->
            AppSettings(general = g, display = d, notifications = n, security = s, integrations = i)
        }

    private val features =
        combine(
            listOf(monitoring.flow, dns.flow, lockdown.flow, autoTunnel.flow, proxy.flow, failover.flow)
        ) { values ->
            AppSettings(
                monitoring = values[0] as com.zaneschepke.wireguardautotunnel.domain.model.MonitoringSettings,
                dns = values[1] as com.zaneschepke.wireguardautotunnel.domain.model.DnsSettings,
                lockdown = values[2] as com.zaneschepke.wireguardautotunnel.domain.model.LockdownSettings,
                autoTunnel = values[3] as com.zaneschepke.wireguardautotunnel.domain.model.AutoTunnelSettings,
                proxy = values[4] as com.zaneschepke.wireguardautotunnel.domain.model.ProxySettings,
                failover = values[5] as com.zaneschepke.wireguardautotunnel.domain.model.FailoverSettings,
            )
        }

    // Replay without an initial value, so collectors get real data rather than defaults first.
    override val flow: Flow<AppSettings> =
        combine(app, features) { a, f ->
                a.copy(
                    monitoring = f.monitoring,
                    dns = f.dns,
                    lockdown = f.lockdown,
                    autoTunnel = f.autoTunnel,
                    proxy = f.proxy,
                    failover = f.failover,
                )
            }
            .distinctUntilChanged()
            .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)
}
