package com.zaneschepke.wireguardautotunnel.domain.model

/** Every settings table at one point in time. */
data class AppSettings(
    val general: GeneralSettings = GeneralSettings(),
    val display: DisplaySettings = DisplaySettings(),
    val notifications: NotificationSettings = NotificationSettings(),
    val security: SecuritySettings = SecuritySettings(),
    val integrations: IntegrationSettings = IntegrationSettings(),
    val monitoring: MonitoringSettings = MonitoringSettings(),
    val dns: DnsSettings = DnsSettings(),
    val lockdown: LockdownSettings = LockdownSettings(),
    val autoTunnel: AutoTunnelSettings = AutoTunnelSettings(),
    val proxy: ProxySettings = ProxySettings(),
    val failover: FailoverSettings = FailoverSettings(),
)
